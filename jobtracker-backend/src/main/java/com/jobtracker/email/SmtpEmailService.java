package com.jobtracker.email;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;

/**
 * Sends email over SMTP; configured for SMTP2GO by default (see {@code spring.mail} in application.yml).
 */
@Service
@ConditionalOnProperty(name = "app.email.provider", havingValue = "smtp2go", matchIfMissing = true)
public class SmtpEmailService implements EmailService {

    private static final Logger log = LoggerFactory.getLogger(SmtpEmailService.class);

    private final JavaMailSender mailSender;
    private final EmailProperties properties;

    public SmtpEmailService(JavaMailSender mailSender, EmailProperties properties) {
        this.mailSender = mailSender;
        this.properties = properties;
        if (!properties.hasSender()) {
            log.warn("EMAIL_FROM is not set; emails can't be sent until it is.");
        }
    }

    @Override
    public void sendHtmlEmail(String toAddress, String subject, String htmlBody) {
        if (!properties.hasSender()) {
            throw new EmailSendException("Email isn't configured: set EMAIL_FROM to a verified SMTP2GO sender.");
        }
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());
            helper.setFrom(properties.from(), properties.fromName());
            helper.setTo(toAddress);
            helper.setSubject(subject);
            helper.setText(EmailText.toPlainText(htmlBody), htmlBody);
            mailSender.send(message);
            log.info("Email sent via SMTP2GO: subject=\"{}\"", subject);
        } catch (MessagingException | UnsupportedEncodingException e) {
            throw new EmailSendException("Couldn't build the email: " + e.getMessage(), e);
        } catch (MailException e) {
            throw new EmailSendException("SMTP2GO didn't accept the email: " + e.getMessage(), e);
        }
    }
}
