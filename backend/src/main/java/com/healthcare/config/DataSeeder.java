package com.healthcare.config;

import com.healthcare.model.*;
import com.healthcare.repository.*;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class DataSeeder implements CommandLineRunner {

    private final UserRepository userRepository;
    private final DoctorProfileRepository doctorProfileRepository;
    private final PatientProfileRepository patientProfileRepository;
    private final PasswordEncoder passwordEncoder;

    public DataSeeder(UserRepository userRepository,
                      DoctorProfileRepository doctorProfileRepository,
                      PatientProfileRepository patientProfileRepository,
                      PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.doctorProfileRepository = doctorProfileRepository;
        this.patientProfileRepository = patientProfileRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        if (userRepository.count() > 0) {
            return;
        }

        // Admin
        User admin = new User();
        admin.setName("Admin User");
        admin.setEmail("admin@healthcare.com");
        admin.setPasswordHash(passwordEncoder.encode("Admin@123"));
        admin.setRole(UserRole.Admin);
        userRepository.save(admin);

        // Doctor 1
        User doctor1 = new User();
        doctor1.setName("Dr. Alice Smith");
        doctor1.setEmail("alice.smith@healthcare.com");
        doctor1.setPasswordHash(passwordEncoder.encode("Doctor@123"));
        doctor1.setRole(UserRole.Doctor);
        userRepository.save(doctor1);

        DoctorProfile dp1 = new DoctorProfile();
        dp1.setUserId(doctor1.getId());
        dp1.setSpecialty("Cardiology");
        doctorProfileRepository.save(dp1);

        // Doctor 2
        User doctor2 = new User();
        doctor2.setName("Dr. Bob Johnson");
        doctor2.setEmail("bob.johnson@healthcare.com");
        doctor2.setPasswordHash(passwordEncoder.encode("Doctor@123"));
        doctor2.setRole(UserRole.Doctor);
        userRepository.save(doctor2);

        DoctorProfile dp2 = new DoctorProfile();
        dp2.setUserId(doctor2.getId());
        dp2.setSpecialty("General Practice");
        doctorProfileRepository.save(dp2);

        // Patient 1
        User patient1 = new User();
        patient1.setName("Carol White");
        patient1.setEmail("carol.white@email.com");
        patient1.setPasswordHash(passwordEncoder.encode("Patient@123"));
        patient1.setRole(UserRole.Patient);
        userRepository.save(patient1);

        PatientProfile pp1 = new PatientProfile();
        pp1.setUserId(patient1.getId());
        patientProfileRepository.save(pp1);

        // Patient 2
        User patient2 = new User();
        patient2.setName("David Brown");
        patient2.setEmail("david.brown@email.com");
        patient2.setPasswordHash(passwordEncoder.encode("Patient@123"));
        patient2.setRole(UserRole.Patient);
        userRepository.save(patient2);

        PatientProfile pp2 = new PatientProfile();
        pp2.setUserId(patient2.getId());
        patientProfileRepository.save(pp2);

        System.out.println("Database seeded with demo users.");
    }
}
