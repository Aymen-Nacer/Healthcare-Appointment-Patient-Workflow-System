package com.healthcare.dto;

import com.healthcare.model.AppointmentStatus;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class UpdateAppointmentStatusRequest {

    @NotNull
    private AppointmentStatus newStatus;

    private Long rowVersion;
}
