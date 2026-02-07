package ru.warmhouse.deviceservice.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Getter
@Setter
@Entity
@Table(name = "devices", indexes = {
        @Index(name = "idx_devices_house_id", columnList = "house_id"),
        @Index(name = "idx_devices_serial_number", columnList = "serial_number", unique = true)
})
public class Device {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "house_id", nullable = false)
    private UUID houseId;

    @Enumerated(EnumType.STRING)
    @Column(name = "device_type", nullable = false)
    private DeviceType deviceType;

    @Column(name = "serial_number", nullable = false, length = 128, unique = true)
    private String serialNumber;

    @Column(name = "name", length = 256)
    private String name;

    @Column(name = "location", length = 128)
    private String location;

    @Enumerated(EnumType.STRING)
    @Column(name = "protocol")
    private DeviceProtocol protocol;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private DeviceStatus status = DeviceStatus.OFFLINE;

    @Column(name = "legacy_sensor_id")
    private Integer legacySensorId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();
}

