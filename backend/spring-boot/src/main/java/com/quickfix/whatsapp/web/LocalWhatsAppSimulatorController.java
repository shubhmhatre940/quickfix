package com.quickfix.whatsapp.web;

import com.quickfix.whatsapp.application.FakeWhatsAppProvider;
import com.quickfix.whatsapp.application.WhatsAppWebhookService;
import com.quickfix.whatsapp.web.dto.SimulatorInboundRequest;
import com.quickfix.whatsapp.web.dto.SimulatorOutboundMessageDto;
import com.quickfix.whatsapp.web.dto.WebhookAckResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Local-development-only WhatsApp simulator controller so the full booking capture flow can be
 * exercised without live Meta Cloud API credentials. Never active in staging or production.
 */
@RestController
@Profile("local")
@ConditionalOnBean(FakeWhatsAppProvider.class)
@RequestMapping("/api/admin/whatsapp/simulator")
@Tag(name = "Local WhatsApp Simulator", description = "Local-only simulator backed by FakeWhatsAppProvider")
@SecurityRequirement(name = "adminCookieAuth")
public class LocalWhatsAppSimulatorController {

    private final WhatsAppWebhookService webhookService;
    private final FakeWhatsAppProvider fakeProvider;

    public LocalWhatsAppSimulatorController(WhatsAppWebhookService webhookService, FakeWhatsAppProvider fakeProvider) {
        this.webhookService = webhookService;
        this.fakeProvider = fakeProvider;
    }

    @PostMapping("/inbound")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','OPERATIONS_ADMIN')")
    @Operation(summary = "Simulate an inbound customer WhatsApp message locally")
    public WebhookAckResponse simulateInbound(@Valid @RequestBody SimulatorInboundRequest request) {
        return webhookService.simulateLocalInbound(request);
    }

    @GetMapping("/outbound")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','OPERATIONS_ADMIN')")
    @Operation(summary = "Inspect outbound messages captured by the local FakeWhatsAppProvider")
    public List<SimulatorOutboundMessageDto> listOutbound(@RequestParam(required = false) String phoneE164) {
        List<FakeWhatsAppProvider.CapturedOutboundMessage> source = phoneE164 != null && !phoneE164.isBlank()
                ? fakeProvider.getSentMessagesFor(phoneE164.trim())
                : fakeProvider.getSentMessages();
        return source.stream()
                .map(m -> new SimulatorOutboundMessageDto(
                        m.providerMessageId(),
                        m.recipientPhoneE164(),
                        m.payload().kindName(),
                        m.payload().bodyText(),
                        m.payload().templateName(),
                        m.payload().languageCode(),
                        m.payload().options().stream()
                                .map(o -> new SimulatorOutboundMessageDto.OptionDto(o.id(), o.title(), o.description()))
                                .toList(),
                        m.sentAt()))
                .toList();
    }

    @DeleteMapping("/outbound")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','OPERATIONS_ADMIN')")
    @Operation(summary = "Clear captured fake outbound WhatsApp messages")
    public void clearOutbound() {
        fakeProvider.clear();
    }
}
