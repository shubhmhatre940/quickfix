package com.quickfix.technician.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AcceptTermsRequest(@NotBlank @Size(max = 60) String agreementVersion) {}
