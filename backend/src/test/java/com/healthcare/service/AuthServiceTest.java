package com.healthcare.service;

import com.healthcare.dto.AuthResponse;
import com.healthcare.dto.LoginRequest;
import com.healthcare.dto.RegisterRequest;
import com.healthcare.model.User;
import com.healthcare.model.UserRole;
import com.healthcare.repository.DoctorProfileRepository;
import com.healthcare.repository.PatientProfileRepository;
import com.healthcare.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private DoctorProfileRepository doctorProfileRepository;
    @Mock private PatientProfileRepository patientProfileRepository;
    @Mock private TokenService tokenService;
    @Mock private PasswordEncoder passwordEncoder;

    @InjectMocks private AuthService authService;

    private RegisterRequest registerRequest;
    private LoginRequest loginRequest;

    @BeforeEach
    void setUp() {
        registerRequest = new RegisterRequest();
        registerRequest.setName("John Doe");
        registerRequest.setEmail("john@example.com");
        registerRequest.setPassword("password123");
        registerRequest.setRole(UserRole.Patient);

        loginRequest = new LoginRequest();
        loginRequest.setEmail("john@example.com");
        loginRequest.setPassword("password123");
    }

    @Test
    void register_success_patient() {
        when(userRepository.existsByEmail("john@example.com")).thenReturn(false);
        when(passwordEncoder.encode("password123")).thenReturn("hashed");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(1);
            return u;
        });
        when(tokenService.generateToken(any(User.class))).thenReturn("jwt-token");

        AuthResponse response = authService.register(registerRequest);

        assertEquals("jwt-token", response.getToken());
        assertEquals("John Doe", response.getName());
        assertEquals("Patient", response.getRole());
        verify(patientProfileRepository).save(any());
        verify(doctorProfileRepository, never()).save(any());
    }

    @Test
    void register_success_doctor() {
        registerRequest.setRole(UserRole.Doctor);
        when(userRepository.existsByEmail("john@example.com")).thenReturn(false);
        when(passwordEncoder.encode("password123")).thenReturn("hashed");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(1);
            return u;
        });
        when(tokenService.generateToken(any(User.class))).thenReturn("jwt-token");

        AuthResponse response = authService.register(registerRequest);

        assertEquals("Doctor", response.getRole());
        verify(doctorProfileRepository).save(any());
        verify(patientProfileRepository, never()).save(any());
    }

    @Test
    void register_duplicateEmail_throws() {
        when(userRepository.existsByEmail("john@example.com")).thenReturn(true);

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> authService.register(registerRequest));
        assertEquals("Email is already registered.", ex.getMessage());
        verify(userRepository, never()).save(any());
    }

    @Test
    void login_success() {
        User user = new User();
        user.setId(1);
        user.setName("John Doe");
        user.setEmail("john@example.com");
        user.setPasswordHash("hashed");
        user.setRole(UserRole.Patient);

        when(userRepository.findByEmail("john@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("password123", "hashed")).thenReturn(true);
        when(tokenService.generateToken(user)).thenReturn("jwt-token");

        AuthResponse response = authService.login(loginRequest);

        assertEquals("jwt-token", response.getToken());
        assertEquals("John Doe", response.getName());
    }

    @Test
    void login_wrongEmail_throws() {
        when(userRepository.findByEmail("john@example.com")).thenReturn(Optional.empty());

        SecurityException ex = assertThrows(SecurityException.class,
                () -> authService.login(loginRequest));
        assertEquals("Invalid email or password.", ex.getMessage());
    }

    @Test
    void login_wrongPassword_throws() {
        User user = new User();
        user.setPasswordHash("hashed");
        when(userRepository.findByEmail("john@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("password123", "hashed")).thenReturn(false);

        SecurityException ex = assertThrows(SecurityException.class,
                () -> authService.login(loginRequest));
        assertEquals("Invalid email or password.", ex.getMessage());
    }
}
