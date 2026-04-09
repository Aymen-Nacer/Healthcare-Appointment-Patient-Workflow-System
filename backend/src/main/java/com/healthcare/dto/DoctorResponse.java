package com.healthcare.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class DoctorResponse {
    private Integer doctorProfileId;
    private Integer userId;
    private String name;
    private String email;
    private String specialty;
}
