package com.secretly.event.controller;

import com.secretly.event.dto.CreateEventRequest;
import com.secretly.event.dto.CreateEventResponse;
import com.secretly.event.service.EventService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.security.Principal;

@RestController
@RequestMapping("/api/events")
public class EventController {

    private final EventService eventService;

    public EventController(EventService eventService) {
        this.eventService = eventService;
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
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

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public CreateEventResponse createWithCover(
            Principal principal,

            @Valid @RequestPart("event")
            CreateEventRequest request,

            @RequestPart(value = "cover", required = false)
            MultipartFile cover
    ) {
        return eventService.create(
                principal.getName(),
                request,
                cover
        );
    }
}