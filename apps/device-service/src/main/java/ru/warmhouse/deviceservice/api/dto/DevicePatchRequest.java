package ru.warmhouse.deviceservice.api.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class DevicePatchRequest {
    private String name;
    private String location;
    private String status; // ONLINE|OFFLINE|ACTIVE|INACTIVE
}

