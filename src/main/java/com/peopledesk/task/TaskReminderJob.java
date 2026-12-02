package com.peopledesk.task;

import com.peopledesk.notification.Notifier;
import com.peopledesk.settings.SettingsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;

/**
 * Runs daily (cron in application.yml, default 09:00 IST). Sends "due soon" and "overdue" reminders.
 * A date-based dedupe key in the notifications table prevents duplicates, even if the job runs twice.
 * Assumes a single running instance of the application.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TaskReminderJob {

    private final TaskRepository tasks;
    private final Notifier notifier;
    private final SettingsService settings;

    @Scheduled(cron = "${peopledesk.reminders.cron:0 0 9 * * *}", zone = "Asia/Kolkata")
    public void run() {
        LocalDate today = LocalDate.now();
        int daysBefore = settings.getInt("reminder_days_before", 1);
        List<Task> open = tasks.findByStatusNotAndDueDateLessThanEqual(TaskStatus.COMPLETED, today.plusDays(daysBefore));
        int sent = 0;
        for (Task t : open) {
            try {
                if (notifier.taskDeadline(t, t.getDueDate().isBefore(today))) sent++;
            } catch (RuntimeException ex) {
                log.warn("Reminder failed for task {}: {}", t.getId(), ex.getMessage());
            }
        }
        log.info("Task reminder job finished: {} open task(s) checked, {} new reminder(s) sent.", open.size(), sent);
    }
}
