package com.quickfix.shared.security;

public enum QuickFixRole {
    SUPER_ADMIN,
    OPERATIONS_ADMIN,
    FINANCE_ADMIN,
    SUPPORT_AGENT,
    READ_ONLY_ANALYST,
    TECHNICIAN,
    CUSTOMER;

    public boolean isAdminRole() {
        return this == SUPER_ADMIN
                || this == OPERATIONS_ADMIN
                || this == FINANCE_ADMIN
                || this == SUPPORT_AGENT
                || this == READ_ONLY_ANALYST;
    }

    public String asAuthority() {
        return "ROLE_" + name();
    }
}
