package com.clinic.c46.platform.starter.config;

import lombok.extern.slf4j.Slf4j;
import org.axonframework.common.transaction.TransactionManager;
import org.axonframework.common.jpa.EntityManagerProvider;
import org.axonframework.config.EventProcessingConfigurer;
import org.axonframework.eventhandling.EventMessage;
import org.axonframework.eventhandling.PropagatingErrorHandler;
import org.axonframework.eventhandling.deadletter.jpa.JpaSequencedDeadLetterQueue;
import org.axonframework.messaging.deadletter.DeadLetter;
import org.axonframework.messaging.deadletter.Decisions;
import org.axonframework.messaging.deadletter.EnqueueDecision;
import org.axonframework.messaging.deadletter.EnqueuePolicy;
import org.axonframework.messaging.deadletter.SequencedDeadLetterQueue;
import org.axonframework.serialization.Serializer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;

/**
 * Dead-letter queue for every processing group.
 *
 * <p>Without a DLQ a single failing event makes the TrackingEventProcessor retry forever and
 * freezes the whole read side (all projections share the {@code "default"} group). We keep
 * {@link PropagatingErrorHandler}: the error must escape the listener for the DLQ to catch it.
 *
 * <p>Ops: <code>SELECT * FROM dead_letter_entry</code>; replay via
 * {@code SequencedDeadLetterProcessor} once the root cause is fixed.
 */
@Slf4j
@Configuration
public class EventProcessorErrorHandlingConfig {

    /** Max redelivery attempts for one dead letter before we stop requeueing (keeps the DLQ bounded). */
    public static final int MAX_DLQ_RETRIES = 5;

    /** Diagnostics key holding how many times a dead letter has been retried. */
    public static final String RETRY_COUNT_KEY = "dlqRetryCount";

    /** DLQ capacity: max sequences and max letters per sequence. */
    private static final int MAX_DLQ_SEQUENCES = 1024;
    private static final int MAX_DLQ_SEQUENCE_SIZE = 1024;

    @Autowired
    public void configureEventProcessorErrorHandling(EventProcessingConfigurer configurer) {

        configurer.registerDefaultListenerInvocationErrorHandler(
                config -> PropagatingErrorHandler.instance());

        // A provider (not a fixed group list) so groups added later are covered automatically.
        configurer.registerDeadLetterQueueProvider(this::deadLetterQueueFor);

        configurer.registerDefaultDeadLetterPolicy(config -> enqueuePolicy());
    }

    private java.util.function.Function<org.axonframework.config.Configuration,
            SequencedDeadLetterQueue<EventMessage<?>>> deadLetterQueueFor(String processingGroup) {
        return config -> JpaSequencedDeadLetterQueue.<EventMessage<?>>builder()
                .processingGroup(processingGroup)
                .maxSequences(MAX_DLQ_SEQUENCES)
                .maxSequenceSize(MAX_DLQ_SEQUENCE_SIZE)
                .entityManagerProvider(config.getComponent(EntityManagerProvider.class))
                .transactionManager(config.getComponent(TransactionManager.class))
                .serializer(config.serializer())
                .eventSerializer(config.eventSerializer())
                .build();
    }

    private EnqueuePolicy<EventMessage<?>> enqueuePolicy() {
        return (letter, cause) -> {
            int retries = retryCountOf(letter);
            if (retries < MAX_DLQ_RETRIES) {
                log.warn("[DLQ] Parked event {} in the dead-letter queue (attempt {}/{}): {}",
                        letter.message().getPayloadType().getSimpleName(),
                        retries + 1, MAX_DLQ_RETRIES, cause.toString());
                return enqueueWithIncrementedRetryCount(cause, retries);
            }
            log.error("[DLQ] Event {} failed {} times - no longer requeueing, MANUAL action required. Last error: {}",
                    letter.message().getPayloadType().getSimpleName(), retries, cause.toString());
            return Decisions.doNotEnqueue();
        };
    }

    private EnqueueDecision<EventMessage<?>> enqueueWithIncrementedRetryCount(Throwable cause, int retries) {
        return Decisions.enqueue(cause,
                l -> l.diagnostics().and(RETRY_COUNT_KEY, retries + 1));
    }

    private static int retryCountOf(DeadLetter<? extends EventMessage<?>> letter) {
        Object value = letter.diagnostics().get(RETRY_COUNT_KEY);
        return value instanceof Number number ? number.intValue() : 0;
    }
}
