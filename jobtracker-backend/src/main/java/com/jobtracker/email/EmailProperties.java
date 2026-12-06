package com.jobtracker.email;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Sender settings shared by every provider.
 *
 * @param provider {@code smtp2go} or {@code ses}
 * @param from     the sender address; must be a verified sender (or on a verified domain) at the provider
 * @param fromName the display name shown to recipients
 */
@ConfigurationProperties(prefix = "app.email")
public record EmailProperties(String provider, String from, String fromName) {

    public EmailProperties {
        if (provider == null || provider.isBlank()) provider = "smtp2go";
        if (fromName == null || fromName.isBlank()) fromName = "JobTracker";
    }

    public boolean hasSender() {
        return from != null && !from.isBlank();
    }
}
