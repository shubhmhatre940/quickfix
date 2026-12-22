package com.quickfix.identity.application;

import com.quickfix.identity.api.ResolvedWhatsAppSenderDto;
import com.quickfix.identity.api.WhatsAppSenderLookupService;
import com.quickfix.identity.api.WhatsAppSenderRole;
import com.quickfix.identity.domain.CustomerEntity;
import com.quickfix.identity.domain.UserEntity;
import com.quickfix.identity.repository.CustomerRepository;
import com.quickfix.identity.repository.UserRepository;
import com.quickfix.shared.security.QuickFixRole;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WhatsAppSenderLookupServiceImpl implements WhatsAppSenderLookupService {

    private final UserRepository userRepository;
    private final CustomerRepository customerRepository;

    public WhatsAppSenderLookupServiceImpl(UserRepository userRepository, CustomerRepository customerRepository) {
        this.userRepository = userRepository;
        this.customerRepository = customerRepository;
    }

    @Override
    @Transactional
    public ResolvedWhatsAppSenderDto resolveOrRegisterSender(String phoneE164, String profileName) {
        String normalized = normalizeE164(phoneE164);
        Optional<UserEntity> registeredUser = userRepository.findByPhoneE164(normalized);
        if (registeredUser.isPresent()) {
            UserEntity user = registeredUser.get();
            if (user.getRole() == QuickFixRole.TECHNICIAN) {
                return new ResolvedWhatsAppSenderDto(
                        WhatsAppSenderRole.TECHNICIAN, user.getId(), null, normalized, user.getDisplayName(), "en");
            }
            if (user.getRole().isAdminRole()) {
                return new ResolvedWhatsAppSenderDto(
                        WhatsAppSenderRole.ADMIN, user.getId(), null, normalized, user.getDisplayName(), "en");
            }
        }

        Instant now = Instant.now();
        CustomerEntity customer = customerRepository.findByPhoneE164(normalized).orElseGet(() -> {
            String safeName = sanitizeName(profileName);
            try {
                return customerRepository.saveAndFlush(
                        new CustomerEntity(UUID.randomUUID(), normalized, safeName, "en", true, now));
            } catch (DataIntegrityViolationException ex) {
                return customerRepository.findByPhoneE164(normalized).orElseThrow(() -> ex);
            }
        });
        customer.updateDisplayNameIfMissing(profileName, now);
        return new ResolvedWhatsAppSenderDto(
                WhatsAppSenderRole.CUSTOMER,
                null,
                customer.getId(),
                normalized,
                customer.getDisplayName(),
                customer.getPreferredLanguage());
    }

    @Override
    @Transactional
    public void updateCustomerPreferredLanguage(UUID customerId, String languageCode) {
        if (customerId == null || languageCode == null || languageCode.isBlank()) {
            return;
        }
        customerRepository.findById(customerId).ifPresent(c -> {
            c.updatePreferredLanguage(languageCode.trim().toLowerCase(), Instant.now());
            customerRepository.save(c);
        });
    }

    private String normalizeE164(String rawPhone) {
        if (rawPhone == null || rawPhone.isBlank()) {
            throw new IllegalArgumentException("Sender phone number must not be blank");
        }
        String digits = rawPhone.replaceAll("[^0-9]", "");
        if (digits.length() < 8 || digits.length() > 15) {
            throw new IllegalArgumentException("Invalid WhatsApp sender phone number format");
        }
        return "+" + digits;
    }

    private String sanitizeName(String profileName) {
        if (profileName == null || profileName.isBlank()) {
            return null;
        }
        String trimmed = profileName.trim();
        return trimmed.substring(0, Math.min(trimmed.length(), 150));
    }
}
