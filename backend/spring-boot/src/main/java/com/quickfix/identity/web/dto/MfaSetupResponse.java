package com.quickfix.identity.web.dto;

public record MfaSetupResponse(String manualSecret, String otpAuthUri) {}
