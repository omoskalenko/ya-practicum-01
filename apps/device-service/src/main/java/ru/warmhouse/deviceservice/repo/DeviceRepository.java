package ru.warmhouse.deviceservice.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.warmhouse.deviceservice.domain.Device;

import java.util.List;
import java.util.UUID;

public interface DeviceRepository extends JpaRepository<Device, UUID> {
    List<Device> findAllByHouseId(UUID houseId);
}

