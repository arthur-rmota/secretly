package com.secretly.wish.controller;

import com.secretly.wish.dto.CreateWishRequest;
import com.secretly.wish.dto.WishResponse;
import com.secretly.wish.service.WishService;

import jakarta.validation.Valid;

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
}