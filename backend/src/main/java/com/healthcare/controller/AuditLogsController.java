package com.healthcare.controller;

import com.healthcare.model.AuditLog;
import com.healthcare.repository.AuditLogRepository;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@RestController
@RequestMapping("/api/audit-logs")
@PreAuthorize("hasRole('Admin')")
public class AuditLogsController {

    private final AuditLogRepository auditLogRepository;

    public AuditLogsController(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @GetMapping
    public ResponseEntity<List<AuditLog>> getAuditLogs(
            @RequestParam(required = false) Integer entityId,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) LocalDate date) {

        Specification<AuditLog> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (entityId != null) {
                predicates.add(cb.equal(root.get("entityId"), entityId));
            }
            if (action != null && !action.isBlank()) {
                predicates.add(cb.like(root.get("action"), "%" + action + "%"));
            }
            if (date != null) {
                LocalDateTime startOfDay = date.atStartOfDay();
                LocalDateTime endOfDay = date.plusDays(1).atStartOfDay();
                predicates.add(cb.greaterThanOrEqualTo(root.get("timestamp"), startOfDay));
                predicates.add(cb.lessThan(root.get("timestamp"), endOfDay));
            }

            query.orderBy(cb.desc(root.get("timestamp")));
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        List<AuditLog> logs = auditLogRepository.findAll(spec);
        return ResponseEntity.ok(logs);
    }
}
