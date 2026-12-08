package com.secretly.event.controller;

import com.secretly.event.dto.CreateEventRequest;
import com.secretly.event.dto.CreateEventResponse;
import com.secretly.event.service.EventService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;

@RestController
@RequestMapping("/api/events")
public class EventController {

    private final EventService eventService;

    public EventController(EventService eventService) {
        this.eventService = eventService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CreateEventResponse create(
            Principal principal,
            @Valid @RequestBody CreateEventRequest request
    ) {
        return eventService.create(
                principal.getName(),
                request
        );
    }
}