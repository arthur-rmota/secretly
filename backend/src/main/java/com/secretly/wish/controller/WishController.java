package com.secretly.wish.controller;

import com.secretly.wish.dto.CreateWishRequest;
import com.secretly.wish.dto.WishResponse;
import com.secretly.wish.service.WishService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.security.Principal;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class WishController {

    private static final String GUEST_COOKIE = "SECRETLY_GUEST";

    private final WishService wishService;

    public WishController(WishService wishService) {
        this.wishService = wishService;
    }

    @PostMapping(value = "/events/{eventId}/wishes", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<WishResponse> createForHost(
            Principal principal,
            @PathVariable UUID eventId,
            @Valid @RequestPart("wish") CreateWishRequest request,
            @RequestPart(value = "image", required = false) MultipartFile image) {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .cacheControl(CacheControl.noStore())
                .body(wishService.createForHost(
                        principal.getName(),
                        eventId,
                        request,
                        image));
    }

    @PostMapping(value = "/guest/{inviteCode}/wishes", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<WishResponse> createForGuest(
            @PathVariable UUID inviteCode,
            @CookieValue(name = GUEST_COOKIE, required = false) String accessToken,
            @Valid @RequestPart("wish") CreateWishRequest request,
            @RequestPart(value = "image", required = false) MultipartFile image) {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .cacheControl(CacheControl.noStore())
                .body(wishService.createForGuest(
                        inviteCode,
                        accessToken,
                        request,
                        image));
    }

    @GetMapping("/events/{eventId}/wishes")
    public ResponseEntity<List<WishResponse>> listForHost(
            Principal principal,
            @PathVariable UUID eventId) {

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(wishService.listForHost(
                        principal.getName(),
                        eventId));
    }

    @GetMapping("/guest/{inviteCode}/wishes")
    public ResponseEntity<List<WishResponse>> listForGuest(
            @PathVariable UUID inviteCode,
            @CookieValue(name = GUEST_COOKIE, required = false) String accessToken) {

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(wishService.listForGuest(
                        inviteCode,
                        accessToken));
    }

    @GetMapping("/events/{eventId}/wishes/{wishId}/image")
    public ResponseEntity<byte[]> getImageForHost(
            Principal principal,
            @PathVariable UUID eventId,
            @PathVariable UUID wishId) {

        var image = wishService.getImageForHost(
                principal.getName(),
                eventId,
                wishId);

        return ResponseEntity.ok()
                .contentType(
                        MediaType.parseMediaType(image.contentType()))
                .cacheControl(CacheControl.noStore())
                .body(image.content());
    }

    @GetMapping("/guest/{inviteCode}/wishes/{wishId}/image")
    public ResponseEntity<byte[]> getImageForGuest(
            @PathVariable UUID inviteCode,
            @PathVariable UUID wishId,
            @CookieValue(name = GUEST_COOKIE, required = false) String accessToken) {

        var image = wishService.getImageForGuest(
                inviteCode,
                accessToken,
                wishId);

        return ResponseEntity.ok()
                .contentType(
                        MediaType.parseMediaType(image.contentType()))
                .cacheControl(CacheControl.noStore())
                .body(image.content());
    }
}