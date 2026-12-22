package com.quickfix.whatsapp.web;

import com.quickfix.whatsapp.application.LocalDevOutboxService;
import com.quickfix.whatsapp.web.dto.MaskedOutboxMessageDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Local/test-only admin outbox viewer so operators and tests can inspect generated tracking links
 * and technician offer alerts without live Meta WhatsApp delivery (GB-05).
 * Phone numbers are always masked to the last two digits. Completely disabled in staging/production.
 */
@RestController
@Profile({"local", "test"})
@RequestMapping("/api/admin/dev")
@Tag(name = "Local Dev Tools", description = "Local/test-only diagnostic endpoints (disabled in staging/production)")
@SecurityRequirement(name = "adminCookieAuth")
public class LocalDevOutboxController {

    private final LocalDevOutboxService outboxService;

    public LocalDevOutboxController(LocalDevOutboxService outboxService) {
        this.outboxService = outboxService;
    }

    @GetMapping("/outbox")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','OPERATIONS_ADMIN')")
    @Operation(summary = "Inspect latest WhatsApp outbox messages with masked phone numbers (local/test only)")
    public List<MaskedOutboxMessageDto> listLatestOutbox(
            @RequestParam(required = false) String phoneLast2, @RequestParam(defaultValue = "25") int limit) {
        return outboxService.listLatestMaskedOutbox(phoneLast2, limit);
    }
}
