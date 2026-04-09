package com.healthcare.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class MedicalRecordResponse {
    private Integer id;
    private Integer appointmentId;
    private String patientName;
    private String doctorName;
    private String diagnosis;
    private String notes;
    private LocalDateTime createdAt;
}
