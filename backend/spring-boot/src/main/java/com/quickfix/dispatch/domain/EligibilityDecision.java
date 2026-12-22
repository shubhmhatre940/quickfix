package com.quickfix.dispatch.domain;

import java.util.List;

public record EligibilityDecision(boolean eligible, List<EligibilityFailureReason> failedRules) {}
