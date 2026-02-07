package ru.warmhouse.deviceservice.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Map;

@Component
public class LegacyMonolithClient {
    private final RestClient restClient;

    public LegacyMonolithClient(@Value("${legacy.monolith.base-url}") String baseUrl) {
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .build();
    }

    public void patchSensorValue(int sensorId, double value, String status) {
        restClient.patch()
                .uri("/api/v1/sensors/{id}/value", sensorId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(
                        "value", value,
                        "status", status
                ))
                .retrieve()
                .toBodilessEntity();
    }
}

