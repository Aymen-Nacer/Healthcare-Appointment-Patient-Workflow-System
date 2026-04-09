package com.healthcare.controller;

import com.healthcare.config.JwtUserDetails;
import com.healthcare.dto.AppointmentResponse;
import com.healthcare.dto.CreateAppointmentRequest;
import com.healthcare.dto.ErrorResponse;
import com.healthcare.dto.UpdateAppointmentStatusRequest;
import com.healthcare.service.AppointmentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/appointments")
public class AppointmentsController {

    private final AppointmentService appointmentService;

    public AppointmentsController(AppointmentService appointmentService) {
        this.appointmentService = appointmentService;
    }

    @PostMapping
    @PreAuthorize("hasRole('Patient')")
    public ResponseEntity<?> createAppointment(@Valid @RequestBody CreateAppointmentRequest request,
                                               Authentication authentication) {
        JwtUserDetails details = getUserDetails(authentication);
        if (details == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();

        try {
            AppointmentResponse response = appointmentService.createAppointment(request, details.getUserId());
            return ResponseEntity.status(HttpStatus.CREATED).body(response);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(new ErrorResponse(e.getMessage()));
        } catch (AppointmentService.EntityNotFoundException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(new ErrorResponse(e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(new ErrorResponse(e.getMessage()));
        }
    }

    @GetMapping
    public ResponseEntity<?> getAppointments(@RequestParam(required = false) Integer doctorId,
                                             @RequestParam(required = false) Integer patientId,
                                             Authentication authentication) {
        JwtUserDetails details = getUserDetails(authentication);
        if (details == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();

        List<AppointmentResponse> result = appointmentService.getAppointments(
                doctorId, patientId, details.getUserId(), details.getRole());
        return ResponseEntity.ok(result);
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('Admin', 'Doctor')")
    public ResponseEntity<?> updateStatus(@PathVariable Integer id,
                                          @Valid @RequestBody UpdateAppointmentStatusRequest request,
                                          Authentication authentication) {
        JwtUserDetails details = getUserDetails(authentication);
        if (details == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();

        try {
            AppointmentResponse response = appointmentService.updateStatus(id, request, details.getUserId(), details.getRole());
            return ResponseEntity.ok(response);
        } catch (AppointmentService.EntityNotFoundException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(new ErrorResponse(e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.badRequest().body(new ErrorResponse(e.getMessage()));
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
