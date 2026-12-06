package com.jobtracker.email;

/**
 * Sends email. The provider is chosen with {@code app.email.provider}:
 * {@code smtp2go} (default, SMTP) or {@code ses} (AWS SES API).
 */
public interface EmailService {

    /**
     * Sends one HTML email to one recipient.
     *
     * @throws EmailSendException if the provider rejects the message or can't be reached
     */
    void sendHtmlEmail(String toAddress, String subject, String htmlBody);
}
