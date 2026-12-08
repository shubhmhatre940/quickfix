package com.quickfix.audit.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.quickfix.audit.api.AuditEventCommand;
import com.quickfix.audit.api.AuditLogView;
import com.quickfix.audit.api.AuditService;
import com.quickfix.audit.domain.AuditLogEntity;
import com.quickfix.audit.repository.AuditLogRepository;
import com.quickfix.shared.logging.CorrelationIdFilter;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditServiceImpl implements AuditService {

    private static final int MAX_PAGE_SIZE = 200;

    private final AuditLogRepository auditLogRepository;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public AuditServiceImpl(AuditLogRepository auditLogRepository, ObjectMapper objectMapper, Clock clock) {
        this.auditLogRepository = auditLogRepository;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(AuditEventCommand command) {
        AuditLogEntity entity = new AuditLogEntity(
                UUID.randomUUID(),
                command.actorUserId(),
                command.actorRole(),
                command.action(),
                command.objectType(),
                command.objectId(),
                toJson(command.beforeState()),
                toJson(command.afterState()),
                command.reason(),
                MDC.get(CorrelationIdFilter.MDC_KEY),
                command.sourceIp(),
                command.sessionId(),
                Instant.now(clock));
        auditLogRepository.save(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AuditLogView> findRecent(int limit) {
        int safeLimit = Math.min(Math.max(limit, 1), MAX_PAGE_SIZE);
        return auditLogRepository.findAllByOrderByCreatedAtDesc(PageRequest.of(0, safeLimit)).stream()
                .map(this::toView)
                .toList();
    }

    private String toJson(Map<String, Object> state) {
        if (state == null || state.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(state);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize audit state payload", ex);
        }
    }

    private AuditLogView toView(AuditLogEntity entity) {
        return new AuditLogView(
                entity.getId(),
                entity.getActorUserId(),
                entity.getActorRole(),
                entity.getAction(),
                entity.getObjectType(),
                entity.getObjectId(),
                entity.getBeforeState(),
                entity.getAfterState(),
                entity.getReason(),
                entity.getCorrelationId(),
                entity.getSourceIp(),
                entity.getSessionId(),
                entity.getCreatedAt());
    }
}
