package ru.warmhouse.deviceservice.api.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class CommandResponse {
    private String result;
    private String routedTo; // direct_device | legacy_monolith
}

