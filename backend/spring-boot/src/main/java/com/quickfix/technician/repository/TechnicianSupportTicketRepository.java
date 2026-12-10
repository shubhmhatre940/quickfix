package com.quickfix.technician.repository;

import com.quickfix.technician.domain.TechnicianSupportTicketEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TechnicianSupportTicketRepository extends JpaRepository<TechnicianSupportTicketEntity, UUID> {

    List<TechnicianSupportTicketEntity> findByTechnicianIdOrderByCreatedAtDesc(UUID technicianId);
}
