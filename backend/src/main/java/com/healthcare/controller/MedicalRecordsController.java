package com.healthcare.controller;

import com.healthcare.config.JwtUserDetails;
import com.healthcare.dto.CreateMedicalRecordRequest;
import com.healthcare.dto.ErrorResponse;
import com.healthcare.dto.MedicalRecordResponse;
import com.healthcare.service.AppointmentService;
import com.healthcare.service.MedicalRecordService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/medical-records")
public class MedicalRecordsController {

    private final MedicalRecordService medicalRecordService;

    public MedicalRecordsController(MedicalRecordService medicalRecordService) {
        this.medicalRecordService = medicalRecordService;
    }

    @PostMapping
    @PreAuthorize("hasRole('Doctor')")
    public ResponseEntity<?> createMedicalRecord(@Valid @RequestBody CreateMedicalRecordRequest request,
                                                 Authentication authentication) {
        JwtUserDetails details = getUserDetails(authentication);
        if (details == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();

        try {
            MedicalRecordResponse response = medicalRecordService.create(request, details.getUserId());
            return ResponseEntity.status(HttpStatus.CREATED).body(response);
        } catch (AppointmentService.EntityNotFoundException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(new ErrorResponse(e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(new ErrorResponse(e.getMessage()));
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(new ErrorResponse(e.getMessage()));
        }
    }

    @GetMapping("/{appointmentId}")
    public ResponseEntity<?> getByAppointmentId(@PathVariable Integer appointmentId,
                                                Authentication authentication) {
        JwtUserDetails details = getUserDetails(authentication);
        if (details == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();

        try {
            MedicalRecordResponse response = medicalRecordService.getByAppointmentId(
                    appointmentId, details.getUserId(), details.getRole());
            return ResponseEntity.ok(response);
        } catch (AppointmentService.EntityNotFoundException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(new ErrorResponse(e.getMessage()));
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(new ErrorResponse(e.getMessage()));
        }
    }

    private JwtUserDetails getUserDetails(Authentication authentication) {
        if (authentication == null || authentication.getDetails() == null) return null;
        if (authentication.getDetails() instanceof JwtUserDetails) {
            return (JwtUserDetails) authentication.getDetails();
        }
        return null;
    }
}
