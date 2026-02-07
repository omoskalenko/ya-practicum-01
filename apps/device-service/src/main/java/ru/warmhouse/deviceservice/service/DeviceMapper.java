package ru.warmhouse.deviceservice.service;

import ru.warmhouse.deviceservice.api.dto.DeviceResponse;
import ru.warmhouse.deviceservice.domain.Device;

public class DeviceMapper {
    public static DeviceResponse toResponse(Device d) {
        return DeviceResponse.builder()
                .id(d.getId())
                .houseId(d.getHouseId())
                .deviceType(d.getDeviceType().name())
                .serialNumber(d.getSerialNumber())
                .name(d.getName())
                .location(d.getLocation())
                .protocol(d.getProtocol() == null ? null : d.getProtocol().name())
                .status(d.getStatus().name())
                .legacySensorId(d.getLegacySensorId())
                .createdAt(d.getCreatedAt())
                .build();
    }
}

