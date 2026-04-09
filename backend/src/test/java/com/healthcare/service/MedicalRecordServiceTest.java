package com.healthcare.service;

import com.healthcare.dto.CreateMedicalRecordRequest;
import com.healthcare.dto.MedicalRecordResponse;
import com.healthcare.model.*;
import com.healthcare.repository.AppointmentRepository;
import com.healthcare.repository.DoctorProfileRepository;
import com.healthcare.repository.MedicalRecordRepository;
import com.healthcare.repository.PatientProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MedicalRecordServiceTest {

    @Mock private MedicalRecordRepository medicalRecordRepository;
    @Mock private AppointmentRepository appointmentRepository;
    @Mock private DoctorProfileRepository doctorProfileRepository;
    @Mock private PatientProfileRepository patientProfileRepository;
    @Mock private AuditLogService auditLogService;

    @InjectMocks private MedicalRecordService medicalRecordService;

    private DoctorProfile doctorProfile;
    private PatientProfile patientProfile;
    private Appointment appointment;
    private CreateMedicalRecordRequest request;

    @BeforeEach
    void setUp() {
        User doctorUser = new User();
        doctorUser.setId(20);
        doctorUser.setName("Dr. Smith");

        User patientUser = new User();
        patientUser.setId(10);
        patientUser.setName("Patient One");

        doctorProfile = new DoctorProfile();
        doctorProfile.setId(2);
        doctorProfile.setUserId(20);
        doctorProfile.setUser(doctorUser);

        patientProfile = new PatientProfile();
        patientProfile.setId(1);
        patientProfile.setUserId(10);
        patientProfile.setUser(patientUser);

        appointment = new Appointment();
        appointment.setId(100);
        appointment.setDoctorId(2);
        appointment.setPatientId(1);
        appointment.setStatus(AppointmentStatus.InProgress);
        appointment.setDoctor(doctorProfile);
        appointment.setPatient(patientProfile);

        request = new CreateMedicalRecordRequest();
        request.setAppointmentId(100);
        request.setDiagnosis("Flu");
        request.setNotes("Rest and hydrate");
    }

    // --- create ---

    @Test
    void create_success() {
        when(appointmentRepository.findById(100)).thenReturn(Optional.of(appointment));
        when(medicalRecordRepository.existsByAppointmentId(100)).thenReturn(false);
        when(doctorProfileRepository.findByUserId(20)).thenReturn(Optional.of(doctorProfile));
        when(medicalRecordRepository.save(any(MedicalRecord.class))).thenAnswer(inv -> {
            MedicalRecord r = inv.getArgument(0);
            r.setId(50);
            r.setAppointment(appointment);
            return r;
        });

        MedicalRecordResponse resp = medicalRecordService.create(request, 20);

        assertEquals(50, resp.getId());
        assertEquals("Flu", resp.getDiagnosis());
        assertEquals("Patient One", resp.getPatientName());
        verify(auditLogService).log(eq("MedicalRecordCreated"), eq(20), eq("MedicalRecord"), eq(50), any());
    }

    @Test
    void create_appointmentNotFound_throws() {
        when(appointmentRepository.findById(100)).thenReturn(Optional.empty());

        assertThrows(AppointmentService.EntityNotFoundException.class,
                () -> medicalRecordService.create(request, 20));
    }

    @Test
    void create_appointmentNotInProgress_throws() {
        appointment.setStatus(AppointmentStatus.Scheduled);
        when(appointmentRepository.findById(100)).thenReturn(Optional.of(appointment));

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> medicalRecordService.create(request, 20));
        assertTrue(ex.getMessage().contains("InProgress"));
    }

    @Test
    void create_duplicateRecord_throws() {
        when(appointmentRepository.findById(100)).thenReturn(Optional.of(appointment));
        when(medicalRecordRepository.existsByAppointmentId(100)).thenReturn(true);

        assertThrows(IllegalStateException.class,
                () -> medicalRecordService.create(request, 20));
    }

    @Test
    void create_doctorNotOwner_throws() {
        DoctorProfile otherDoctor = new DoctorProfile();
        otherDoctor.setId(999);
        otherDoctor.setUserId(30);

        when(appointmentRepository.findById(100)).thenReturn(Optional.of(appointment));
        when(medicalRecordRepository.existsByAppointmentId(100)).thenReturn(false);
        when(doctorProfileRepository.findByUserId(30)).thenReturn(Optional.of(otherDoctor));

        assertThrows(SecurityException.class,
                () -> medicalRecordService.create(request, 30));
    }

    // --- getByAppointmentId ---

    @Test
    void getByAppointmentId_asDoctor_success() {
        MedicalRecord record = new MedicalRecord();
        record.setId(50);
        record.setAppointmentId(100);
        record.setDiagnosis("Flu");
        record.setNotes("Rest");
        record.setAppointment(appointment);

        when(medicalRecordRepository.findByAppointmentId(100)).thenReturn(Optional.of(record));
        when(doctorProfileRepository.findByUserId(20)).thenReturn(Optional.of(doctorProfile));

        MedicalRecordResponse resp = medicalRecordService.getByAppointmentId(100, 20, "Doctor");

        assertEquals(50, resp.getId());
        assertEquals("Flu", resp.getDiagnosis());
    }

    @Test
    void getByAppointmentId_asPatient_success() {
        MedicalRecord record = new MedicalRecord();
        record.setId(50);
        record.setAppointmentId(100);
        record.setDiagnosis("Flu");
        record.setAppointment(appointment);

        when(medicalRecordRepository.findByAppointmentId(100)).thenReturn(Optional.of(record));
        when(patientProfileRepository.findByUserId(10)).thenReturn(Optional.of(patientProfile));

        MedicalRecordResponse resp = medicalRecordService.getByAppointmentId(100, 10, "Patient");

        assertEquals(50, resp.getId());
    }

    @Test
    void getByAppointmentId_wrongPatient_throws() {
        MedicalRecord record = new MedicalRecord();
        record.setAppointment(appointment);

        PatientProfile otherPatient = new PatientProfile();
        otherPatient.setId(999);
        otherPatient.setUserId(99);

        when(medicalRecordRepository.findByAppointmentId(100)).thenReturn(Optional.of(record));
        when(patientProfileRepository.findByUserId(99)).thenReturn(Optional.of(otherPatient));

        assertThrows(SecurityException.class,
                () -> medicalRecordService.getByAppointmentId(100, 99, "Patient"));
    }

    @Test
    void getByAppointmentId_notFound_throws() {
        when(medicalRecordRepository.findByAppointmentId(100)).thenReturn(Optional.empty());

        assertThrows(AppointmentService.EntityNotFoundException.class,
                () -> medicalRecordService.getByAppointmentId(100, 20, "Doctor"));
    }
}
