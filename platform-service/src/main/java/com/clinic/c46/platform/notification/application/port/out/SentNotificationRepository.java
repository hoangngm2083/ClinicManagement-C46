package com.clinic.c46.platform.notification.application.port.out;

import com.clinic.c46.platform.notification.infrastructure.adapter.persistence.jpa.projection.SentNotification;
import java.time.Instant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SentNotificationRepository extends JpaRepository<SentNotification, String> {

    @Modifying
    @Query("delete from SentNotification s where s.sentAt < :before")
    int deleteBySentAtBefore(@Param("before") Instant before);
}
