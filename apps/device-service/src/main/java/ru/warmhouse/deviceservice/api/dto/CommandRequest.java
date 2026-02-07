package ru.warmhouse.deviceservice.api.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CommandRequest {
    private String command; // turn_on | turn_off | set_value
    private Double value;   // for set_value
}

