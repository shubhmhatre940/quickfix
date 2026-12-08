package com.quickfix.shared.web;

import java.util.List;

public record RuntimeStatusDto(
        boolean testModeBannerEnabled, String platformTimezone, List<String> supportedLanguages, String notice) {}
