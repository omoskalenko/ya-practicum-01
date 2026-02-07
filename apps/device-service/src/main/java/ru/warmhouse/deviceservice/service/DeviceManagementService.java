package ru.warmhouse.deviceservice.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.warmhouse.deviceservice.api.dto.DeviceCreateRequest;
import ru.warmhouse.deviceservice.api.dto.DevicePatchRequest;
import ru.warmhouse.deviceservice.domain.Device;
import ru.warmhouse.deviceservice.domain.DeviceProtocol;
import ru.warmhouse.deviceservice.domain.DeviceStatus;
import ru.warmhouse.deviceservice.domain.DeviceType;
import ru.warmhouse.deviceservice.messaging.EventPublisher;
import ru.warmhouse.deviceservice.repo.DeviceRepository;

import java.time.Instant;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Service
public class DeviceManagementService {
    private final DeviceRepository deviceRepository;
    private final EventPublisher eventPublisher;

    public DeviceManagementService(DeviceRepository deviceRepository, EventPublisher eventPublisher) {
        this.deviceRepository = deviceRepository;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public Device register(DeviceCreateRequest req) {
        if (req.getHouseId() == null) throw new BadRequestException("houseId is required");
        if (req.getDeviceType() == null || req.getDeviceType().isBlank()) throw new BadRequestException("deviceType is required");
        if (req.getSerialNumber() == null || req.getSerialNumber().isBlank()) throw new BadRequestException("serialNumber is required");

        Device d = new Device();
        d.setHouseId(req.getHouseId());
        d.setDeviceType(parseDeviceType(req.getDeviceType()));
        d.setSerialNumber(req.getSerialNumber());
        d.setName(req.getName());
        d.setLocation(req.getLocation());
        d.setProtocol(parseProtocol(req.getProtocol()));
        d.setLegacySensorId(req.getLegacySensorId());
        d.setStatus(DeviceStatus.OFFLINE);

        d = deviceRepository.save(d);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("event", "device.registered");
        payload.put("device_id", d.getId().toString());
        payload.put("house_id", d.getHouseId().toString());
        payload.put("device_type", d.getDeviceType().name());
        payload.put("serial_number", d.getSerialNumber());
        payload.put("legacy_sensor_id", d.getLegacySensorId()); // may be null
        payload.put("occurred_at", Instant.now().toString());
        eventPublisher.publish("device.registered", payload);

        return d;
    }

    public Device get(UUID id) {
        return deviceRepository.findById(id).orElseThrow(() -> new NotFoundException("device not found"));
    }

    public List<Device> listByHouse(UUID houseId) {
        return deviceRepository.findAllByHouseId(houseId);
    }

    @Transactional
    public Device patch(UUID id, DevicePatchRequest req) {
        Device d = get(id);
        if (req.getName() != null) d.setName(req.getName());
        if (req.getLocation() != null) d.setLocation(req.getLocation());
        if (req.getStatus() != null) d.setStatus(parseStatus(req.getStatus()));
        return deviceRepository.save(d);
    }

    private DeviceType parseDeviceType(String val) {
        try {
            return DeviceType.valueOf(val);
        } catch (Exception e) {
            throw new BadRequestException("invalid deviceType");
        }
    }

    private DeviceProtocol parseProtocol(String val) {
        if (val == null || val.isBlank()) return null;
        try {
            return DeviceProtocol.valueOf(val);
        } catch (Exception e) {
            throw new BadRequestException("invalid protocol");
        }
    }

    private DeviceStatus parseStatus(String val) {
        try {
            return DeviceStatus.valueOf(val);
        } catch (Exception e) {
            throw new BadRequestException("invalid status");
        }
    }
}

