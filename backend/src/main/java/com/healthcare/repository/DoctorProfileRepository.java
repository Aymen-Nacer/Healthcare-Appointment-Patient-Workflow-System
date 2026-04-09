package com.healthcare.repository;

import com.healthcare.model.DoctorProfile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface DoctorProfileRepository extends JpaRepository<DoctorProfile, Integer> {
    Optional<DoctorProfile> findByUserId(Integer userId);
}
