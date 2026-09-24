package com.clinic.c46.platform.notification.infrastructure.config;

import org.axonframework.config.EventProcessingConfigurer;
import org.axonframework.eventhandling.TrackingEventProcessorConfiguration;
import org.axonframework.messaging.StreamableMessageSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;

/**
 * The "platform-notification" group (docs/refactor/03-step3-cross-bc-commands.md#3.3) is new, but the events it
 * consumes (AppointmentCreatedEvent, AppointmentRemindedEvent, InvoicePaidEvent, ExaminationCompletedEvent) are
 * not: they already have real history in the store. An ordinary tail token would replay that whole history on
 * first deploy and resend every notification ever due. Pinning the initial token to head means this group only
 * ever sees events published after it starts.
 */
@Configuration
public class NotificationProcessingGroupConfig {

    public static final String PROCESSING_GROUP = "platform-notification";

    @Autowired
    public void configureInitialToken(EventProcessingConfigurer configurer) {
        configurer.registerTrackingEventProcessorConfiguration(PROCESSING_GROUP,
                config -> TrackingEventProcessorConfiguration.forSingleThreadedProcessing()
                        .andInitialTrackingToken(StreamableMessageSource::createHeadToken));
    }
}
