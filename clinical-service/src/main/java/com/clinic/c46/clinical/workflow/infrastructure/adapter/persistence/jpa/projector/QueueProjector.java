package com.clinic.c46.clinical.workflow.infrastructure.adapter.persistence.jpa.projector;

import com.clinic.c46.clinical.workflow.application.port.out.QueueItemViewRepository;
import com.clinic.c46.clinical.workflow.infrastructure.adapter.persistence.jpa.projection.QueueItemView;
import org.axonframework.config.ProcessingGroup;
import com.clinic.c46.organization.contract.event.DepartmentCreatedEvent;
import com.clinic.c46.organization.contract.event.DepartmentDeletedEvent;
import com.clinic.c46.platform.starter.exception.ResourceNotFoundException;
import com.clinic.c46.clinical.workflow.domain.event.QueueItemCompletedEvent;
import com.clinic.c46.clinical.workflow.domain.event.QueueItemCreatedEvent;
import com.clinic.c46.clinical.workflow.domain.event.QueueItemTakenEvent;
import com.clinic.c46.clinical.workflow.application.port.out.QueueViewRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.stereotype.Component;


@Component
@RequiredArgsConstructor
@Slf4j
@ProcessingGroup("com.clinic.c46.clinical.workflow.infrastructure.adapter.persistence.projector")
public class QueueProjector {

    private final QueueViewRepository queueViewRepository;
    private final QueueItemViewRepository queueItemViewRepository;

    @EventHandler
    public void on(QueueItemCreatedEvent event) {
        if (queueViewRepository.isInQueue(event.queueId(), event.queueItemId())) {
            return;
        }
        queueViewRepository.enqueueToTail(event.queueId(), event.queueItemId());
    }

    @EventHandler
    public void on(QueueItemTakenEvent event) {
        if (queueViewRepository.isInProgress(event.queueItemId())) {
            return; // idempotency
        }
        queueViewRepository.handleTakeNext(event.queueId());
    }

    @EventHandler
    public void on(QueueItemCompletedEvent event) {

        String queueId = queueItemViewRepository.findById(event.queueItemId())
                .map(QueueItemView::getQueueId)
                .orElseThrow(() -> new ResourceNotFoundException("Hồ sơ trong hàng đợi"));

        if (queueViewRepository.isCompleted(queueId, event.queueItemId())) {
            return; // idempotency
        }

        queueViewRepository.complete(queueId, event.queueItemId());
    }


    @EventHandler
    public void on(DepartmentCreatedEvent event) {
        queueViewRepository.createQueue(event.departmentId());
    }

    @EventHandler
    public void on(DepartmentDeletedEvent event) {
        // When department deleted, remove its queue data
        try {
            queueViewRepository.deleteQueue(event.departmentId());
            log.info("Deleted queue for department {}", event.departmentId());
        } catch (Exception e) {
            log.error("Failed to delete queue for department {}", event.departmentId(), e);
        }
    }

}
