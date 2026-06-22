package com.example.platform_admin.repository;

import com.example.platform_admin.entity.Ticket;
import com.example.platform_admin.entity.TicketPriority;
import com.example.platform_admin.entity.TicketStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TicketRepository extends JpaRepository<Ticket, Long> {
    List<Ticket> findBySchoolId(Long schoolId);
    List<Ticket> findByStatus(TicketStatus status);
    List<Ticket> findByPriority(TicketPriority priority);
    List<Ticket> findByAssignedTo(String assignedTo);
    List<Ticket> findBySchoolIdAndStatus(Long schoolId, TicketStatus status);
}
