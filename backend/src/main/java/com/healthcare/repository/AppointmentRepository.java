package com.healthcare.repository;

import com.healthcare.model.Appointment;
import com.healthcare.model.AppointmentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface AppointmentRepository extends JpaRepository<Appointment, Integer> {

    List<Appointment> findAllByOrderByStartTimeDesc();

    List<Appointment> findByPatientIdOrderByStartTimeDesc(Integer patientId);

    List<Appointment> findByDoctorIdOrderByStartTimeDesc(Integer doctorId);

    List<Appointment> findByDoctorIdAndPatientIdOrderByStartTimeDesc(Integer doctorId, Integer patientId);

    @Query("SELECT CASE WHEN COUNT(a) > 0 THEN true ELSE false END FROM Appointment a " +
           "WHERE a.doctorId = :doctorId AND a.status <> :cancelledStatus " +
           "AND a.startTime < :endTime AND a.endTime > :startTime")
    boolean hasOverlap(@Param("doctorId") Integer doctorId,
                       @Param("cancelledStatus") AppointmentStatus cancelledStatus,
                       @Param("startTime") LocalDateTime startTime,
                       @Param("endTime") LocalDateTime endTime);
}
