package com.clinic.c46.platform.starter.config;

import org.axonframework.config.EventProcessingConfigurer;
import org.axonframework.eventhandling.EventMessage;
import org.axonframework.eventhandling.GenericEventMessage;
import org.axonframework.eventhandling.ListenerInvocationErrorHandler;
import org.axonframework.eventhandling.PropagatingErrorHandler;
import org.axonframework.messaging.deadletter.DeadLetter;
import org.axonframework.messaging.deadletter.EnqueueDecision;
import org.axonframework.messaging.deadletter.EnqueuePolicy;
import org.axonframework.messaging.deadletter.GenericDeadLetter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;

/**
 * Dead-letter queue wiring.
 *
 * <p>With PropagatingErrorHandler but no DLQ, a poison event makes the processor retry forever and
 * freezes the whole read side (all projections share the {@code "default"} group).
 */
class EventProcessorErrorHandlingConfigTest {

    private EventProcessingConfigurer configurer;
    private EventProcessorErrorHandlingConfig config;

    @BeforeEach
    void setUp() {
        configurer = Mockito.mock(EventProcessingConfigurer.class, Mockito.RETURNS_SELF);
        config = new EventProcessorErrorHandlingConfig();
    }

    @SuppressWarnings("unchecked")
    @Test
    @DisplayName("C1: registers a DLQ for EVERY processing group, including ones added later")
    void registersADeadLetterQueueForEveryProcessingGroup() {
        config.configureEventProcessorErrorHandling(configurer);

        ArgumentCaptor<Function<String, Function<org.axonframework.config.Configuration,
                org.axonframework.messaging.deadletter.SequencedDeadLetterQueue<EventMessage<?>>>>> captor =
                ArgumentCaptor.forClass(Function.class);
        verify(configurer).registerDeadLetterQueueProvider(captor.capture());

        var provider = captor.getValue();
        assertThat(provider.apply("default"))
                .as("the default group, where every projection runs, must have a DLQ")
                .isNotNull();
        assertThat(provider.apply("email-verification-saga"))
                .as("the provider must cover every group, no hardcoded names")
                .isNotNull();
    }

    @SuppressWarnings("unchecked")
    @Test
    @DisplayName("C1: listener errors still propagate so the DLQ can catch them")
    void listenerErrorsStillPropagateSoTheyReachTheDeadLetterQueue() {
        config.configureEventProcessorErrorHandling(configurer);

        ArgumentCaptor<Function<org.axonframework.config.Configuration, ListenerInvocationErrorHandler>> captor =
                ArgumentCaptor.forClass(Function.class);
        verify(configurer).registerDefaultListenerInvocationErrorHandler(captor.capture());

        assertThat(captor.getValue().apply(null))
                .as("swallowing here loses data with nobody noticing")
                .isInstanceOf(PropagatingErrorHandler.class);
    }

    @SuppressWarnings("unchecked")
    @Test
    @DisplayName("C1: first failure is parked in the DLQ, not left blocking the processor")
    void firstFailureIsEnqueuedInsteadOfBlockingTheProcessor() {
        config.configureEventProcessorErrorHandling(configurer);

        EnqueuePolicy<EventMessage<?>> policy = capturedPolicy();
        EnqueueDecision<EventMessage<?>> decision =
                policy.decide(deadLetterTouchedTimes(0), new IllegalStateException("boom"));

        assertThat(decision.shouldEnqueue())
                .as("a failing event must be kept for manual handling, never dropped")
                .isTrue();
    }

    @Test
    @DisplayName("C1: past MAX_DLQ_RETRIES it stops requeueing so the DLQ stays bounded")
    void givesUpRequeueingAfterMaxRetries() {
        config.configureEventProcessorErrorHandling(configurer);

        EnqueuePolicy<EventMessage<?>> policy = capturedPolicy();
        EnqueueDecision<EventMessage<?>> decision = policy.decide(
                deadLetterTouchedTimes(EventProcessorErrorHandlingConfig.MAX_DLQ_RETRIES),
                new IllegalStateException("van loi"));

        assertThat(decision.shouldEnqueue()).isFalse();
    }

    @SuppressWarnings("unchecked")
    private EnqueuePolicy<EventMessage<?>> capturedPolicy() {
        ArgumentCaptor<Function<org.axonframework.config.Configuration, EnqueuePolicy<EventMessage<?>>>> captor =
                ArgumentCaptor.forClass(Function.class);
        verify(configurer).registerDefaultDeadLetterPolicy(captor.capture());
        return captor.getValue().apply(null);
    }

    /** DeadLetter da bi thu lai {@code retries} lan (Axon ghi so lan vao diagnostics). */
    private static DeadLetter<EventMessage<?>> deadLetterTouchedTimes(int retries) {
        DeadLetter<EventMessage<?>> letter =
                new GenericDeadLetter<>("seq-1", GenericEventMessage.asEventMessage("payload"));
        return letter.withDiagnostics(
                md -> md.and(EventProcessorErrorHandlingConfig.RETRY_COUNT_KEY, retries));
    }

    @Test
    @DisplayName("Khong dung registerDeadLetterQueue(<ten group co dinh>) - de tranh bo sot group moi")
    void doesNotHardcodeProcessingGroupNames() {
        config.configureEventProcessorErrorHandling(configurer);
        Mockito.verify(configurer, Mockito.never()).registerDeadLetterQueue(anyString(), any());
    }
}
