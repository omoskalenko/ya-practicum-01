package ru.warmhouse.deviceservice.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.warmhouse.deviceservice.api.dto.CommandRequest;
import ru.warmhouse.deviceservice.api.dto.CommandResponse;
import ru.warmhouse.deviceservice.domain.Device;
import ru.warmhouse.deviceservice.domain.DeviceStatus;
import ru.warmhouse.deviceservice.messaging.EventPublisher;
import ru.warmhouse.deviceservice.repo.DeviceRepository;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Service
public class DeviceCommandService {
    private final DeviceRepository deviceRepository;
    private final LegacyMonolithClient legacyMonolithClient;
    private final EventPublisher eventPublisher;

    public DeviceCommandService(
            DeviceRepository deviceRepository,
            LegacyMonolithClient legacyMonolithClient,
            EventPublisher eventPublisher
    ) {
        this.deviceRepository = deviceRepository;
        this.legacyMonolithClient = legacyMonolithClient;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public CommandResponse sendCommand(UUID deviceId, CommandRequest req) {
        Device device = deviceRepository.findById(deviceId)
                .orElseThrow(() -> new NotFoundException("device not found"));

        String routedTo;

        boolean legacy = device.getLegacySensorId() != null;
        if (legacy) {
            // legacy heating: proxy to monolith
            double value = 0;
            String status = "inactive";
            if ("turn_on".equals(req.getCommand())) {
                value = 1;
                status = "active";
                device.setStatus(DeviceStatus.ACTIVE);
            } else if ("turn_off".equals(req.getCommand())) {
                value = 0;
                status = "inactive";
                device.setStatus(DeviceStatus.INACTIVE);
            } else if ("set_value".equals(req.getCommand())) {
                value = req.getValue() == null ? 0 : req.getValue();
                status = "active";
                device.setStatus(DeviceStatus.ACTIVE);
            } else {
                throw new BadRequestException("unknown command");
            }

            legacyMonolithClient.patchSensorValue(device.getLegacySensorId(), value, status);
            routedTo = "legacy_monolith";
        } else {
            // migrated devices: MVP stub (no real device integration),
            // but we still update local device status for UX/demo.
            if ("turn_on".equals(req.getCommand())) {
                device.setStatus(DeviceStatus.ACTIVE);
            } else if ("turn_off".equals(req.getCommand())) {
                device.setStatus(DeviceStatus.INACTIVE);
            } else if ("set_value".equals(req.getCommand())) {
                // In MVP we don't have per-type validation; treat it as "active".
                device.setStatus(DeviceStatus.ACTIVE);
            } else {
                throw new BadRequestException("unknown command");
            }
            routedTo = "direct_device";
        }

        deviceRepository.save(device);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("event", "device.command_sent");
        payload.put("device_id", device.getId().toString());
        payload.put("command", req.getCommand());
        payload.put("value", req.getValue()); // may be null for turn_on/turn_off
        payload.put("routed_to", routedTo);
        payload.put("occurred_at", Instant.now().toString());
        eventPublisher.publish("device.command_sent", payload);

        return new CommandResponse("ok", routedTo);
    }
}

