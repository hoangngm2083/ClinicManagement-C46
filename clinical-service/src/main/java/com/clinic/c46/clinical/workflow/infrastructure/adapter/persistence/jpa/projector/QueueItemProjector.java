package com.clinic.c46.clinical.workflow.infrastructure.adapter.persistence.jpa.projector;

import org.axonframework.config.ProcessingGroup;
import com.clinic.c46.platform.starter.exception.ResourceNotFoundException;
import com.clinic.c46.clinical.workflow.domain.aggregate.QueueItemStatus;
import com.clinic.c46.clinical.workflow.domain.event.QueueItemCompletedEvent;
import com.clinic.c46.clinical.workflow.domain.event.QueueItemCreatedEvent;
import com.clinic.c46.clinical.workflow.domain.event.QueueItemTakenEvent;
import com.clinic.c46.clinical.workflow.infrastructure.adapter.persistence.jpa.projection.QueueItemView;
import com.clinic.c46.clinical.workflow.application.port.out.QueueItemViewRepository;
import lombok.RequiredArgsConstructor;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@RequiredArgsConstructor
@ProcessingGroup("com.clinic.c46.clinical.workflow.infrastructure.adapter.persistence.projector")
public class QueueItemProjector {
    private final QueueItemViewRepository queryItemViewRepository;

    @EventHandler
    public void handle(QueueItemCreatedEvent event) {
        if (queryItemViewRepository.existsById(event.queueItemId()))
            return;
        QueueItemView itemView = QueueItemView.builder()
                .queueId(event.queueId())
                .id(event.queueItemId())
                .medicalFormId(event.medicalFormId())
                .serviceId(event.serviceId())
                .status(QueueItemStatus.valueOf(event.status()))
                .type(event.type())
                .build();

        itemView.markCreated();
        queryItemViewRepository.save(itemView);
    }

    @EventHandler
    public void handle(QueueItemTakenEvent event) {
        Optional<QueueItemView> itemViewOpt = queryItemViewRepository.findById(event.queueItemId());
        if (itemViewOpt.isEmpty()) {
            throw new ResourceNotFoundException("Hồ sơ không tồn tại!");
        }
        QueueItemView itemView = itemViewOpt.get();
        if (itemView.getStatus() == QueueItemStatus.IN_PROGRESS)
            return;
        itemView.setStatus(QueueItemStatus.IN_PROGRESS);
        itemView.setStaffId(event.staffId());
        itemView.markUpdated();
        queryItemViewRepository.save(itemView);
    }

    @EventHandler
    public void handle(QueueItemCompletedEvent event) {
        Optional<QueueItemView> itemViewOpt = queryItemViewRepository.findById(event.queueItemId());
        if (itemViewOpt.isEmpty()) {
            throw new ResourceNotFoundException("Hồ sơ không tồn tại!");
        }
        QueueItemView itemView = itemViewOpt.get();
        if (itemView.getStatus() == QueueItemStatus.COMPLETED)
            return;
        itemView.setStatus(QueueItemStatus.COMPLETED);
        itemView.markUpdated();
        queryItemViewRepository.save(itemView);
    }
}
