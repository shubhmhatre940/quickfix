package com.quickfix.whatsapp.application;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.quickfix.whatsapp.domain.WhatsAppLogMasker;
import com.quickfix.whatsapp.domain.WhatsAppOutboxMessageEntity;
import com.quickfix.whatsapp.repository.WhatsAppOutboxRepository;
import com.quickfix.whatsapp.web.dto.MaskedOutboxMessageDto;
import java.util.Comparator;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile({"local", "test"})
public class LocalDevOutboxService {

    private final WhatsAppOutboxRepository outboxRepository;
    private final ObjectMapper objectMapper;

    public LocalDevOutboxService(WhatsAppOutboxRepository outboxRepository, ObjectMapper objectMapper) {
        this.outboxRepository = outboxRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public List<MaskedOutboxMessageDto> listLatestMaskedOutbox(String phoneLast2, int limit) {
        int capped = Math.max(1, Math.min(limit, 100));
        return outboxRepository.findAll().stream()
                .sorted(Comparator.comparing(WhatsAppOutboxMessageEntity::getCreatedAt)
                        .reversed())
                .filter(m -> phoneLast2 == null
                        || phoneLast2.isBlank()
                        || (m.getRecipientPhoneE164() != null
                                && m.getRecipientPhoneE164().endsWith(phoneLast2.trim())))
                .limit(capped)
                .map(m -> new MaskedOutboxMessageDto(
                        m.getId(),
                        WhatsAppLogMasker.maskPhone(m.getRecipientPhoneE164()),
                        m.getMessageKind().name(),
                        m.getTemplateKey(),
                        m.getLanguageCode(),
                        m.getStatus().name(),
                        extractBodyText(m.getPayloadJson()),
                        m.getCreatedAt(),
                        m.getSentAt()))
                .toList();
    }

    private String extractBodyText(String payloadJson) {
        if (payloadJson == null || payloadJson.isBlank()) {
            return "";
        }
        try {
            JsonNode root = objectMapper.readTree(payloadJson);
            String body = root.path("bodyText").asText("");
            if (!body.isBlank()) {
                return body;
            }
            return root.path("templateName").asText("");
        } catch (Exception ex) {
            return "";
        }
    }
}
