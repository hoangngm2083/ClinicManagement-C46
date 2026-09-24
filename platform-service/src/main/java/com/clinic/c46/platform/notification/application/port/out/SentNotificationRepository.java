package com.clinic.c46.platform.notification.application.port.out;

import com.clinic.c46.platform.notification.infrastructure.adapter.persistence.jpa.projection.SentNotification;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SentNotificationRepository extends JpaRepository<SentNotification, String> {
}
