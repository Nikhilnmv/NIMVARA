package com.nimvara.focus.ai;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimvara.focus.ai.dto.FocusAiScreenshotEvent;
import com.nimvara.focus.ai.dto.FocusAiStartSessionRequest;
import com.nimvara.focus.ai.dto.FocusAiStartSessionResponse;
import com.nimvara.focus.ai.dto.FocusAiMonitorModeRequest;
import com.nimvara.focus.ai.dto.FocusAiMonitorStatusResponse;
import com.nimvara.focus.ai.dto.FocusAiStopSessionRequest;
import com.nimvara.focus.ai.dto.FocusAiHealthResponse;
import com.nimvara.focus.ai.dto.FocusAiSummaryResponse;
import com.nimvara.focus.ai.dto.FocusAiTimelineResponse;
import com.nimvara.focus.model.FocusContextType;
import com.nimvara.focus.model.FocusMonitorMode;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

@Component
@RequiredArgsConstructor
public class FocusAiClient {

    private final FocusAiProperties properties;
    private final ObjectMapper objectMapper;

    private HttpClient httpClient() {
        return HttpClient.newBuilder()
                .connectTimeout(properties.getConnectTimeout())
                .build();
    }

    public boolean isEnabled() {
        return properties.isEnabled();
    }

    public FocusAiStartSessionResponse startSession(Long userId,
                                                    FocusContextType contextType,
                                                    Long targetId,
                                                    String targetLabel,
                                                    FocusMonitorMode monitorMode) {
        assertEnabled();
        FocusMonitorMode effectiveMode = monitorMode != null
                ? monitorMode
                : FocusMonitorMode.fromConfig(properties.getMode());
        FocusAiStartSessionRequest payload = new FocusAiStartSessionRequest(
                userId,
                contextType.name(),
                targetId,
                targetLabel,
                effectiveMode.getAiMode(),
                effectiveMode.getAiWindowMode()
        );
        return sendJson("POST", "/session/start", payload, FocusAiStartSessionResponse.class);
    }

    public FocusAiHealthResponse getHealth() {
        assertEnabled();
        return sendRequest(buildGet("/health"), FocusAiHealthResponse.class);
    }

    public FocusAiHealthResponse getHealthOrNull() {
        if (!properties.isEnabled()) {
            return null;
        }
        try {
            return getHealth();
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    public FocusAiSummaryResponse stopSession(String aiSessionId) {
        assertEnabled();
        return sendJson("POST", "/session/stop", new FocusAiStopSessionRequest(aiSessionId), FocusAiSummaryResponse.class);
    }

    public FocusAiMonitorStatusResponse getMonitorStatus(String aiSessionId) {
        assertEnabled();
        return sendRequest(buildGet("/session/" + encode(aiSessionId) + "/monitor"), FocusAiMonitorStatusResponse.class);
    }

    public FocusAiMonitorStatusResponse updateMonitorMode(String aiSessionId, FocusMonitorMode monitorMode) {
        assertEnabled();
        return sendJson(
                "POST",
                "/session/" + encode(aiSessionId) + "/monitor",
                new FocusAiMonitorModeRequest(monitorMode.getAiWindowMode()),
                FocusAiMonitorStatusResponse.class
        );
    }

    public FocusAiSummaryResponse getReport(String aiSessionId) {
        assertEnabled();
        return sendRequest(buildGet("/session/" + encode(aiSessionId) + "/report"), FocusAiSummaryResponse.class);
    }

    public FocusAiTimelineResponse getTimeline(String aiSessionId) {
        assertEnabled();
        return sendRequest(buildGet("/session/" + encode(aiSessionId) + "/timeline"), FocusAiTimelineResponse.class);
    }

    public byte[] downloadScreenshot(String aiSessionId, FocusAiScreenshotEvent screenshotEvent) {
        assertEnabled();
        String filename = screenshotFilename(screenshotEvent.imagePath());
        HttpRequest request = buildGet("/session/" + encode(aiSessionId) + "/screenshots/file/" + encode(filename));
        try {
            HttpResponse<byte[]> response = httpClient().send(request, HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                return response.body();
            }
            throw new FocusAiClientException("AI screenshot download failed with status " + response.statusCode());
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new FocusAiClientException("Failed to download screenshot from AI service", exception);
        } catch (IOException exception) {
            throw new FocusAiClientException("Failed to download screenshot from AI service at " + properties.getBaseUrl() + ": " + exception.getMessage(), exception);
        }
    }

    public String screenshotFilename(String imagePath) {
        if (imagePath == null || imagePath.isBlank()) {
            throw new FocusAiClientException("AI screenshot path is empty");
        }
        int slashIndex = imagePath.lastIndexOf('/');
        return slashIndex >= 0 ? imagePath.substring(slashIndex + 1) : imagePath;
    }

    private void assertEnabled() {
        if (!properties.isEnabled()) {
            throw new FocusAiClientException("AI integration is disabled");
        }
    }

    private <T> T sendJson(String method, String path, Object payload, Class<T> responseType) {
        try {
            String body = objectMapper.writeValueAsString(payload);
            HttpRequest request = HttpRequest.newBuilder(baseUri(path))
                    .timeout(properties.getReadTimeout())
                    .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                    .method(method, HttpRequest.BodyPublishers.ofString(body))
                    .build();
            return sendRequest(request, responseType);
        } catch (JsonProcessingException exception) {
            throw new FocusAiClientException("Failed to serialize AI request payload", exception);
        }
    }

    private HttpRequest buildGet(String path) {
        return HttpRequest.newBuilder(baseUri(path))
                .timeout(properties.getReadTimeout())
                .header(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
                .GET()
                .build();
    }

    private <T> T sendRequest(HttpRequest request, Class<T> responseType) {
        try {
            HttpResponse<String> response = httpClient().send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new FocusAiClientException("AI service call failed with status " + response.statusCode() + ": " + response.body());
            }
            return objectMapper.readValue(response.body(), responseType);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new FocusAiClientException("Failed to call AI service at " + properties.getBaseUrl() + ": " + exception.getMessage(), exception);
        } catch (IOException exception) {
            throw new FocusAiClientException("Failed to call AI service at " + properties.getBaseUrl() + ": " + exception.getMessage(), exception);
        }
    }

    private URI baseUri(String path) {
        String baseUrl = properties.getBaseUrl();
        String normalizedBase = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        String normalizedPath = path.startsWith("/") ? path : "/" + path;
        return URI.create(normalizedBase + normalizedPath);
    }

    private String encode(String raw) {
        return URLEncoder.encode(raw, StandardCharsets.UTF_8);
    }
}
