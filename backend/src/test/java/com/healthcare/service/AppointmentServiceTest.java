package com.healthcare.service;

import com.healthcare.dto.AppointmentResponse;
import com.healthcare.dto.CreateAppointmentRequest;
import com.healthcare.dto.UpdateAppointmentStatusRequest;
import com.healthcare.model.*;
import com.healthcare.repository.AppointmentRepository;
import com.healthcare.repository.DoctorProfileRepository;
import com.healthcare.repository.MedicalRecordRepository;
import com.healthcare.repository.PatientProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AppointmentServiceTest {

    @Mock private AppointmentRepository appointmentRepository;
    @Mock private PatientProfileRepository patientProfileRepository;
    @Mock private DoctorProfileRepository doctorProfileRepository;
    @Mock private MedicalRecordRepository medicalRecordRepository;
    @Mock private AuditLogService auditLogService;

    @InjectMocks private AppointmentService appointmentService;

    private PatientProfile patientProfile;
    private DoctorProfile doctorProfile;
    private User patientUser;
    private User doctorUser;

    @BeforeEach
    void setUp() {
        patientUser = new User();
        patientUser.setId(10);
        patientUser.setName("Patient One");

        doctorUser = new User();
        doctorUser.setId(20);
        doctorUser.setName("Dr. Smith");

        patientProfile = new PatientProfile();
        patientProfile.setId(1);
        patientProfile.setUserId(10);
        patientProfile.setUser(patientUser);

        doctorProfile = new DoctorProfile();
        doctorProfile.setId(2);
        doctorProfile.setUserId(20);
        doctorProfile.setSpecialty("Cardiology");
        doctorProfile.setUser(doctorUser);
    }

    // --- createAppointment ---

    @Test
    void createAppointment_success() {
        CreateAppointmentRequest req = new CreateAppointmentRequest();
        req.setDoctorId(2);
        req.setStartTime(LocalDateTime.now().plusDays(1));
        req.setEndTime(LocalDateTime.now().plusDays(1).plusHours(1));

        when(patientProfileRepository.findByUserId(10)).thenReturn(Optional.of(patientProfile));
        when(doctorProfileRepository.findById(2)).thenReturn(Optional.of(doctorProfile));
        when(appointmentRepository.hasOverlap(eq(2), eq(AppointmentStatus.Cancelled), any(), any())).thenReturn(false);
        when(appointmentRepository.save(any(Appointment.class))).thenAnswer(inv -> {
            Appointment a = inv.getArgument(0);
            a.setId(100);
            a.setPatient(patientProfile);
            a.setDoctor(doctorProfile);
            return a;
        });

        AppointmentResponse response = appointmentService.createAppointment(req, 10);

        assertEquals(100, response.getId());
        assertEquals(AppointmentStatus.Scheduled.name(), response.getStatus());
        verify(auditLogService).log(eq("AppointmentCreated"), eq(10), eq("Appointment"), eq(100), any());
    }

    @Test
    void createAppointment_pastTime_throws() {
        CreateAppointmentRequest req = new CreateAppointmentRequest();
        req.setDoctorId(2);
        req.setStartTime(LocalDateTime.now().minusDays(1));
        req.setEndTime(LocalDateTime.now().minusDays(1).plusHours(1));

        assertThrows(IllegalArgumentException.class,
                () -> appointmentService.createAppointment(req, 10));
    }

    @Test
    void createAppointment_endBeforeStart_throws() {
        CreateAppointmentRequest req = new CreateAppointmentRequest();
        req.setDoctorId(2);
        req.setStartTime(LocalDateTime.now().plusDays(1).plusHours(1));
        req.setEndTime(LocalDateTime.now().plusDays(1));

        assertThrows(IllegalArgumentException.class,
                () -> appointmentService.createAppointment(req, 10));
    }

    @Test
    void createAppointment_overlap_throws() {
        CreateAppointmentRequest req = new CreateAppointmentRequest();
        req.setDoctorId(2);
        req.setStartTime(LocalDateTime.now().plusDays(1));
        req.setEndTime(LocalDateTime.now().plusDays(1).plusHours(1));

        when(patientProfileRepository.findByUserId(10)).thenReturn(Optional.of(patientProfile));
        when(doctorProfileRepository.findById(2)).thenReturn(Optional.of(doctorProfile));
        when(appointmentRepository.hasOverlap(eq(2), eq(AppointmentStatus.Cancelled), any(), any())).thenReturn(true);

        assertThrows(IllegalStateException.class,
                () -> appointmentService.createAppointment(req, 10));
    }

    @Test
    void createAppointment_doctorNotFound_throws() {
        CreateAppointmentRequest req = new CreateAppointmentRequest();
        req.setDoctorId(999);
        req.setStartTime(LocalDateTime.now().plusDays(1));
        req.setEndTime(LocalDateTime.now().plusDays(1).plusHours(1));

        when(patientProfileRepository.findByUserId(10)).thenReturn(Optional.of(patientProfile));
        when(doctorProfileRepository.findById(999)).thenReturn(Optional.empty());

        assertThrows(AppointmentService.EntityNotFoundException.class,
                () -> appointmentService.createAppointment(req, 10));
    }

    // --- updateStatus ---

    @Test
    void updateStatus_adminConfirms_success() {
        Appointment appointment = buildAppointment(AppointmentStatus.Scheduled);
        UpdateAppointmentStatusRequest req = new UpdateAppointmentStatusRequest();
        req.setNewStatus(AppointmentStatus.Confirmed);

        when(appointmentRepository.findById(100)).thenReturn(Optional.of(appointment));
        when(appointmentRepository.save(any())).thenReturn(appointment);

        AppointmentResponse resp = appointmentService.updateStatus(100, req, 1, "Admin");

        assertEquals("Confirmed", resp.getStatus());
    }

    @Test
    void updateStatus_doctorStartsAppointment_success() {
        Appointment appointment = buildAppointment(AppointmentStatus.Confirmed);
        UpdateAppointmentStatusRequest req = new UpdateAppointmentStatusRequest();
        req.setNewStatus(AppointmentStatus.InProgress);

        when(appointmentRepository.findById(100)).thenReturn(Optional.of(appointment));
        when(doctorProfileRepository.findByUserId(20)).thenReturn(Optional.of(doctorProfile));
        when(appointmentRepository.save(any())).thenReturn(appointment);

        AppointmentResponse resp = appointmentService.updateStatus(100, req, 20, "Doctor");

        assertEquals("InProgress", resp.getStatus());
    }

    @Test
    void updateStatus_completedAppointment_throws() {
        Appointment appointment = buildAppointment(AppointmentStatus.Completed);
        UpdateAppointmentStatusRequest req = new UpdateAppointmentStatusRequest();
        req.setNewStatus(AppointmentStatus.Cancelled);

        when(appointmentRepository.findById(100)).thenReturn(Optional.of(appointment));

        assertThrows(IllegalStateException.class,
                () -> appointmentService.updateStatus(100, req, 1, "Admin"));
    }

    @Test
    void updateStatus_completeWithoutMedicalRecord_throws() {
        Appointment appointment = buildAppointment(AppointmentStatus.InProgress);
        UpdateAppointmentStatusRequest req = new UpdateAppointmentStatusRequest();
        req.setNewStatus(AppointmentStatus.Completed);

        when(appointmentRepository.findById(100)).thenReturn(Optional.of(appointment));
        when(medicalRecordRepository.existsByAppointmentId(100)).thenReturn(false);

        assertThrows(IllegalStateException.class,
                () -> appointmentService.updateStatus(100, req, 20, "Doctor"));
    }

    @Test
    void updateStatus_doctorNotOwner_throws() {
        Appointment appointment = buildAppointment(AppointmentStatus.Confirmed);
        UpdateAppointmentStatusRequest req = new UpdateAppointmentStatusRequest();
        req.setNewStatus(AppointmentStatus.InProgress);

        DoctorProfile otherDoctor = new DoctorProfile();
        otherDoctor.setId(999);
        otherDoctor.setUserId(30);

        when(appointmentRepository.findById(100)).thenReturn(Optional.of(appointment));
        when(doctorProfileRepository.findByUserId(30)).thenReturn(Optional.of(otherDoctor));

        assertThrows(SecurityException.class,
                () -> appointmentService.updateStatus(100, req, 30, "Doctor"));
    }

    // --- validateStatusTransition ---

    @ParameterizedTest
    @CsvSource({
            "Scheduled, InProgress, Doctor",
            "Scheduled, Completed, Admin",
            "Confirmed, Confirmed, Admin",
            "InProgress, Scheduled, Doctor",
            "Cancelled, Confirmed, Admin"
    })
    void updateStatus_invalidTransition_throws(String from, String to, String role) {
        Appointment appointment = buildAppointment(AppointmentStatus.valueOf(from));
        UpdateAppointmentStatusRequest req = new UpdateAppointmentStatusRequest();
        req.setNewStatus(AppointmentStatus.valueOf(to));

        when(appointmentRepository.findById(100)).thenReturn(Optional.of(appointment));

        assertThrows(IllegalStateException.class,
                () -> appointmentService.updateStatus(100, req, 1, role));
    }

    @Test
    void updateStatus_notFound_throws() {
        UpdateAppointmentStatusRequest req = new UpdateAppointmentStatusRequest();
        req.setNewStatus(AppointmentStatus.Confirmed);

        when(appointmentRepository.findById(100)).thenReturn(Optional.empty());

        assertThrows(AppointmentService.EntityNotFoundException.class,
                () -> appointmentService.updateStatus(100, req, 1, "Admin"));
    }

    private Appointment buildAppointment(AppointmentStatus status) {
        Appointment a = new Appointment();
        a.setId(100);
        a.setPatientId(1);
        a.setDoctorId(2);
        a.setStartTime(LocalDateTime.now().plusDays(1));
        a.setEndTime(LocalDateTime.now().plusDays(1).plusHours(1));
        a.setStatus(status);
        a.setPatient(patientProfile);
        a.setDoctor(doctorProfile);
        return a;
    }
}
