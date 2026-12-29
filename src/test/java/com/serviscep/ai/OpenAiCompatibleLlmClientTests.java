package com.serviscep.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

class OpenAiCompatibleLlmClientTests {

    private HttpServer server;
    private AtomicReference<String> authorization;
    private AtomicReference<String> requestBody;
    private OpenAiCompatibleLlmClient client;

    @BeforeEach
    void setUp() throws Exception {
        authorization = new AtomicReference<>();
        requestBody = new AtomicReference<>();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", exchange -> {
            authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] body = """
                    {"choices":[{"message":{"content":"{\\"ok\\":true}"}}]}
                    """.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            try (var output = exchange.getResponseBody()) {
                output.write(body);
            }
        });
        server.start();
        URI endpoint = URI.create("http://127.0.0.1:" + server.getAddress().getPort()
                + "/v1/chat/completions");
        client = new OpenAiCompatibleLlmClient(
                new ObjectMapper(), endpoint, "test-model", "test-secret-value");
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    @Test
    void completeJson_callsConfiguredOpenAiCompatibleEndpoint() {
        String result = client.completeJson("system", "prompt");

        assertEquals("{\"ok\":true}", result);
        assertEquals("Bearer test-secret-value", authorization.get());
        assertTrue(requestBody.get().contains("\"model\":\"test-model\""));
        assertTrue(requestBody.get().contains("\"type\":\"json_object\""));
    }

    @Test
    void completeJson_doesNotExposeKeyInHttpError() throws Exception {
        server.removeContext("/v1/chat/completions");
        server.createContext("/v1/chat/completions", exchange -> {
            exchange.sendResponseHeaders(401, -1);
            exchange.close();
        });

        LlmUnavailableException exception = assertThrows(
                LlmUnavailableException.class,
                () -> client.completeJson("system", "prompt")
        );

        assertTrue(!exception.getMessage().contains("test-secret-value"));
    }

    @Test
    void completeJson_rejectsRemoteHttpBeforeSendingApiKey() {
        OpenAiCompatibleLlmClient insecureClient = new OpenAiCompatibleLlmClient(
                new ObjectMapper(),
                URI.create("http://api.example.test/v1/chat/completions"),
                "test-model",
                "test-secret-value"
        );

        assertThrows(
                LlmUnavailableException.class,
                () -> insecureClient.completeJson("system", "prompt")
        );
    }
}
