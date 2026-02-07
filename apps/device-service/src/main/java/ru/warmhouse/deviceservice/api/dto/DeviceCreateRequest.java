package ru.warmhouse.deviceservice.api.dto;

import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

@Getter
@Setter
public class DeviceCreateRequest {
    private UUID houseId;
    private String deviceType;
    private String serialNumber;
    private String name;
    private String location; // e.g. "Living Room", "Kitchen"
    private String protocol; // HTTP|MQTT|null
    private Integer legacySensorId;
}

