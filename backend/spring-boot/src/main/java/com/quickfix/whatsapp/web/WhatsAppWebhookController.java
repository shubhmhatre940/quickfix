package com.quickfix.whatsapp.web;

import com.quickfix.whatsapp.application.WhatsAppWebhookService;
import com.quickfix.whatsapp.web.dto.WebhookAckResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/webhooks/whatsapp")
@Tag(
        name = "WhatsApp Webhook",
        description = "Meta Cloud API GET subscription verification and HMAC-SHA256 signed POST webhook ingestion")
public class WhatsAppWebhookController {

    private final WhatsAppWebhookService webhookService;

    public WhatsAppWebhookController(WhatsAppWebhookService webhookService) {
        this.webhookService = webhookService;
    }

    @GetMapping(produces = MediaType.TEXT_PLAIN_VALUE)
    @Operation(summary = "Verify Meta WhatsApp webhook subscription using WHATSAPP_WEBHOOK_VERIFY_TOKEN")
    public ResponseEntity<String> verifyWebhook(
            @RequestParam(name = "hub.mode", required = false) String mode,
            @RequestParam(name = "hub.verify_token", required = false) String verifyToken,
            @RequestParam(name = "hub.challenge", required = false) String challenge,
            HttpServletRequest httpRequest) {
        String acceptedChallenge =
                webhookService.verifySubscription(mode, verifyToken, challenge, resolveIp(httpRequest));
        return ResponseEntity.ok().contentType(MediaType.TEXT_PLAIN).body(acceptedChallenge);
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Receive signed Meta WhatsApp webhook events (verifies X-Hub-Signature-256)")
    public ResponseEntity<WebhookAckResponse> receiveWebhook(
            @RequestBody byte[] rawBody,
            @RequestHeader(name = "X-Hub-Signature-256", required = false) String signatureHeader,
            HttpServletRequest httpRequest) {
        WebhookAckResponse ack = webhookService.ingestWebhook(rawBody, signatureHeader, resolveIp(httpRequest));
        return ResponseEntity.ok(ack);
    }

    private String resolveIp(HttpServletRequest request) {
        return request.getRemoteAddr() != null ? request.getRemoteAddr() : "unknown";
    }
}
