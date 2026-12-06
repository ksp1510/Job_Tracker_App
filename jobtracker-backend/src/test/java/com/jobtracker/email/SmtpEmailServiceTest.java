package com.jobtracker.email;

import jakarta.mail.Multipart;
import jakarta.mail.Session;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;

import java.io.ByteArrayOutputStream;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SmtpEmailServiceTest {

    private final JavaMailSender mailSender = mock(JavaMailSender.class);

    SmtpEmailServiceTest() {
        when(mailSender.createMimeMessage()).thenAnswer(i -> new MimeMessage(Session.getInstance(new Properties())));
    }

    @Test
    void sendsHtmlWithPlainTextAlternativeFromTheConfiguredSender() throws Exception {
        var service = new SmtpEmailService(mailSender, new EmailProperties("smtp2go", "alerts@example.com", "JobTracker"));

        service.sendHtmlEmail("user@example.com", "Follow up: Acme", "<h1>Follow up</h1><p>Acme &amp; Co</p>");

        ArgumentCaptor<MimeMessage> sent = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(sent.capture());
        MimeMessage message = sent.getValue();
        InternetAddress from = (InternetAddress) message.getFrom()[0];
        assertThat(from.getAddress()).isEqualTo("alerts@example.com");
        assertThat(from.getPersonal()).isEqualTo("JobTracker");
        assertThat(message.getAllRecipients()).extracting(Object::toString).containsExactly("user@example.com");
        assertThat(message.getSubject()).isEqualTo("Follow up: Acme");

        assertThat(message.getContent()).isInstanceOf(Multipart.class);
        ByteArrayOutputStream raw = new ByteArrayOutputStream();
        message.saveChanges();
        message.writeTo(raw);
        String wire = raw.toString();
        assertThat(wire).contains("text/plain").contains("text/html").contains("Acme & Co");
    }

    @Test
    void refusesToSendWithoutASender() {
        var service = new SmtpEmailService(mailSender, new EmailProperties("smtp2go", "", null));

        assertThatThrownBy(() -> service.sendHtmlEmail("user@example.com", "s", "<p>b</p>"))
                .isInstanceOf(EmailSendException.class)
                .hasMessageContaining("EMAIL_FROM");
        verify(mailSender, never()).send(any(MimeMessage.class));
    }

    @Test
    void wrapsSmtpFailures() {
        var service = new SmtpEmailService(mailSender, new EmailProperties("smtp2go", "alerts@example.com", "JobTracker"));
        doThrow(new MailSendException("535 Authentication failed")).when(mailSender).send(any(MimeMessage.class));

        assertThatThrownBy(() -> service.sendHtmlEmail("user@example.com", "s", "<p>b</p>"))
                .isInstanceOf(EmailSendException.class)
                .hasMessageContaining("535");
    }

    @Test
    void plainTextKeepsTheWordsAndDropsTheMarkup() {
        String text = EmailText.toPlainText(
                "<html><head><style>p{color:red}</style></head><body><h1>Hi</h1><p>Line one<br>Line two</p></body></html>");
        assertThat(text).isEqualTo("Hi\nLine one\nLine two");
    }
}
