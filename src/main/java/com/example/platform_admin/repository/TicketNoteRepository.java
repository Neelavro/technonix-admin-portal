package com.example.platform_admin.repository;

import com.example.platform_admin.entity.TicketNote;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TicketNoteRepository extends JpaRepository<TicketNote, Long> {
    List<TicketNote> findByTicketId(Long ticketId);
    List<TicketNote> findByTicketIdAndIsInternal(Long ticketId, Boolean isInternal);
}
