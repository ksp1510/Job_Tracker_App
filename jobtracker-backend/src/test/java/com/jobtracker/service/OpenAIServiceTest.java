package com.jobtracker.service;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.reactive.function.client.WebClient;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Talks to a local stand-in for the OpenAI API. */
class OpenAIServiceTest {

    private HttpServer server;
    private final AtomicReference<String> lastBody = new AtomicReference<>();
    private final AtomicReference<String> lastAuth = new AtomicReference<>();
    private OpenAIService service;

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/embeddings", ex -> {
            lastBody.set(new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            lastAuth.set(ex.getRequestHeaders().getFirst("Authorization"));
            // Out of order on purpose: results must be placed by "index".
            respond(ex, """
                    {"data":[{"index":1,"embedding":[0.0,1.0]},{"index":0,"embedding":[1.0,0.0]}]}""");
        });
        server.createContext("/v1/chat/completions", ex -> {
            lastBody.set(new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            respond(ex, """
                    {"choices":[{"message":{"content":"{\\"fitSummary\\":\\"Good fit\\"}"}}]}""");
        });
        server.start();

        service = new OpenAIService(WebClient.builder());
        ReflectionTestUtils.setField(service, "apiKey", "test-key");
        ReflectionTestUtils.setField(service, "model", "gpt-5-mini");
        ReflectionTestUtils.setField(service, "baseUrl", "http://127.0.0.1:" + server.getAddress().getPort());
        ReflectionTestUtils.setField(service, "embeddingModel", "text-embedding-3-small");
        ReflectionTestUtils.setField(service, "embeddingDimensions", 512);
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private static void respond(com.sun.net.httpserver.HttpExchange ex, String json) throws java.io.IOException {
        byte[] b = json.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().add("Content-Type", "application/json");
        ex.sendResponseHeaders(200, b.length);
        ex.getResponseBody().write(b);
        ex.close();
    }

    @Test
    void embedsInInputOrderWithTheConfiguredModelAndSize() {
        List<double[]> vectors = service.embed(List.of("first", "second"));

        assertThat(vectors.get(0)).containsExactly(1.0, 0.0);
        assertThat(vectors.get(1)).containsExactly(0.0, 1.0);
        assertThat(lastBody.get()).contains("\"model\":\"text-embedding-3-small\"", "\"dimensions\":512", "\"first\"", "\"second\"");
        assertThat(lastAuth.get()).isEqualTo("Bearer test-key");
        assertThat(service.embeddingModel()).isEqualTo("text-embedding-3-small@512");
    }

    @Test
    void chatJsonAsksForJsonAndReturnsTheObject() {
        String json = service.chatJson("system prompt", "user content");

        assertThat(json).isEqualTo("{\"fitSummary\":\"Good fit\"}");
        assertThat(lastBody.get()).contains("\"response_format\":{\"type\":\"json_object\"}", "system prompt", "user content");
    }

    @Test
    void refusesWithoutAKey() {
        ReflectionTestUtils.setField(service, "apiKey", "");
        assertThat(service.isConfigured()).isFalse();
        assertThatThrownBy(() -> service.embed(List.of("x"))).isInstanceOf(IllegalStateException.class);
    }
}
