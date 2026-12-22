package com.clinic.c46.organization.auth.application.saga;

import com.clinic.c46.organization.auth.application.port.in.EmailVerificationService;
import com.clinic.c46.organization.auth.domain.event.EmailVerificationPatientRepliedEvent;
import com.clinic.c46.organization.auth.domain.event.EmailVerificationStartedEvent;
import com.clinic.c46.organization.auth.domain.service.OtpGenerator;
import com.clinic.c46.platform.contract.command.SendOTPVerificationCommand;
import com.clinic.c46.organization.contract.event.EmailVerificationFailedEvent;
import com.clinic.c46.organization.contract.event.EmailVerifiedEvent;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.deadline.DeadlineManager;
import org.axonframework.deadline.annotation.DeadlineHandler;
import org.axonframework.eventhandling.gateway.EventGateway;
import org.axonframework.modelling.saga.EndSaga;
import org.axonframework.modelling.saga.SagaEventHandler;
import org.axonframework.modelling.saga.SagaLifecycle;
import org.axonframework.modelling.saga.StartSaga;
import org.axonframework.spring.stereotype.Saga;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Duration;

@Saga
@Slf4j
@NoArgsConstructor
@ProcessingGroup("email-verification-saga")
@Setter
@Getter
@JsonIgnoreProperties(ignoreUnknown = true)
public class EmailVerificationProcessingSaga {
    private static final String DEADLINE_NAME = "email-verification-deadline";

    private transient final Duration EMAIL_VERIFICATION_TIMEOUT = Duration.ofMinutes(5);
    @Autowired
    @JsonIgnore

    private transient CommandGateway commandGateway;
    @Autowired
    @JsonIgnore

    private transient DeadlineManager deadlineManager;
    @Autowired
    @JsonIgnore
    private transient EventGateway eventGateway;
    @Autowired
    @JsonIgnore
    private transient EmailVerificationService phoneVerificationService;
    @Autowired
    @JsonIgnore
    private transient OtpGenerator otpGenerator;

    private String verificationId;
    private String email;
    private String verificationCode;
    private String deadlineId;
    private EmailVerificationSagaStateMachine stateMachine;

    // === START SAGA ===
    @StartSaga
    @SagaEventHandler(associationProperty = "verificationId")
    public void handle(EmailVerificationStartedEvent event) {
        this.verificationId = event.verificationId();
        // Generated here, not by the aggregate: this saga's state is deleted when it ends, the event store is not.
        this.verificationCode = otpGenerator.generate();
        this.email = event.email();
        SagaLifecycle.associateWith("verificationId", this.verificationId);
        log.info("Starting email verification saga for: {}", email);

        this.deadlineId = deadlineManager.schedule(EMAIL_VERIFICATION_TIMEOUT, DEADLINE_NAME, this.verificationId);

        // Never logged: the OTP rides along as a query parameter.
        String callbackUrl = phoneVerificationService.buildCallbackUrl(this.verificationId, this.verificationCode);

        commandGateway.send(SendOTPVerificationCommand.builder()
                .verificationId(this.verificationId)
                .callbackUrl(callbackUrl)
                .to(this.email)
                .verificationCode(this.verificationCode)
                .build());

        log.info("Sent ZNS notification command for verification: {}", verificationId);

        this.stateMachine = EmailVerificationSagaStateMachine.PENDING_PATIENT_REPLY;
    }

    @EndSaga
    @SagaEventHandler(associationProperty = "verificationId")
    public void handle(EmailVerificationPatientRepliedEvent event) {
        if (!phoneVerificationService.validateOTP(event.verificationCode(), this.verificationCode)) {
            this.stateMachine = EmailVerificationSagaStateMachine.VALIDATE_OTP_FAILED;
            log.info("Invalid verification code submitted for verification {}", this.verificationId);
            handleFailedVerification();
            return;
        }

        log.info("Verification [{}] completed!", this.verificationId);
        destroyDeadline();
        eventGateway.publish(EmailVerifiedEvent.builder()
                .verificationId(this.verificationId)
                .email(this.email)
                .build());
    }

    @EndSaga
    @DeadlineHandler(deadlineName = DEADLINE_NAME)
    public void handle(String verificationId) {
        log.warn("Email verification timeout for: {}", verificationId);
        this.stateMachine = EmailVerificationSagaStateMachine.TIMEOUT;
        handleFailedVerification();
    }


    private void destroyDeadline() {
        deadlineManager.cancelSchedule(DEADLINE_NAME, deadlineId);
    }

    private void handleFailedVerification() {
        log.warn("====== handleFailedVerification: {} ======", verificationId);
        eventGateway.publish(EmailVerificationFailedEvent.builder()
                .verificationId(this.verificationId)
                .email(this.email)
                .reason(this.stateMachine.name())
                .build());


    }


}
