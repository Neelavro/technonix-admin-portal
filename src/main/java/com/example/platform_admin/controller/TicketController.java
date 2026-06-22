package com.example.platform_admin.controller;

import com.example.platform_admin.dto.ApiResponse;
import com.example.platform_admin.dto.TicketNoteRequest;
import com.example.platform_admin.dto.TicketRequest;
import com.example.platform_admin.entity.TicketStatus;
import com.example.platform_admin.service.AuditLogService;
import com.example.platform_admin.service.TicketService;
import com.example.platform_admin.util.IpExtractorUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/tickets")
@RequiredArgsConstructor
public class TicketController {

    private final TicketService ticketService;
    private final AuditLogService auditLogService;

    @GetMapping
    public ResponseEntity<ApiResponse> getTickets(
            @RequestParam(required = false) Long schoolId,
            @RequestParam(required = false) TicketStatus status,
            @RequestParam(required = false) String assignedTo) {
        if (schoolId != null) {
            return ResponseEntity.ok(ApiResponse.success("Tickets retrieved", ticketService.getBySchool(schoolId)));
        }
        if (status != null) {
            return ResponseEntity.ok(ApiResponse.success("Tickets retrieved", ticketService.getByStatus(status)));
        }
        if (assignedTo != null) {
            return ResponseEntity.ok(ApiResponse.success("Tickets retrieved", ticketService.getByAssignee(assignedTo)));
        }
        return ResponseEntity.ok(ApiResponse.success("Tickets retrieved", ticketService.getAll()));
    }

    @PostMapping
    public ResponseEntity<ApiResponse> createTicket(
            @Valid @RequestBody TicketRequest request,
            Authentication auth,
            HttpServletRequest httpRequest) {
        String ip = IpExtractorUtil.extractIp(httpRequest);
        var ticket = ticketService.createTicket(request, auth.getName(), ip);
        auditLogService.log(getAdminId(auth), auth.getName(), "CREATE", "Ticket",
                ticket.getId().toString(), ip, "Created ticket: " + ticket.getTitle());
        return ResponseEntity.ok(ApiResponse.success("Ticket created", ticket));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse> getTicket(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("Ticket retrieved", ticketService.getTicket(id)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse> updateTicket(
            @PathVariable Long id,
            @Valid @RequestBody TicketRequest request,
            Authentication auth,
            HttpServletRequest httpRequest) {
        var ticket = ticketService.updateTicket(id, request);
        String ip = IpExtractorUtil.extractIp(httpRequest);
        auditLogService.log(getAdminId(auth), auth.getName(), "UPDATE", "Ticket",
                id.toString(), ip, "Updated ticket: " + ticket.getTitle());
        return ResponseEntity.ok(ApiResponse.success("Ticket updated", ticket));
    }

    @PostMapping("/{id}/assign")
    public ResponseEntity<ApiResponse> assignTicket(
            @PathVariable Long id,
            @RequestParam String username,
            Authentication auth,
            HttpServletRequest httpRequest) {
        var ticket = ticketService.assignTicket(id, username);
        String ip = IpExtractorUtil.extractIp(httpRequest);
        auditLogService.log(getAdminId(auth), auth.getName(), "ASSIGN", "Ticket",
                id.toString(), ip, "Assigned ticket to " + username);
        return ResponseEntity.ok(ApiResponse.success("Ticket assigned", ticket));
    }

    @PostMapping("/{id}/close")
    public ResponseEntity<ApiResponse> closeTicket(
            @PathVariable Long id,
            Authentication auth,
            HttpServletRequest httpRequest) {
        var ticket = ticketService.closeTicket(id);
        String ip = IpExtractorUtil.extractIp(httpRequest);
        auditLogService.log(getAdminId(auth), auth.getName(), "CLOSE", "Ticket",
                id.toString(), ip, "Closed ticket");
        return ResponseEntity.ok(ApiResponse.success("Ticket closed", ticket));
    }

    @GetMapping("/{id}/notes")
    public ResponseEntity<ApiResponse> getNotes(
            @PathVariable Long id,
            @RequestParam(defaultValue = "true") boolean includeInternal) {
        return ResponseEntity.ok(ApiResponse.success("Notes retrieved",
                ticketService.getNotes(id, includeInternal)));
    }

    @PostMapping("/{id}/notes")
    public ResponseEntity<ApiResponse> addNote(
            @PathVariable Long id,
            @Valid @RequestBody TicketNoteRequest request,
            Authentication auth,
            HttpServletRequest httpRequest) {
        var note = ticketService.addNote(id, request, auth.getName());
        String ip = IpExtractorUtil.extractIp(httpRequest);
        auditLogService.log(getAdminId(auth), auth.getName(), "ADD_NOTE", "TicketNote",
                note.getId().toString(), ip, "Added note to ticket " + id);
        return ResponseEntity.ok(ApiResponse.success("Note added", note));
    }

    private Long getAdminId(Authentication auth) {
        if (auth.getDetails() instanceof java.util.Map<?, ?> details) {
            Object adminId = details.get("adminId");
            if (adminId instanceof Number n) return n.longValue();
        }
        return null;
    }
}
