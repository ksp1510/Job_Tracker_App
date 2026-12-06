package com.jobtracker.service;

import com.jobtracker.email.EmailSendException;
import com.jobtracker.email.EmailService;
import com.jobtracker.model.Notification;
import com.jobtracker.model.User;
import com.jobtracker.repository.ApplicationRepository;
import com.jobtracker.repository.NotificationPreferenceRepository;
import com.jobtracker.repository.NotificationRepository;
import com.jobtracker.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class NotificationEmailRetryTest {

    private final NotificationRepository notifications = mock(NotificationRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final EmailService email = mock(EmailService.class);
    private NotificationService service;
    private Notification n;

    @BeforeEach
    void setUp() {
        service = new NotificationService(notifications, users, mock(ApplicationRepository.class),
                mock(NotificationPreferenceRepository.class), email);
        User user = new User();
        user.setUserId("u1");
        user.setEmail("user@example.com");
        when(users.findById("u1")).thenReturn(Optional.of(user));

        n = new Notification();
        n.setId("n1");
        n.setUserId("u1");
        n.setMessage("Interview with Acme");
        n.setType(Notification.NotificationType.CUSTOM);
        n.setNotifyAt(Instant.now().minusSeconds(60));
        when(notifications.findBySentFalseAndNotifyAtBefore(any())).thenAnswer(i -> n.isSent() ? List.of() : List.of(n));
    }

    @Test
    void sentEmailMarksTheNotificationSent() {
        service.processDueNotifications();

        verify(email).sendHtmlEmail(anyString(), anyString(), anyString());
        assertThat(n.isSent()).isTrue();
        assertThat(n.getEmailAttempts()).isZero();
    }

    @Test
    void failedEmailIsRetriedLaterNotEveryMinute() {
        doThrow(new EmailSendException("535 Authentication failed")).when(email).sendHtmlEmail(anyString(), anyString(), anyString());

        service.processDueNotifications();
        assertThat(n.isSent()).isFalse();
        assertThat(n.getEmailAttempts()).isEqualTo(1);
        assertThat(n.getLastEmailError()).contains("535");
        assertThat(n.getNextEmailAttemptAt()).isAfter(Instant.now());

        service.processDueNotifications(); // still waiting: no new attempt
        verify(email, times(1)).sendHtmlEmail(anyString(), anyString(), anyString());
    }

    @Test
    void retryDelaysGrowThenItGivesUp() {
        Exception error = new EmailSendException("sender not verified");
        Instant now = Instant.now();
        long[] expectedMinutes = {1, 5, 15, 60};
        for (long minutes : expectedMinutes) {
            assertThat(service.scheduleEmailRetry(n, error, now)).isTrue();
            assertThat(Duration.between(now, n.getNextEmailAttemptAt()).toMinutes()).isEqualTo(minutes);
        }
        assertThat(service.scheduleEmailRetry(n, error, now)).isFalse();
        assertThat(n.getEmailAttempts()).isEqualTo(NotificationService.MAX_EMAIL_ATTEMPTS);
    }

    @Test
    void afterTheLastAttemptTheNotificationIsClosed() {
        n.setEmailAttempts(NotificationService.MAX_EMAIL_ATTEMPTS - 1);
        doThrow(new EmailSendException("sender not verified")).when(email).sendHtmlEmail(anyString(), anyString(), anyString());

        service.processDueNotifications();
        assertThat(n.isSent()).isTrue();
        assertThat(n.getEmailAttempts()).isEqualTo(NotificationService.MAX_EMAIL_ATTEMPTS);

        service.processDueNotifications(); // nothing left to send
        verify(email, times(1)).sendHtmlEmail(anyString(), anyString(), anyString());
        verify(notifications, never()).deleteById(any());
    }
}
