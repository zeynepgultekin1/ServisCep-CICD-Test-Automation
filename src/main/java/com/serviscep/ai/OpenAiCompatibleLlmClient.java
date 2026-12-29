package com.serviscep.ai;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class OpenAiCompatibleLlmClient implements LlmClient {

    private static final int MAX_RESPONSE_LENGTH = 100_000;

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final URI endpoint;
    private final String model;
    private final String apiKey;

    public OpenAiCompatibleLlmClient(
            ObjectMapper objectMapper,
            @Value("${app.ai.endpoint}") URI endpoint,
            @Value("${app.ai.model}") String model,
            @Value("${app.ai.api-key}") String apiKey) {
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
        this.objectMapper = objectMapper;
        this.endpoint = endpoint;
        this.model = model;
        this.apiKey = apiKey;
    }

    @Override
    public String completeJson(String systemPrompt, String userPrompt) {
        boolean https = "https".equalsIgnoreCase(endpoint.getScheme());
        boolean localHttp = "http".equalsIgnoreCase(endpoint.getScheme())
                && endpoint.getHost() != null
                && java.util.Set.of("localhost", "127.0.0.1", "::1", "[::1]")
                        .contains(endpoint.getHost().toLowerCase(java.util.Locale.ROOT));
        if (!https && !localHttp) {
            throw new LlmUnavailableException(
                    "LLM endpoint HTTPS olmalı; HTTP yalnızca localhost için kullanılabilir.");
        }
        if (model == null || model.isBlank() || apiKey == null || apiKey.isBlank()) {
            throw new LlmUnavailableException("LLM model ve API anahtarı yapılandırılmalıdır.");
        }

        try {
            var payload = objectMapper.createObjectNode()
                    .put("model", model);
            payload.set("response_format", objectMapper.createObjectNode().put("type", "json_object"));
            payload.set("messages", objectMapper.createArrayNode()
                            .add(objectMapper.createObjectNode()
                                    .put("role", "system")
                                    .put("content", systemPrompt))
                            .add(objectMapper.createObjectNode()
                                    .put("role", "user")
                                    .put("content", userPrompt)));
            byte[] requestBody = objectMapper.writeValueAsBytes(payload);
            HttpRequest request = HttpRequest.newBuilder(endpoint)
                    .timeout(Duration.ofSeconds(45))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + apiKey)
                    .POST(HttpRequest.BodyPublishers.ofByteArray(requestBody))
                    .build();
            HttpResponse<InputStream> response = httpClient.send(
                    request, HttpResponse.BodyHandlers.ofInputStream());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                response.body().close();
                throw new LlmUnavailableException("LLM isteği başarısız oldu (HTTP "
                        + response.statusCode() + ").");
            }
            String responseBody;
            try (InputStream responseStream = response.body()) {
                byte[] responseBytes = responseStream.readNBytes(MAX_RESPONSE_LENGTH + 1);
                if (responseBytes.length > MAX_RESPONSE_LENGTH) {
                    throw new LlmUnavailableException("LLM yanıtı izin verilen boyutu aştı.");
                }
                responseBody = new String(responseBytes, java.nio.charset.StandardCharsets.UTF_8);
            }
            JsonNode firstChoice = objectMapper.readTree(responseBody)
                    .path("choices").values().stream().findFirst().orElse(null);
            JsonNode content = firstChoice == null
                    ? null
                    : firstChoice.path("message").path("content");
            if (content == null || !content.isString() || content.stringValue().isBlank()) {
                throw new LlmUnavailableException("LLM yanıtında JSON içerik bulunamadı.");
            }
            return content.stringValue();
        } catch (IOException exception) {
            throw new LlmUnavailableException("LLM yanıtı okunamadı.");
        } catch (JacksonException exception) {
            throw new LlmUnavailableException("LLM yanıtı geçerli JSON değil.");
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new LlmUnavailableException("LLM isteği kesintiye uğradı.");
        }
    }
}
