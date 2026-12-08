package com.quickfix.shared.application;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.quickfix.shared.repository.RuntimeFlagRepository;
import com.quickfix.shared.web.RuntimeStatusDto;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RuntimeStatusService {

    private final RuntimeFlagRepository runtimeFlagRepository;
    private final ObjectMapper objectMapper;

    public RuntimeStatusService(RuntimeFlagRepository runtimeFlagRepository, ObjectMapper objectMapper) {
        this.runtimeFlagRepository = runtimeFlagRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public RuntimeStatusDto getRuntimeStatus() {
        Map<String, String> flags = runtimeFlagRepository.findFlagsByKeys(
                "test_mode_banner_enabled", "platform_timezone", "supported_languages");
        boolean testMode = parseJson(flags.get("test_mode_banner_enabled"), Boolean.class, true);
        String timezone = parseJson(flags.get("platform_timezone"), String.class, "Asia/Kolkata");
        List<String> languages = parseList(flags.get("supported_languages"));
        String notice = testMode
                ? "TEST MODE / PLACEHOLDER — Do not use real money, real customer data, or real KYC documents."
                : "OPERATIONAL";
        return new RuntimeStatusDto(testMode, timezone, languages, notice);
    }

    private <T> T parseJson(String raw, Class<T> type, T fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        try {
            return objectMapper.readValue(raw, type);
        } catch (Exception ex) {
            return fallback;
        }
    }

    private List<String> parseList(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of("en", "hi", "mr");
        }
        try {
            return objectMapper.readValue(raw, new TypeReference<>() {});
        } catch (Exception ex) {
            return List.of("en", "hi", "mr");
        }
    }
}
