package com.digitalrangersbd.DeepManage.Service;

import com.digitalrangersbd.DeepManage.Entity.Notification;
import com.digitalrangersbd.DeepManage.JWT.TenantContext;
import com.digitalrangersbd.DeepManage.JWT.UserContext;
import com.digitalrangersbd.DeepManage.Repository.NotificationRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@Service
public class NotificationService {

    @Autowired
    private NotificationRepository notificationRepository;

    /**
     * Returns notifications visible to the currently scoped tenant, sorted latest first.
     * Includes notifications targeted to "ALL" or targeted specifically to this tenant.
     */
    public List<Notification> getAllNotifications() {
        if (TenantContext.isScoped()) {
            return notificationRepository.findNotificationsForTenant(TenantContext.getTenantId());
        }
        return notificationRepository.findAllByOrderByIdDesc();
    }

    /**
     * Creates a new notification. If created_date/time are not set, populates them.
     */
    public Notification createNotification(Notification notification) {
        if (notification.getCreated_date() == null) {
            notification.setCreated_date(LocalDate.now());
        }
        if (notification.getCreated_time() == null) {
            notification.setCreated_time(LocalTime.now());
        }
        if (notification.getCreated_by_id() == null && UserContext.getUserId() != null) {
            notification.setCreated_by_id(UserContext.getUserId());
        }
        if (notification.getTargetAudience() == null || notification.getTargetAudience().isBlank()) {
            notification.setTargetAudience("ALL");
        }
        return notificationRepository.save(notification);
    }
}
