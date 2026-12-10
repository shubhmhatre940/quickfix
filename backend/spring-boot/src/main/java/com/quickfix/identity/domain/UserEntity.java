package com.quickfix.identity.domain;

import com.quickfix.shared.security.QuickFixRole;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "users")
public class UserEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "phone_e164", length = 20, unique = true)
    private String phoneE164;

    @Column(name = "email", length = 255, unique = true)
    private String email;

    @Column(name = "display_name", nullable = false, length = 120)
    private String displayName;

    @Enumerated(EnumType.STRING)
    @Column(name = "role_code", nullable = false, length = 40)
    private QuickFixRole role;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_status", nullable = false, length = 30)
    private AccountStatus accountStatus;

    @Column(name = "password_hash", length = 255)
    private String passwordHash;

    @Column(name = "totp_secret_encrypted")
    private String totpSecretEncrypted;

    @Column(name = "mfa_enabled", nullable = false)
    private boolean mfaEnabled;

    @Column(name = "failed_login_attempts", nullable = false)
    private int failedLoginAttempts;

    @Column(name = "locked_until")
    private Instant lockedUntil;

    @Column(name = "last_login_at")
    private Instant lastLoginAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected UserEntity() {}

    public UserEntity(
            UUID id,
            String phoneE164,
            String email,
            String displayName,
            QuickFixRole role,
            AccountStatus accountStatus,
            String passwordHash,
            String totpSecretEncrypted,
            boolean mfaEnabled,
            Instant createdAt) {
        this.id = id;
        this.phoneE164 = phoneE164;
        this.email = email;
        this.displayName = displayName;
        this.role = role;
        this.accountStatus = accountStatus;
        this.passwordHash = passwordHash;
        this.totpSecretEncrypted = totpSecretEncrypted;
        this.mfaEnabled = mfaEnabled;
        this.failedLoginAttempts = 0;
        this.createdAt = createdAt;
        this.updatedAt = createdAt;
    }

    public UUID getId() {
        return id;
    }

    public String getPhoneE164() {
        return phoneE164;
    }

    public String getEmail() {
        return email;
    }

    public String getDisplayName() {
        return displayName;
    }

    public QuickFixRole getRole() {
        return role;
    }

    public AccountStatus getAccountStatus() {
        return accountStatus;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getTotpSecretEncrypted() {
        return totpSecretEncrypted;
    }

    public boolean isMfaEnabled() {
        return mfaEnabled;
    }

    public int getFailedLoginAttempts() {
        return failedLoginAttempts;
    }

    public Instant getLockedUntil() {
        return lockedUntil;
    }

    public Instant getLastLoginAt() {
        return lastLoginAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public boolean isLockedAt(Instant now) {
        return lockedUntil != null && lockedUntil.isAfter(now);
    }

    public void recordFailedLogin(int maxAttempts, Instant lockUntil, Instant now) {
        this.failedLoginAttempts += 1;
        if (this.failedLoginAttempts >= maxAttempts) {
            this.lockedUntil = lockUntil;
        }
        this.updatedAt = now;
    }

    public void recordSuccessfulLogin(Instant now) {
        this.failedLoginAttempts = 0;
        this.lockedUntil = null;
        this.lastLoginAt = now;
        this.updatedAt = now;
    }

    public void setPendingTotpSecret(String encryptedSecret, Instant now) {
        this.totpSecretEncrypted = encryptedSecret;
        this.updatedAt = now;
    }

    public void enableMfa(Instant now) {
        this.mfaEnabled = true;
        this.updatedAt = now;
    }

    public void updateProfileDisplayName(String displayName, Instant now) {
        this.displayName = displayName;
        this.updatedAt = now;
    }

    public void updateAccountStatus(AccountStatus accountStatus, Instant now) {
        this.accountStatus = accountStatus;
        this.updatedAt = now;
    }
}
