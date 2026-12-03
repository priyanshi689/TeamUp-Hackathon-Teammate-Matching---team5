package com.teamup.controller;

import com.teamup.auth.UserPrincipal;
import com.teamup.dto.TeamUpDtos.EventRequest;
import com.teamup.model.Event;
import com.teamup.repository.EventRepository;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/events")
public class EventController {

    private final EventRepository eventRepository;

    public EventController(EventRepository eventRepository) {
        this.eventRepository = eventRepository;
    }

    @GetMapping
    public List<Event> listEvents() {
        return eventRepository.findAll();
    }

    @GetMapping("/{id}")
    public Event getEvent(@PathVariable Long id) {
        return eventRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found"));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Event> createEvent(@Valid @RequestBody EventRequest req,
                                             @AuthenticationPrincipal UserPrincipal principal) {
        Event event = new Event();
        event.setTitle(req.title().trim());
        event.setDescription(req.description());
        event.setTheme(req.theme());
        event.setStartDate(req.startDate());
        event.setEndDate(req.endDate());
        event.setMaxTeamSize(req.maxTeamSize());
        event.setCreatedBy(principal.getId());
        return ResponseEntity.status(HttpStatus.CREATED).body(eventRepository.save(event));
    }
}
