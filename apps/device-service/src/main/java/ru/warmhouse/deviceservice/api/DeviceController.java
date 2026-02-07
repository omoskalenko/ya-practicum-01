package ru.warmhouse.deviceservice.api;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ru.warmhouse.deviceservice.api.dto.*;
import ru.warmhouse.deviceservice.domain.Device;
import ru.warmhouse.deviceservice.service.DeviceCommandService;
import ru.warmhouse.deviceservice.service.DeviceManagementService;
import ru.warmhouse.deviceservice.service.DeviceMapper;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/v1")
public class DeviceController {
    private final DeviceManagementService deviceManagementService;
    private final DeviceCommandService deviceCommandService;

    public DeviceController(DeviceManagementService deviceManagementService, DeviceCommandService deviceCommandService) {
        this.deviceManagementService = deviceManagementService;
        this.deviceCommandService = deviceCommandService;
    }

    @PostMapping("/devices")
    public ResponseEntity<DeviceResponse> register(@RequestBody DeviceCreateRequest req) {
        Device d = deviceManagementService.register(req);
        return ResponseEntity.status(HttpStatus.CREATED).body(DeviceMapper.toResponse(d));
    }

    @GetMapping("/devices/{deviceId}")
    public DeviceResponse get(@PathVariable UUID deviceId) {
        return DeviceMapper.toResponse(deviceManagementService.get(deviceId));
    }

    @PatchMapping("/devices/{deviceId}")
    public DeviceResponse patch(@PathVariable UUID deviceId, @RequestBody DevicePatchRequest req) {
        return DeviceMapper.toResponse(deviceManagementService.patch(deviceId, req));
    }

    @GetMapping("/houses/{houseId}/devices")
    public List<DeviceResponse> listByHouse(@PathVariable UUID houseId) {
        return deviceManagementService.listByHouse(houseId).stream().map(DeviceMapper::toResponse).toList();
    }

    @PostMapping("/devices/{deviceId}/commands")
    public CommandResponse command(@PathVariable UUID deviceId, @RequestBody CommandRequest req) {
        return deviceCommandService.sendCommand(deviceId, req);
    }
}

