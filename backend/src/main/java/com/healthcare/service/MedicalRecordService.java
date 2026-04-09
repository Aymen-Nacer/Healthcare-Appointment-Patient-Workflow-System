package com.healthcare.service;

import com.healthcare.dto.CreateMedicalRecordRequest;
import com.healthcare.dto.MedicalRecordResponse;
import com.healthcare.model.*;
import com.healthcare.repository.AppointmentRepository;
import com.healthcare.repository.DoctorProfileRepository;
import com.healthcare.repository.MedicalRecordRepository;
import com.healthcare.repository.PatientProfileRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
public class MedicalRecordService {

    private final MedicalRecordRepository medicalRecordRepository;
    private final AppointmentRepository appointmentRepository;
    private final DoctorProfileRepository doctorProfileRepository;
    private final PatientProfileRepository patientProfileRepository;
    private final AuditLogService auditLogService;

    public MedicalRecordService(MedicalRecordRepository medicalRecordRepository,
                                AppointmentRepository appointmentRepository,
                                DoctorProfileRepository doctorProfileRepository,
                                PatientProfileRepository patientProfileRepository,
                                AuditLogService auditLogService) {
        this.medicalRecordRepository = medicalRecordRepository;
        this.appointmentRepository = appointmentRepository;
        this.doctorProfileRepository = doctorProfileRepository;
        this.patientProfileRepository = patientProfileRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public MedicalRecordResponse create(CreateMedicalRecordRequest request, Integer doctorUserId) {
        Appointment appointment = appointmentRepository.findById(request.getAppointmentId())
                .orElseThrow(() -> new AppointmentService.EntityNotFoundException(
                        "Appointment with ID " + request.getAppointmentId() + " not found."));

        if (appointment.getStatus() != AppointmentStatus.InProgress) {
            throw new IllegalStateException("Medical records can only be created when the appointment is InProgress.");
        }

        if (medicalRecordRepository.existsByAppointmentId(request.getAppointmentId())) {
            throw new IllegalStateException("A medical record already exists for this appointment.");
        }

        DoctorProfile doctorProfile = doctorProfileRepository.findByUserId(doctorUserId)
                .orElseThrow(() -> new IllegalStateException("Doctor profile not found."));

        if (!appointment.getDoctorId().equals(doctorProfile.getId())) {
            throw new SecurityException("You can only create medical records for your own appointments.");
        }

        MedicalRecord record = new MedicalRecord();
        record.setAppointmentId(request.getAppointmentId());
        record.setDiagnosis(request.getDiagnosis());
        record.setNotes(request.getNotes());
        record.setCreatedAt(LocalDateTime.now());
        medicalRecordRepository.save(record);

        auditLogService.log(
                "MedicalRecordCreated",
                doctorUserId,
                "MedicalRecord",
                record.getId(),
                "AppointmentId=" + request.getAppointmentId() + ", Diagnosis=" + request.getDiagnosis());

        return mapToResponse(record, appointment);
    }

    @Transactional(readOnly = true)
    public MedicalRecordResponse getByAppointmentId(Integer appointmentId, Integer requestingUserId, String requestingRole) {
        MedicalRecord record = medicalRecordRepository.findByAppointmentId(appointmentId)
                .orElseThrow(() -> new AppointmentService.EntityNotFoundException(
                        "Medical record for appointment ID " + appointmentId + " not found."));

        Appointment appointment = record.getAppointment();

        if ("Patient".equals(requestingRole)) {
            PatientProfile pp = patientProfileRepository.findByUserId(requestingUserId).orElse(null);
            if (pp == null || !appointment.getPatientId().equals(pp.getId())) {
                throw new SecurityException("Access denied to this medical record.");
            }
        } else if ("Doctor".equals(requestingRole)) {
            DoctorProfile dp = doctorProfileRepository.findByUserId(requestingUserId).orElse(null);
            if (dp == null || !appointment.getDoctorId().equals(dp.getId())) {
                throw new SecurityException("Access denied to this medical record.");
            }
        }

        return mapToResponse(record, appointment);
    }

    private MedicalRecordResponse mapToResponse(MedicalRecord record, Appointment appointment) {
        MedicalRecordResponse resp = new MedicalRecordResponse();
        resp.setId(record.getId());
        resp.setAppointmentId(record.getAppointmentId());

        PatientProfile pp = appointment.getPatient();
        DoctorProfile dp = appointment.getDoctor();

        resp.setPatientName(pp != null && pp.getUser() != null ? pp.getUser().getName() : "");
        resp.setDoctorName(dp != null && dp.getUser() != null ? dp.getUser().getName() : "");
        resp.setDiagnosis(record.getDiagnosis());
        resp.setNotes(record.getNotes());
        resp.setCreatedAt(record.getCreatedAt());
        return resp;
    }
}
