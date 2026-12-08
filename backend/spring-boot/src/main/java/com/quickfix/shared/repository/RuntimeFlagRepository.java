package com.quickfix.shared.repository;

import java.util.HashMap;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class RuntimeFlagRepository {

    private final JdbcTemplate jdbcTemplate;

    public RuntimeFlagRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Map<String, String> findFlagsByKeys(String... keys) {
        Map<String, String> flags = new HashMap<>();
        jdbcTemplate.query(
                "SELECT flag_key, flag_value::text FROM platform_runtime_flags WHERE flag_key = ANY (?)",
                ps -> ps.setArray(1, ps.getConnection().createArrayOf("text", keys)),
                rs -> {
                    flags.put(rs.getString(1), rs.getString(2));
                });
        return flags;
    }
}
