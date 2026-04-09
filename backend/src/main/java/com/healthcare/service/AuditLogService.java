package com.healthcare.service;

import com.healthcare.model.AuditLog;
import com.healthcare.repository.AuditLogRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;

    public AuditLogService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    public void log(String action, Integer performedByUserId, String entityName, Integer entityId, String metadata) {
        AuditLog log = new AuditLog();
        log.setAction(action);
        log.setPerformedByUserId(performedByUserId);
        log.setEntityName(entityName);
        log.setEntityId(entityId);
        log.setMetadata(metadata);
        log.setTimestamp(LocalDateTime.now());
        auditLogRepository.save(log);
    }
}
