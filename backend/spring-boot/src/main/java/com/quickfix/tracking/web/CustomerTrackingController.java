package com.quickfix.tracking.web;

import com.quickfix.tracking.api.CustomerTrackingService;
import com.quickfix.tracking.api.CustomerTrackingViewDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Single-booking signed-token customer live tracking endpoints (Plan V2.0 Section 12.3).
 * Protected strictly by HMAC-SHA256 signed, expiring, revocable single-booking tokens.
 */
@RestController
@Tag(name = "Customer Live Tracking", description = "Token-protected single-booking live tracking")
public class CustomerTrackingController {

    private final CustomerTrackingService customerTrackingService;

    public CustomerTrackingController(CustomerTrackingService customerTrackingService) {
        this.customerTrackingService = customerTrackingService;
    }

    @GetMapping({"/api/public/track/{signedToken}", "/track/{signedToken}"})
    @Operation(summary = "Fetch live/last-known status of the assigned technician for a single booking token")
    public CustomerTrackingViewDto getTrackingByToken(
            @PathVariable String signedToken, @RequestParam(required = false) String lang) {
        return customerTrackingService.getCustomerTrackingView(signedToken, lang);
    }
}
