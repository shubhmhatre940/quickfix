package com.quickfix.technician.web.dto;

public record DownloadedDocument(String filename, String contentType, byte[] bytes) {}
