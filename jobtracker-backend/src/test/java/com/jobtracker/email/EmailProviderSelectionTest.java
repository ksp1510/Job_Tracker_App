package com.jobtracker.email;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.mail.MailSenderAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

import static org.assertj.core.api.Assertions.assertThat;

class EmailProviderSelectionTest {

    @Configuration
    @EnableConfigurationProperties(EmailProperties.class)
    @Import({SmtpEmailService.class, SesEmailService.class, AwsSesConfig.class})
    static class EmailConfig {
    }

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(MailSenderAutoConfiguration.class))
            .withUserConfiguration(EmailConfig.class)
            .withPropertyValues("spring.mail.host=mail.smtp2go.com", "AWS_REGION=us-east-1");

    @Test
    void usesSmtp2goByDefault() {
        runner.run(context -> {
            assertThat(context).hasSingleBean(EmailService.class);
            assertThat(context.getBean(EmailService.class)).isInstanceOf(SmtpEmailService.class);
            assertThat(context).doesNotHaveBean(software.amazon.awssdk.services.ses.SesClient.class);
        });
    }

    @Test
    void usesSesWhenAskedTo() {
        runner.withPropertyValues("app.email.provider=ses").run(context -> {
            assertThat(context).hasSingleBean(EmailService.class);
            assertThat(context.getBean(EmailService.class)).isInstanceOf(SesEmailService.class);
        });
    }
}
