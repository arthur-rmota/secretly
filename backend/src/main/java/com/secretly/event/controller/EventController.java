package com.secretly.event.controller;

import com.secretly.event.dto.CreateEventRequest;
import com.secretly.event.dto.CreateEventResponse;
import com.secretly.event.dto.EventInviteResponse;
import com.secretly.event.service.EventService;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import java.util.UUID;
import jakarta.validation.Valid;
import com.secretly.event.dto.EventSummaryResponse;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import com.secretly.event.enums.CoverAction;
import java.security.Principal;

@RestController
@RequestMapping("/api/events")
public class EventController {

        private final EventService eventService;

        public EventController(EventService eventService) {
                this.eventService = eventService;
        }

        @GetMapping
        public ResponseEntity<List<EventSummaryResponse>> listMyEvents(
                        Principal principal) {
                return ResponseEntity.ok()
                                .cacheControl(CacheControl.noStore())
                                .body(eventService.listMyEvents(principal.getName()));
        }

        @GetMapping("/{eventId}")
        public ResponseEntity<EventSummaryResponse> getDetails(
                        Principal principal,
                        @PathVariable UUID eventId) {
                return ResponseEntity.ok()
                                .cacheControl(CacheControl.noStore())
                                .body(eventService.getDetails(
                                                principal.getName(),
                                                eventId));
        }

        @GetMapping("/{eventId}/cover")
        public ResponseEntity<byte[]> getCover(
                        Principal principal,
                        @PathVariable UUID eventId) {
                var image = eventService.getCover(
                                principal.getName(),
                                eventId);

                return ResponseEntity.ok()
                                .contentType(
                                                MediaType.parseMediaType(image.contentType()))
                                .cacheControl(CacheControl.noStore())
                                .body(image.content());
        }

        @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
        @ResponseStatus(HttpStatus.CREATED)
        public CreateEventResponse create(
                        Principal principal,
                        @Valid @RequestBody CreateEventRequest request) {
                return eventService.create(
                                principal.getName(),
                                request);
        }

        @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
        @ResponseStatus(HttpStatus.CREATED)
        public CreateEventResponse createWithCover(
                        Principal principal,

                        @Valid @RequestPart("event") CreateEventRequest request,

                        @RequestPart(value = "cover", required = false) MultipartFile cover) {
                return eventService.create(
                                principal.getName(),
                                request,
                                cover);
        }

        @PutMapping(value = "/{eventId}", consumes = MediaType.APPLICATION_JSON_VALUE)
        public ResponseEntity<EventSummaryResponse> update(
                        Principal principal,
                        @PathVariable UUID eventId,
                        @Valid @RequestBody CreateEventRequest request) {
                return ResponseEntity.ok()
                                .cacheControl(CacheControl.noStore())
                                .body(eventService.update(
                                                principal.getName(),
                                                eventId,
                                                request));
        }

        @PutMapping(value = "/{eventId}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
        public ResponseEntity<EventSummaryResponse> updateWithCover(
                        Principal principal,
                        @PathVariable UUID eventId,
                        @Valid @RequestPart("event") CreateEventRequest request,
                        @RequestParam("coverAction") CoverAction coverAction,
                        @RequestPart(value = "cover", required = false) MultipartFile cover) {
                return ResponseEntity.ok()
                                .cacheControl(CacheControl.noStore())
                                .body(eventService.update(
                                                principal.getName(),
                                                eventId,
                                                request,
                                                coverAction,
                                                cover));
        }

        @PostMapping("/{eventId}/close-registrations")
        public ResponseEntity<EventSummaryResponse> closeRegistrations(
                        Principal principal,
                        @PathVariable UUID eventId) {

                return ResponseEntity.ok()
                                .cacheControl(CacheControl.noStore())
                                .body(eventService.closeRegistrations(
                                                principal.getName(),
                                                eventId));
        }

        @PostMapping("/{eventId}/close")
        public ResponseEntity<EventSummaryResponse> close(
                        Principal principal,
                        @PathVariable UUID eventId) {

                return ResponseEntity.ok()
                                .cacheControl(CacheControl.noStore())
                                .body(eventService.close(
                                                principal.getName(),
                                                eventId));
        }

        @GetMapping("/{eventId}/invite")
        public ResponseEntity<EventInviteResponse> getInvite(
                        Principal principal,
                        @PathVariable UUID eventId) {

                return ResponseEntity.ok()
                                .cacheControl(CacheControl.noStore())
                                .body(eventService.getInvite(
                                                principal.getName(),
                                                eventId));
        }
}