package com.quickfix.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.Container;
import org.testcontainers.utility.MountableFile;

class DatabaseRolesIT extends PostgresPostgisTestBase {

    @Test
    void provisionsLeastPrivilegeRolesAndEnforcesAppendOnlyAuditLogs() throws Exception {
        Path rolesScript = Path.of("../../database/roles.sql").toAbsolutePath().normalize();
        POSTGRES.copyFileToContainer(MountableFile.forHostPath(rolesScript), "/tmp/roles.sql");

        Container.ExecResult execResult = POSTGRES.execInContainer(
                "psql",
                "-v",
                "ON_ERROR_STOP=1",
                "-U",
                POSTGRES.getUsername(),
                "-d",
                POSTGRES.getDatabaseName(),
                "-v",
                "migrator_password=test_migrator_pw_01",
                "-v",
                "app_password=test_app_pw_02",
                "-v",
                "readonly_password=test_readonly_pw_03",
                "-v",
                "backup_password=test_backup_pw_04",
                "-f",
                "/tmp/roles.sql");

        assertThat(execResult.getExitCode())
                .withFailMessage(
                        "roles.sql failed: stdout=%s stderr=%s", execResult.getStdout(), execResult.getStderr())
                .isZero();

        // Verify quickfix_app can SELECT & INSERT audit_logs, but CANNOT DELETE or UPDATE audit_logs
        try (Connection appConn = DriverManager.getConnection(POSTGRES.getJdbcUrl(), "quickfix_app", "test_app_pw_02");
                Statement stmt = appConn.createStatement()) {
            stmt.executeUpdate("INSERT INTO audit_logs (actor_role, action, object_type, reason) "
                    + "VALUES ('SYSTEM', 'ROLE_TEST', 'AUDIT', 'Verify append-only')");
            assertThatThrownBy(() -> stmt.executeUpdate("DELETE FROM audit_logs"))
                    .isInstanceOf(SQLException.class)
                    .hasMessageContaining("permission denied");
            assertThatThrownBy(() -> stmt.executeUpdate("UPDATE audit_logs SET reason = 'tampered'"))
                    .isInstanceOf(SQLException.class)
                    .hasMessageContaining("permission denied");
        }

        // Verify quickfix_readonly CANNOT read technician_credentials or auth_sessions or users.password_hash
        try (Connection roConn =
                        DriverManager.getConnection(POSTGRES.getJdbcUrl(), "quickfix_readonly", "test_readonly_pw_03");
                Statement stmt = roConn.createStatement()) {
            assertThat(stmt.executeQuery("SELECT COUNT(*) FROM roles").next()).isTrue();
            assertThatThrownBy(() -> stmt.executeQuery("SELECT * FROM technician_credentials"))
                    .isInstanceOf(SQLException.class)
                    .hasMessageContaining("permission denied");
            assertThatThrownBy(() -> stmt.executeQuery("SELECT * FROM auth_sessions"))
                    .isInstanceOf(SQLException.class)
                    .hasMessageContaining("permission denied");
            assertThatThrownBy(() -> stmt.executeQuery("SELECT password_hash FROM users"))
                    .isInstanceOf(SQLException.class)
                    .hasMessageContaining("permission denied");
        }
    }
}
