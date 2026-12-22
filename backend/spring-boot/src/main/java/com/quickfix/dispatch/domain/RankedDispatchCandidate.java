package com.quickfix.dispatch.domain;

public record RankedDispatchCandidate(
        DispatchCandidateContext candidate, Integer distanceMeters, boolean usedLiveGps, boolean usedBaseFallback) {}
