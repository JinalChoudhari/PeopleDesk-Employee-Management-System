package com.peopledesk.notification;

import com.peopledesk.user.AppUser;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** In-app notifications (the bell icon). Stored in MySQL so they survive logout. */
@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository repository;

    /** Returns false (and stores nothing) if this user already has a notification with the same dedupe key. */
    @Transactional
    public boolean create(AppUser user, String title, String message, String link, String dedupeKey) {
        if (dedupeKey != null && repository.existsByUserIdAndDedupeKey(user.getId(), dedupeKey)) return false;
        Notification n = new Notification();
        n.setUser(user);
        n.setTitle(title);
        n.setMessage(message.length() > 500 ? message.substring(0, 497) + "..." : message);
        n.setLink(link);
        n.setDedupeKey(dedupeKey);
        repository.save(n);
        return true;
    }

    @Transactional(readOnly = true)
    public long unreadCount(Long userId) {
        return repository.countByUserIdAndReadFalse(userId);
    }

    @Transactional(readOnly = true)
    public List<Notification> recent(Long userId) {
        return repository.findTop5ByUserIdOrderByCreatedAtDesc(userId);
    }

    @Transactional(readOnly = true)
    public Page<Notification> page(Long userId, int page) {
        return repository.findByUserIdOrderByCreatedAtDesc(userId, PageRequest.of(Math.max(page, 0), 15));
    }

    /** Marks one of the user's own notifications as read and returns where it should lead. */
    @Transactional
    public String open(Long id, Long userId) {
        return repository.findByIdAndUserId(id, userId).map(n -> {
            n.setRead(true);
            return n.getLink() != null && n.getLink().startsWith("/") ? n.getLink() : "/notifications";
        }).orElse("/notifications");
    }

    @Transactional
    public void markAllRead(Long userId) {
        repository.markAllRead(userId);
    }
}
