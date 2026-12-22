package com.quickfix.tracking.application;

import com.quickfix.booking.api.BookingDispatchPort;
import com.quickfix.shared.events.BookingDispatchStatusChangedEvent;
import com.quickfix.shared.events.TechnicianLocationUpdatedEvent;
import com.quickfix.tracking.api.CustomerTrackingViewDto;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

/**
 * Publishes real-time location and dispatch updates to authorized STOMP topics.
 * Never broadcasts stale coordinates as LIVE.
 */
@Component
public class LiveTrackingBroadcaster {

    private final SimpMessagingTemplate messagingTemplate;
    private final BookingDispatchPort bookingDispatchPort;
    private final CustomerTrackingTokenService trackingTokenService;
    private final Clock clock;

    public LiveTrackingBroadcaster(
            SimpMessagingTemplate messagingTemplate,
            BookingDispatchPort bookingDispatchPort,
            CustomerTrackingTokenService trackingTokenService,
            Clock clock) {
        this.messagingTemplate = messagingTemplate;
        this.bookingDispatchPort = bookingDispatchPort;
        this.trackingTokenService = trackingTokenService;
        this.clock = clock;
    }

    @EventListener
    public void onTechnicianLocationUpdated(TechnicianLocationUpdatedEvent event) {
        Map<String, Object> adminPayload = new LinkedHashMap<>();
        adminPayload.put("eventType", "TECHNICIAN_LOCATION");
        adminPayload.put("technicianId", event.technicianId());
        adminPayload.put("online", event.online());
        adminPayload.put("presenceStatus", event.presenceStatus());
        adminPayload.put("locationState", event.locationState());
        adminPayload.put("locationMode", event.locationMode());
        adminPayload.put("stale", "STALE".equals(event.locationState()) || !event.online());
        adminPayload.put("latitude", event.latitude());
        adminPayload.put("longitude", event.longitude());
        adminPayload.put("accuracyMeters", event.accuracyM());
        adminPayload.put("lastUpdatedAt", event.recordedAt());
        adminPayload.put("occurredAt", event.occurredAt());

        messagingTemplate.convertAndSend(
                StompAuthorizationChannelInterceptor.ADMIN_LIVE_OPERATIONS_TOPIC, adminPayload);

        bookingDispatchPort
                .findActiveAssignedJobForTechnician(event.technicianId())
                .ifPresent(booking -> {
                    CustomerTrackingViewDto customerPayload =
                            trackingTokenService.buildTrackingViewForBroadcast(booking, Instant.now(clock));
                    messagingTemplate.convertAndSend(customerPayload.websocketTopic(), customerPayload);
                });
    }

    @EventListener
    public void onBookingDispatchStatusChanged(BookingDispatchStatusChangedEvent event) {
        Map<String, Object> adminPayload = new LinkedHashMap<>();
        adminPayload.put("eventType", "BOOKING_STATUS");
        adminPayload.put("bookingId", event.serviceRequestId());
        adminPayload.put("bookingCode", event.bookingCode());
        adminPayload.put("status", event.status());
        adminPayload.put("assignedTechnicianId", event.assignedTechnicianId());
        adminPayload.put("currentWave", event.currentWave());
        adminPayload.put("occurredAt", event.occurredAt());

        messagingTemplate.convertAndSend(
                StompAuthorizationChannelInterceptor.ADMIN_LIVE_OPERATIONS_TOPIC, adminPayload);

        bookingDispatchPort.findRequestView(event.serviceRequestId()).ifPresent(booking -> {
            CustomerTrackingViewDto customerPayload =
                    trackingTokenService.buildTrackingViewForBroadcast(booking, Instant.now(clock));
            messagingTemplate.convertAndSend(customerPayload.websocketTopic(), customerPayload);
        });
    }
}
