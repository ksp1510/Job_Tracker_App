package com.jobtracker.email;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.ses.SesClient;
import software.amazon.awssdk.services.ses.model.Body;
import software.amazon.awssdk.services.ses.model.Content;
import software.amazon.awssdk.services.ses.model.Destination;
import software.amazon.awssdk.services.ses.model.Message;
import software.amazon.awssdk.services.ses.model.SendEmailRequest;
import software.amazon.awssdk.services.ses.model.SesException;

/** Sends email with the AWS SES API, when {@code app.email.provider=ses}. */
@Service
@ConditionalOnProperty(name = "app.email.provider", havingValue = "ses")
public class SesEmailService implements EmailService {

    private static final Logger log = LoggerFactory.getLogger(SesEmailService.class);

    private final SesClient sesClient;
    private final EmailProperties properties;

    public SesEmailService(SesClient sesClient, EmailProperties properties) {
        this.sesClient = sesClient;
        this.properties = properties;
    }

    @Override
    public void sendHtmlEmail(String toAddress, String subject, String htmlBody) {
        if (!properties.hasSender()) {
            throw new EmailSendException("Email isn't configured: set EMAIL_FROM to a verified SES sender.");
        }
        SendEmailRequest request = SendEmailRequest.builder()
                .source("\"" + properties.fromName().replace("\"", "") + "\" <" + properties.from() + ">")
                .destination(Destination.builder().toAddresses(toAddress).build())
                .message(Message.builder()
                        .subject(Content.builder().charset("UTF-8").data(subject).build())
                        .body(Body.builder()
                                .html(Content.builder().charset("UTF-8").data(htmlBody).build())
                                .text(Content.builder().charset("UTF-8").data(EmailText.toPlainText(htmlBody)).build())
                                .build())
                        .build())
                .build();
        try {
            String messageId = sesClient.sendEmail(request).messageId();
            log.info("Email sent via SES: messageId={}", messageId);
        } catch (SesException e) {
            throw new EmailSendException("SES didn't accept the email: " + e.getMessage(), e);
        }
    }
}
