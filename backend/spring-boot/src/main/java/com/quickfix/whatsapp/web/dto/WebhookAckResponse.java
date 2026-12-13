package com.quickfix.whatsapp.web.dto;

public record WebhookAckResponse(String status, int acceptedEvents, int duplicateEvents) {}
