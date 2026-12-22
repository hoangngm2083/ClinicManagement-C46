package com.clinic.c46.clinical.workflow.infrastructure.adapter.persistence.jpa.projector;

import com.clinic.c46.clinical.workflow.application.port.out.QueueItemViewRepository;
import com.clinic.c46.clinical.workflow.application.port.out.QueueViewRepository;
import com.clinic.c46.clinical.workflow.domain.event.QueueItemCompletedEvent;
import com.clinic.c46.clinical.workflow.infrastructure.adapter.persistence.jpa.projection.QueueItemView;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class QueueProjectorTest {

    @Test
    @DisplayName("A completed item is closed in the queue its own view names")
    void completesInTheItemsQueue() {
        QueueViewRepository queues = mock(QueueViewRepository.class);
        QueueItemViewRepository items = mock(QueueItemViewRepository.class);
        when(items.findById("qi-1"))
                .thenReturn(Optional.of(QueueItemView.builder().id("qi-1").queueId("dep-1").build()));

        new QueueProjector(queues, items).on(new QueueItemCompletedEvent("qi-1", "staff-1", "s1"));

        verify(queues).complete("dep-1", "qi-1");
    }
}
