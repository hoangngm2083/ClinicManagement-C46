package com.clinic.c46.clinical.workflow.infrastructure.adapter.persistence.jpa.projection;

import com.clinic.c46.platform.starter.persistence.BaseView;
import com.clinic.c46.clinical.workflow.domain.aggregate.QueueItemStatus;
import com.clinic.c46.clinical.workflow.domain.aggregate.QueueItemType;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

@NoArgsConstructor
@Entity
@Table(name = "queue_item")
@SuperBuilder
@Getter
@Setter
public class QueueItemView extends BaseView {
    @Id
    private String id;
    private String medicalFormId;
    private String serviceId;
    private String queueId; // Department ID
    private String staffId;
    private QueueItemType type; // EXAM_SERVICE hoặc RECEPTION_PAYMENT
    private QueueItemStatus status; // WAITING, IN_PROGRESS, COMPLETED
}
