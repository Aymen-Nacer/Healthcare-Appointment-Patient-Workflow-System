package com.healthcare.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class CreateMedicalRecordRequest {

    @NotNull
    private Integer appointmentId;

    @NotBlank
    private String diagnosis;

    private String notes = "";
}
