package com.quickfix.identity.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.quickfix.identity.api.ResolvedWhatsAppSenderDto;
import com.quickfix.identity.api.WhatsAppSenderRole;
import com.quickfix.identity.domain.AccountStatus;
import com.quickfix.identity.domain.CustomerEntity;
import com.quickfix.identity.domain.UserEntity;
import com.quickfix.identity.repository.CustomerRepository;
import com.quickfix.identity.repository.UserRepository;
import com.quickfix.shared.security.QuickFixRole;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class WhatsAppSenderLookupServiceTest {

    private UserRepository userRepository;
    private CustomerRepository customerRepository;
    private WhatsAppSenderLookupServiceImpl service;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        customerRepository = mock(CustomerRepository.class);
        service = new WhatsAppSenderLookupServiceImpl(userRepository, customerRepository);
    }

    @Test
    void registersUnknownFirstTimeSenderAsOptedInCustomer() {
        when(userRepository.findByPhoneE164("+919800009999")).thenReturn(Optional.empty());
        when(customerRepository.findByPhoneE164("+919800009999")).thenReturn(Optional.empty());
        when(customerRepository.saveAndFlush(any(CustomerEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        ResolvedWhatsAppSenderDto resolved = service.resolveOrRegisterSender("919800009999", "New Pilot Customer");

        assertThat(resolved.role()).isEqualTo(WhatsAppSenderRole.CUSTOMER);
        assertThat(resolved.customerId()).isNotNull();
        assertThat(resolved.phoneE164()).isEqualTo("+919800009999");
        assertThat(resolved.preferredLanguage()).isEqualTo("en");
        verify(customerRepository).saveAndFlush(any(CustomerEntity.class));
    }

    @Test
    void resolvesTechnicianAdminAndCustomerUserRolesAccurately() {
        Instant now = Instant.now();
        UserEntity tech = new UserEntity(
                UUID.randomUUID(),
                "+919800001111",
                null,
                "Tech User",
                QuickFixRole.TECHNICIAN,
                AccountStatus.ACTIVE,
                null,
                null,
                false,
                now);
        UserEntity admin = new UserEntity(
                UUID.randomUUID(),
                "+919800002222",
                "admin@quickfix.local",
                "Ops Admin",
                QuickFixRole.OPERATIONS_ADMIN,
                AccountStatus.ACTIVE,
                "hash",
                null,
                false,
                now);
        UserEntity customerUser = new UserEntity(
                UUID.randomUUID(),
                "+919800003333",
                null,
                "Registered Customer",
                QuickFixRole.CUSTOMER,
                AccountStatus.ACTIVE,
                null,
                null,
                false,
                now);

        when(userRepository.findByPhoneE164("+919800001111")).thenReturn(Optional.of(tech));
        when(userRepository.findByPhoneE164("+919800002222")).thenReturn(Optional.of(admin));
        when(userRepository.findByPhoneE164("+919800003333")).thenReturn(Optional.of(customerUser));
        when(customerRepository.findByPhoneE164("+919800003333")).thenReturn(Optional.empty());
        when(customerRepository.saveAndFlush(any(CustomerEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThat(service.resolveOrRegisterSender("+919800001111", "Claimed Customer")
                        .role())
                .isEqualTo(WhatsAppSenderRole.TECHNICIAN);
        assertThat(service.resolveOrRegisterSender("+919800002222", "Ops").role())
                .isEqualTo(WhatsAppSenderRole.ADMIN);
        // A user row with CUSTOMER role must NOT be misclassified as ADMIN
        assertThat(service.resolveOrRegisterSender("+919800003333", "Customer").role())
                .isEqualTo(WhatsAppSenderRole.CUSTOMER);
    }
}
