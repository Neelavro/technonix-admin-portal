package com.example.platform_admin.service;

import com.example.platform_admin.config.EntityNotFoundException;
import com.example.platform_admin.dto.TicketNoteRequest;
import com.example.platform_admin.dto.TicketRequest;
import com.example.platform_admin.entity.*;
import com.example.platform_admin.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class TicketService {

    private final TicketRepository ticketRepository;
    private final TicketNoteRepository ticketNoteRepository;
    private final SchoolRepository schoolRepository;

    public Ticket createTicket(TicketRequest request, String createdBy, String ipAddress) {
        School school = schoolRepository.findById(request.getSchoolId())
                .orElseThrow(() -> new EntityNotFoundException("School", request.getSchoolId()));

        Ticket ticket = new Ticket();
        ticket.setSchoolId(request.getSchoolId());
        ticket.setSchoolName(school.getName());
        ticket.setTitle(request.getTitle());
        ticket.setDescription(request.getDescription());
        ticket.setPriority(request.getPriority());
        ticket.setStatus(TicketStatus.OPEN);
        ticket.setCreatedBy(createdBy);
        ticket.setIpAddress(ipAddress);
        return ticketRepository.save(ticket);
    }

    public Ticket updateTicket(Long id, TicketRequest request) {
        Ticket ticket = getTicketEntity(id);
        ticket.setTitle(request.getTitle());
        ticket.setDescription(request.getDescription());
        ticket.setPriority(request.getPriority());
        return ticketRepository.save(ticket);
    }

    public Ticket closeTicket(Long id) {
        Ticket ticket = getTicketEntity(id);
        ticket.setStatus(TicketStatus.CLOSED);
        ticket.setResolvedAt(LocalDateTime.now());
        return ticketRepository.save(ticket);
    }

    public Ticket assignTicket(Long id, String adminUsername) {
        Ticket ticket = getTicketEntity(id);
        ticket.setAssignedTo(adminUsername);
        ticket.setStatus(TicketStatus.IN_PROGRESS);
        return ticketRepository.save(ticket);
    }

    public TicketNote addNote(Long ticketId, TicketNoteRequest request, String createdBy) {
        getTicketEntity(ticketId); // validate exists
        TicketNote note = new TicketNote();
        note.setTicketId(ticketId);
        note.setNote(request.getNote());
        note.setIsInternal(request.getIsInternal());
        note.setCreatedBy(createdBy);
        return ticketNoteRepository.save(note);
    }

    public List<TicketNote> getNotes(Long ticketId, boolean includeInternal) {
        if (includeInternal) {
            return ticketNoteRepository.findByTicketId(ticketId);
        }
        return ticketNoteRepository.findByTicketIdAndIsInternal(ticketId, false);
    }

    public Ticket getTicket(Long id) {
        return getTicketEntity(id);
    }

    public List<Ticket> getBySchool(Long schoolId) {
        return ticketRepository.findBySchoolId(schoolId);
    }

    public List<Ticket> getByStatus(TicketStatus status) {
        return ticketRepository.findByStatus(status);
    }

    public List<Ticket> getByAssignee(String assignedTo) {
        return ticketRepository.findByAssignedTo(assignedTo);
    }

    public List<Ticket> getAll() {
        return ticketRepository.findAll();
    }

    private Ticket getTicketEntity(Long id) {
        return ticketRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Ticket", id));
    }
}
