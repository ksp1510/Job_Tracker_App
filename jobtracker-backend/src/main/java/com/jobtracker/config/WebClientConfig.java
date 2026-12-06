// WebClient Configuration for API calls
package com.jobtracker.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.netty.http.client.HttpClient;
import reactor.netty.resources.ConnectionProvider;

import java.time.Duration;

@Configuration
public class WebClientConfig {

    /**
     * Pooled connections are closed after 20 idle seconds. Servers such as OpenAI drop idle
     * keep-alive connections on their side; reusing one fails with "Connection reset by peer".
     */
    @Bean(destroyMethod = "dispose")
    public ConnectionProvider outboundConnectionProvider() {
        return ConnectionProvider.builder("outbound")
                .maxIdleTime(Duration.ofSeconds(20))
                .maxLifeTime(Duration.ofMinutes(5))
                .evictInBackground(Duration.ofSeconds(30))
                .build();
    }

    @Bean
    public WebClient.Builder webClientBuilder(ConnectionProvider outboundConnectionProvider) {
        return WebClient.builder()
                .clientConnector(new ReactorClientHttpConnector(HttpClient.create(outboundConnectionProvider)))
                .codecs(configurer -> configurer.defaultCodecs().maxInMemorySize(1024 * 1024)); // 1MB
    }
}
