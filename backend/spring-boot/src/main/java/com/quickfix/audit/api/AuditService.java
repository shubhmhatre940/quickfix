package com.quickfix.audit.api;

import java.util.List;

public interface AuditService {

    void record(AuditEventCommand command);

    List<AuditLogView> findRecent(int limit);
}
