package org.example.iotms.device;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterDeviceRequest(
        @NotBlank @Size(max = 64) String serialNumber,
        @NotBlank @Size(max = 120) String name,
        @Size(max = 200) String location
) {
}
