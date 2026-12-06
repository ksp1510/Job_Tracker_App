package com.jobtracker.email;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.ses.SesClient;

/** The AWS SES client, only when {@code app.email.provider=ses}. */
@Configuration
@ConditionalOnProperty(name = "app.email.provider", havingValue = "ses")
public class AwsSesConfig {

    @Bean
    public SesClient sesClient(@Value("${AWS_REGION:us-east-1}") String region) {
        return SesClient.builder().region(Region.of(region)).build();
    }
}
