package com.clinic.c46.clinical.workflow.application.port.out;

import com.clinic.c46.clinical.workflow.domain.aggregate.QueueItemStatus;
import com.clinic.c46.clinical.workflow.infrastructure.adapter.persistence.jpa.projection.QueueItemView;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface QueueItemViewRepository extends JpaRepository<QueueItemView, String> {

    boolean existsByServiceId(String serviceId);

    boolean existsByStaffIdAndStatus(String staffId, QueueItemStatus status);

    Optional<QueueItemView> findByStaffIdAndStatus(String staffId, QueueItemStatus status);
}
