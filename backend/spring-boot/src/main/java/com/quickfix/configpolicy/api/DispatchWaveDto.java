package com.quickfix.configpolicy.api;

import jakarta.validation.constraints.Min;

public record DispatchWaveDto(@Min(1) int wave, @Min(0) int minKm, @Min(1) int maxKm) {}
