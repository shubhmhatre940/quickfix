package com.quickfix.technician.api;

public record TechnicianCancellationResultDto(long cancellationsInLast7Days, boolean adminReviewOpened) {}
