package com.healthcare.service;

import com.healthcare.dto.AppointmentResponse;
import com.healthcare.dto.CreateAppointmentRequest;
import com.healthcare.dto.UpdateAppointmentStatusRequest;
import com.healthcare.model.*;
import com.healthcare.repository.AppointmentRepository;
import com.healthcare.repository.DoctorProfileRepository;
import com.healthcare.repository.MedicalRecordRepository;
import com.healthcare.repository.PatientProfileRepository;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class AppointmentService {

    private final AppointmentRepository appointmentRepository;
    private final PatientProfileRepository patientProfileRepository;
    private final DoctorProfileRepository doctorProfileRepository;
    private final MedicalRecordRepository medicalRecordRepository;
    private final AuditLogService auditLogService;

    public AppointmentService(AppointmentRepository appointmentRepository,
                              PatientProfileRepository patientProfileRepository,
                              DoctorProfileRepository doctorProfileRepository,
                              MedicalRecordRepository medicalRecordRepository,
                              AuditLogService auditLogService) {
        this.appointmentRepository = appointmentRepository;
        this.patientProfileRepository = patientProfileRepository;
        this.doctorProfileRepository = doctorProfileRepository;
        this.medicalRecordRepository = medicalRecordRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public AppointmentResponse createAppointment(CreateAppointmentRequest request, Integer patientUserId) {
        if (request.getStartTime().isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("Cannot book an appointment in the past.");
        }
        if (request.getEndTime().isBefore(request.getStartTime()) || request.getEndTime().isEqual(request.getStartTime())) {
            throw new IllegalArgumentException("EndTime must be after StartTime.");
        }

        PatientProfile patientProfile = patientProfileRepository.findByUserId(patientUserId)
                .orElseThrow(() -> new IllegalStateException("Patient profile not found for the current user."));

        DoctorProfile doctorProfile = doctorProfileRepository.findById(request.getDoctorId())
                .orElseThrow(() -> new EntityNotFoundException("Doctor with ID " + request.getDoctorId() + " not found."));

        boolean hasOverlap = appointmentRepository.hasOverlap(
                request.getDoctorId(), AppointmentStatus.Cancelled,
                request.getStartTime(), request.getEndTime());

        if (hasOverlap) {
            throw new IllegalStateException("The doctor already has an appointment during this time slot.");
        }

        Appointment appointment = new Appointment();
        appointment.setPatientId(patientProfile.getId());
        appointment.setDoctorId(request.getDoctorId());
        appointment.setStartTime(request.getStartTime());
        appointment.setEndTime(request.getEndTime());
        appointment.setStatus(AppointmentStatus.Scheduled);
        appointmentRepository.save(appointment);

        auditLogService.log(
                "AppointmentCreated",
                patientUserId,
                "Appointment",
                appointment.getId(),
                "PatientId=" + patientProfile.getId() + ", DoctorId=" + request.getDoctorId() + ", StartTime=" + request.getStartTime());

        return mapToResponse(appointment, patientProfile, doctorProfile);
    }

    @Transactional(readOnly = true)
    public List<AppointmentResponse> getAppointments(Integer doctorId, Integer patientId,
                                                     Integer requestingUserId, String requestingRole) {
        List<Appointment> appointments;

        if ("Patient".equals(requestingRole)) {
            PatientProfile pp = patientProfileRepository.findByUserId(requestingUserId).orElse(null);
            if (pp != null) {
                appointments = appointmentRepository.findByPatientIdOrderByStartTimeDesc(pp.getId());
            } else {
                appointments = List.of();
            }
        } else if ("Doctor".equals(requestingRole)) {
            DoctorProfile dp = doctorProfileRepository.findByUserId(requestingUserId).orElse(null);
            if (dp != null) {
                appointments = appointmentRepository.findByDoctorIdOrderByStartTimeDesc(dp.getId());
            } else {
                appointments = List.of();
            }
        } else {
            if (doctorId != null && patientId != null) {
                appointments = appointmentRepository.findByDoctorIdAndPatientIdOrderByStartTimeDesc(doctorId, patientId);
            } else if (doctorId != null) {
                appointments = appointmentRepository.findByDoctorIdOrderByStartTimeDesc(doctorId);
            } else if (patientId != null) {
                appointments = appointmentRepository.findByPatientIdOrderByStartTimeDesc(patientId);
            } else {
                appointments = appointmentRepository.findAllByOrderByStartTimeDesc();
            }
        }

        return appointments.stream().map(a -> {
            PatientProfile pp = a.getPatient();
            DoctorProfile dp = a.getDoctor();
            return mapToResponse(a, pp, dp);
        }).collect(Collectors.toList());
    }

    @Transactional
    public AppointmentResponse updateStatus(Integer appointmentId, UpdateAppointmentStatusRequest request,
                                            Integer performingUserId, String performingRole) {
        Appointment appointment = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new EntityNotFoundException("Appointment with ID " + appointmentId + " not found."));

        if (appointment.getStatus() == AppointmentStatus.Completed) {
            throw new IllegalStateException("Cannot modify a completed appointment.");
        }

        validateStatusTransition(appointment.getStatus(), request.getNewStatus(), performingRole);

        if (request.getNewStatus() == AppointmentStatus.Completed) {
            boolean hasRecord = medicalRecordRepository.existsByAppointmentId(appointmentId);
            if (!hasRecord) {
                throw new IllegalStateException("Cannot complete appointment without a medical record.");
            }
        }

        if ("Doctor".equals(performingRole)) {
            DoctorProfile dp = doctorProfileRepository.findByUserId(performingUserId)
                    .orElseThrow(() -> new SecurityException("Doctor profile not found."));
            if (!dp.getId().equals(appointment.getDoctorId())) {
                throw new SecurityException("You can only update appointments assigned to you.");
            }
        }

        AppointmentStatus previousStatus = appointment.getStatus();
        appointment.setStatus(request.getNewStatus());

        try {
            appointmentRepository.save(appointment);
        } catch (ObjectOptimisticLockingFailureException e) {
            throw new IllegalStateException("The appointment was modified by another user. Please refresh and try again.");
        }

        auditLogService.log(
                "AppointmentStatusChanged",
                performingUserId,
                "Appointment",
                appointment.getId(),
                "From=" + previousStatus + ", To=" + request.getNewStatus());

        PatientProfile pp = appointment.getPatient();
        DoctorProfile dp = appointment.getDoctor();
        return mapToResponse(appointment, pp, dp);
    }

    private void validateStatusTransition(AppointmentStatus current, AppointmentStatus next, String role) {
        boolean allowed = false;

        if (current == AppointmentStatus.Scheduled && next == AppointmentStatus.Confirmed && "Admin".equals(role)) allowed = true;
        if (current == AppointmentStatus.Scheduled && next == AppointmentStatus.Cancelled && "Admin".equals(role)) allowed = true;
        if (current == AppointmentStatus.Confirmed && next == AppointmentStatus.Cancelled && "Admin".equals(role)) allowed = true;
        if (current == AppointmentStatus.Confirmed && next == AppointmentStatus.InProgress && "Doctor".equals(role)) allowed = true;
        if (current == AppointmentStatus.InProgress && next == AppointmentStatus.Completed && "Doctor".equals(role)) allowed = true;

        if (!allowed) {
            throw new IllegalStateException(
                    "Transition from '" + current + "' to '" + next + "' is not allowed for role '" + role + "'.");
        }
    }

    private AppointmentResponse mapToResponse(Appointment a, PatientProfile pp, DoctorProfile dp) {
        AppointmentResponse resp = new AppointmentResponse();
        resp.setId(a.getId());
        resp.setPatientId(a.getPatientId());
        resp.setPatientName(pp != null && pp.getUser() != null ? pp.getUser().getName() : "");
        resp.setDoctorId(a.getDoctorId());
        resp.setDoctorName(dp != null && dp.getUser() != null ? dp.getUser().getName() : "");
        resp.setDoctorSpecialty(dp != null ? dp.getSpecialty() : "");
        resp.setStartTime(a.getStartTime());
        resp.setEndTime(a.getEndTime());
        resp.setStatus(a.getStatus().name());
        resp.setRowVersion(a.getVersion());
        return resp;
    }

    public static class EntityNotFoundException extends RuntimeException {
        public EntityNotFoundException(String message) {
            super(message);
        }
    }
}
