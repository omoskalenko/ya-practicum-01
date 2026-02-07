package ru.warmhouse.deviceservice.api.dto;

import lombok.Builder;
import lombok.Getter;

import java.time.Instant;
import java.util.UUID;

@Getter
@Builder
public class DeviceResponse {
    private UUID id;
    private UUID houseId;
    private String deviceType;
    private String serialNumber;
    private String name;
    private String location;
    private String protocol;
    private String status;
    private Integer legacySensorId;
    private Instant createdAt;
}

