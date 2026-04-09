package com.healthcare.controller;

import com.healthcare.dto.DoctorResponse;
import com.healthcare.repository.DoctorProfileRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/doctors")
public class DoctorsController {

    private final DoctorProfileRepository doctorProfileRepository;

    public DoctorsController(DoctorProfileRepository doctorProfileRepository) {
        this.doctorProfileRepository = doctorProfileRepository;
    }

    @GetMapping
    public ResponseEntity<List<DoctorResponse>> getDoctors() {
        List<DoctorResponse> doctors = doctorProfileRepository.findAll().stream()
                .map(d -> new DoctorResponse(
                        d.getId(),
                        d.getUserId(),
                        d.getUser().getName(),
                        d.getUser().getEmail(),
                        d.getSpecialty()
                ))
                .collect(Collectors.toList());
        return ResponseEntity.ok(doctors);
    }
}
