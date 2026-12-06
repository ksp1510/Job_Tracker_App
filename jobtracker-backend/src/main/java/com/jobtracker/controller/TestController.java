package com.jobtracker.controller;

import com.jobtracker.email.EmailSendException;
import com.jobtracker.email.EmailService;
import com.jobtracker.model.User;
import com.jobtracker.repository.UserRepository;
import com.jobtracker.util.UserContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Map;

@RestController
@RequestMapping("/test")
public class TestController {

    private static final Logger log = LoggerFactory.getLogger(TestController.class);

    private final EmailService emailService;
    private final UserRepository userRepository;

    public TestController(EmailService emailService, UserRepository userRepository) {
        this.emailService = emailService;
        this.userRepository = userRepository;
    }

    /**
     * Sends a test email to the signed-in user's own address, to check the email setup.
     * It never sends anywhere else, so it can't be used to send mail to strangers.
     */
    @PostMapping("/send-test-email")
    public ResponseEntity<Map<String, String>> sendTestEmail() {
        String userId = UserContext.getUserId();
        if (userId == null) {
            return ResponseEntity.status(401).body(Map.of("status", "error", "message", "Sign in first."));
        }
        String toEmail = userRepository.findById(userId).map(User::getEmail).orElse(null);
        if (toEmail == null || toEmail.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("status", "error", "message", "Your account has no email address."));
        }

        String htmlBody = "<html><body>"
                + "<h1>Test email from JobTracker</h1>"
                + "<p>If you're reading this, email notifications are working.</p>"
                + "<p>Sent at " + Instant.now() + " (UTC).</p>"
                + "</body></html>";
        try {
            emailService.sendHtmlEmail(toEmail, "JobTracker test email", htmlBody);
            return ResponseEntity.ok(Map.of("status", "success", "message", "Test email sent to " + toEmail));
        } catch (EmailSendException e) {
            log.error("Test email failed", e);
            return ResponseEntity.status(502).body(Map.of("status", "error", "message", e.getMessage()));
        }
    }
}
