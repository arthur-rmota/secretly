package com.secretly.event.service;

import com.secretly.wish.service.WishService;
import com.secretly.wish.repository.WishRepository;
import com.secretly.wish.dto.CreateWishRequest;
import com.secretly.participant.service.ParticipantService;
import com.secretly.participant.dto.JoinEventRequest;
import org.junit.jupiter.params.provider.ValueSource;
import com.secretly.event.dto.CreateEventRequest;
import com.secretly.event.enums.BudgetMode;
import com.secretly.event.repository.EventRepository;
import com.secretly.user.entity.User;
import com.secretly.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.transaction.TestTransaction;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import com.secretly.event.entity.Event;
import com.secretly.event.enums.CoverAction;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;
import com.secretly.wish.enums.ImageAction;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.UUID;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;

@SpringBootTest
@Transactional
class EventCoverTest {

        @Autowired
        private WishService wishService;

        @Autowired
        private WishRepository wishRepository;

        @Autowired
        private ParticipantService participantService;

        @Autowired
        private EventService eventService;

        @Autowired
        private EventRepository eventRepository;

        @Autowired
        private UserRepository userRepository;

        @Autowired
        private PasswordEncoder passwordEncoder;

        @MockitoBean
        private S3Client s3Client;

        @BeforeEach
        void setUp() {
                clearInvocations(s3Client);
        }

        private User createHost() {
                return userRepository.saveAndFlush(
                                new User(
                                                "Anfitrião de teste",
                                                UUID.randomUUID() + "@example.com",
                                                passwordEncoder.encode("SenhaTeste123")));
        }

        private CreateEventRequest eventRequest() {
                return new CreateEventRequest(
                                "Amigo Secreto",
                                null,
                                null,
                                BudgetMode.NONE,
                                null,
                                null);
        }

        private MockMultipartFile createImage(String format)
                        throws IOException {

                BufferedImage image = new BufferedImage(
                                100,
                                100,
                                BufferedImage.TYPE_INT_RGB);

                ByteArrayOutputStream output = new ByteArrayOutputStream();

                assertTrue(ImageIO.write(image, format, output));

                return new MockMultipartFile(
                                "cover",
                                "cover." + format,
                                "image/" + format,
                                output.toByteArray());
        }

        @Test
        void shouldStoreCoverAndDeleteItOnRollback() throws Exception {
                User host = createHost();

                var response = eventService.create(
                                host.getEmail(),
                                eventRequest(),
                                createImage("png"));

                var event = eventRepository
                                .findById(response.id())
                                .orElseThrow();

                String key = event.getCoverImageKey();

                assertNotNull(key);
                assertTrue(key.startsWith("events/covers/"));
                assertTrue(key.endsWith(".png"));

                verify(s3Client).putObject(
                                argThat((Consumer<PutObjectRequest.Builder> configure) -> {
                                        var builder = PutObjectRequest.builder();
                                        configure.accept(builder);

                                        return key.equals(builder.build().key());
                                }),
                                any(RequestBody.class));

                TestTransaction.flagForRollback();
                TestTransaction.end();

                verify(s3Client).deleteObject(
                                argThat((Consumer<DeleteObjectRequest.Builder> configure) -> {
                                        var builder = DeleteObjectRequest.builder();
                                        configure.accept(builder);

                                        return key.equals(builder.build().key());
                                }));

                assertFalse(
                                eventRepository.existsById(response.id()));
        }

        @Test
        void shouldDownloadCoverAsHost() throws Exception {
                User host = createHost();

                MockMultipartFile image = createImage("png");

                var response = eventService.create(
                                host.getEmail(),
                                eventRequest(),
                                image);

                var event = eventRepository
                                .findById(response.id())
                                .orElseThrow();

                when(s3Client.getObjectAsBytes(
                                any(GetObjectRequest.class))).thenReturn(ResponseBytes.fromByteArray(
                                                GetObjectResponse.builder()
                                                                .contentType("image/png")
                                                                .build(),
                                                image.getBytes()));

                var downloaded = eventService.getCover(
                                host.getEmail(),
                                event.getId());

                assertEquals("image/png", downloaded.contentType());

                assertArrayEquals(
                                image.getBytes(),
                                downloaded.content());
        }

        @Test
        void shouldRejectCoverAccessByAnotherUser() throws Exception {
                User host = createHost();
                User anotherUser = createHost();

                var response = eventService.create(
                                host.getEmail(),
                                eventRequest(),
                                createImage("png"));

                ResponseStatusException exception = assertThrows(
                                ResponseStatusException.class,
                                () -> eventService.getCover(
                                                anotherUser.getEmail(),
                                                response.id()));

                assertEquals(
                                HttpStatus.NOT_FOUND,
                                exception.getStatusCode());

                verify(s3Client, never())
                                .getObjectAsBytes(any(GetObjectRequest.class));
        }

        @Test
        void shouldReturnNotFoundWhenEventHasNoCover() {
                User host = createHost();

                var response = eventService.create(
                                host.getEmail(),
                                eventRequest());

                ResponseStatusException exception = assertThrows(
                                ResponseStatusException.class,
                                () -> eventService.getCover(
                                                host.getEmail(),
                                                response.id()));

                assertEquals(
                                HttpStatus.NOT_FOUND,
                                exception.getStatusCode());

                verifyNoInteractions(s3Client);
        }

        @Test
        void shouldRejectFakeImage() {
                User host = createHost();

                MockMultipartFile file = new MockMultipartFile(
                                "cover",
                                "fake.png",
                                "image/png",
                                "Isto não é uma imagem".getBytes());

                ResponseStatusException exception = assertThrows(
                                ResponseStatusException.class,
                                () -> eventService.create(
                                                host.getEmail(),
                                                eventRequest(),
                                                file));

                assertEquals(
                                HttpStatus.BAD_REQUEST,
                                exception.getStatusCode());

                verifyNoInteractions(s3Client);
        }

        @Test
        void shouldRejectUnsupportedImageFormat() throws Exception {
                User host = createHost();

                MockMultipartFile gif = createImage("gif");

                ResponseStatusException exception = assertThrows(
                                ResponseStatusException.class,
                                () -> eventService.create(
                                                host.getEmail(),
                                                eventRequest(),
                                                gif));

                assertEquals(
                                HttpStatus.BAD_REQUEST,
                                exception.getStatusCode());

                verifyNoInteractions(s3Client);
        }

        @Test
        void shouldRejectOversizedImage() {
                User host = createHost();

                MockMultipartFile file = new MockMultipartFile(
                                "cover",
                                "large.png",
                                "image/png",
                                new byte[5 * 1024 * 1024 + 1]);

                ResponseStatusException exception = assertThrows(
                                ResponseStatusException.class,
                                () -> eventService.create(
                                                host.getEmail(),
                                                eventRequest(),
                                                file));

                assertEquals(
                                HttpStatus.BAD_REQUEST,
                                exception.getStatusCode());

                verifyNoInteractions(s3Client);
        }

        private Consumer<DeleteObjectRequest.Builder> deletionOf(String key) {
                return argThat(configure -> {
                        var builder = DeleteObjectRequest.builder();

                        configure.accept(builder);

                        return key.equals(builder.build().key());
                });
        }

        @Test
        void shouldDeleteNewCoverAndPreservePreviousCoverOnRollback()
                        throws Exception {

                User host = createHost();

                String oldKey = "events/covers/original.png";

                Event event = eventRepository.saveAndFlush(
                                new Event(
                                                host,
                                                "Amigo secreto",
                                                null,
                                                null,
                                                oldKey,
                                                null,
                                                null));

                eventService.update(
                                host.getEmail(),
                                event.getId(),
                                eventRequest(),
                                CoverAction.REPLACE,
                                createImage("png"));

                String newKey = event.getCoverImageKey();

                assertNotNull(newKey);
                assertNotEquals(oldKey, newKey);

                TestTransaction.flagForRollback();
                TestTransaction.end();

                verify(s3Client)
                                .deleteObject(deletionOf(newKey));

                verify(s3Client, never())
                                .deleteObject(deletionOf(oldKey));
        }

        @ParameterizedTest
        @EnumSource(value = CoverAction.class, names = { "REPLACE", "REMOVE" })
        void shouldDeletePreviousCoverOnlyAfterCommit(
                        CoverAction action) throws Exception {
                User host = createHost();

                String oldKey = "events/covers/old-image.png";

                Event event = eventRepository.saveAndFlush(
                                new Event(
                                                host,
                                                "Amigo secreto",
                                                null,
                                                null,
                                                oldKey,
                                                null,
                                                null));

                try {
                        var response = eventService.update(
                                        host.getEmail(),
                                        event.getId(),
                                        eventRequest(),
                                        action,
                                        action == CoverAction.REPLACE
                                                        ? createImage("png")
                                                        : null);

                        if (action == CoverAction.REPLACE) {
                                assertNotNull(response.coverUrl());
                                assertNotEquals(oldKey, event.getCoverImageKey());
                        } else {
                                assertNull(response.coverUrl());
                                assertNull(event.getCoverImageKey());
                        }

                        verify(s3Client, never())
                                        .deleteObject(deletionOf(oldKey));

                        TestTransaction.flagForCommit();
                        TestTransaction.end();

                        verify(s3Client)
                                        .deleteObject(deletionOf(oldKey));

                } finally {
                        if (!TestTransaction.isActive()) {
                                eventRepository.deleteById(event.getId());
                                userRepository.deleteById(host.getId());
                        }
                }
        }

        @Test
        void shouldDownloadOwnWishImages() throws Exception {
                User host = createHost();

                var response = eventService.create(
                                host.getEmail(),
                                eventRequest());

                Event event = eventRepository
                                .findById(response.id())
                                .orElseThrow();

                var guest = participantService.join(
                                event.getInviteCode(),
                                new JoinEventRequest("Felipe"));

                var image = createImage("png");

                var hostWish = wishService.createForHost(
                                host.getEmail(),
                                event.getId(),
                                new CreateWishRequest("Fone de ouvido", null),
                                image);

                var guestWish = wishService.createForGuest(
                                event.getInviteCode(),
                                guest.accessToken(),
                                new CreateWishRequest("Livro", null),
                                image);

                when(s3Client.getObjectAsBytes(
                                any(GetObjectRequest.class)))
                                .thenReturn(ResponseBytes.fromByteArray(
                                                GetObjectResponse.builder()
                                                                .contentType("image/png")
                                                                .build(),
                                                image.getBytes()));

                var hostImage = wishService.getImageForHost(
                                host.getEmail(),
                                event.getId(),
                                hostWish.id());

                var guestImage = wishService.getImageForGuest(
                                event.getInviteCode(),
                                guest.accessToken(),
                                guestWish.id());

                assertTrue(hostWish.hasImage());
                assertTrue(guestWish.hasImage());

                assertEquals("image/png", hostImage.contentType());
                assertEquals("image/png", guestImage.contentType());

                assertArrayEquals(image.getBytes(), hostImage.content());
                assertArrayEquals(image.getBytes(), guestImage.content());

                String hostKey = wishRepository
                                .findById(hostWish.id())
                                .orElseThrow()
                                .getImageKey();

                String guestKey = wishRepository
                                .findById(guestWish.id())
                                .orElseThrow()
                                .getImageKey();

                assertNotEquals(hostKey, guestKey);

                verify(s3Client).getObjectAsBytes(
                                argThat((GetObjectRequest request) -> hostKey.equals(request.key())));

                verify(s3Client).getObjectAsBytes(
                                argThat((GetObjectRequest request) -> guestKey.equals(request.key())));
        }

        @ParameterizedTest
        @ValueSource(booleans = { true, false })
        void shouldRejectAnotherParticipantWishImage(
                        boolean asHost) throws Exception {

                User host = createHost();

                var response = eventService.create(
                                host.getEmail(),
                                eventRequest());

                Event event = eventRepository
                                .findById(response.id())
                                .orElseThrow();

                var firstGuest = participantService.join(
                                event.getInviteCode(),
                                new JoinEventRequest("Felipe"));

                var secondGuest = participantService.join(
                                event.getInviteCode(),
                                new JoinEventRequest("Maria"));

                var wish = wishService.createForGuest(
                                event.getInviteCode(),
                                firstGuest.accessToken(),
                                new CreateWishRequest("Livro", null),
                                createImage("png"));

                var exception = assertThrows(
                                ResponseStatusException.class,
                                () -> {
                                        if (asHost) {
                                                wishService.getImageForHost(
                                                                host.getEmail(),
                                                                event.getId(),
                                                                wish.id());
                                        } else {
                                                wishService.getImageForGuest(
                                                                event.getInviteCode(),
                                                                secondGuest.accessToken(),
                                                                wish.id());
                                        }
                                });

                assertEquals(
                                HttpStatus.NOT_FOUND,
                                exception.getStatusCode());

                verify(s3Client, never())
                                .getObjectAsBytes(any(GetObjectRequest.class));
        }

        @Test
        void shouldReturnNotFoundWhenWishHasNoImage() {
                User host = createHost();

                var event = eventService.create(
                                host.getEmail(),
                                eventRequest());

                var wish = wishService.createForHost(
                                host.getEmail(),
                                event.id(),
                                new CreateWishRequest("Livro", null),
                                null);

                var exception = assertThrows(
                                ResponseStatusException.class,
                                () -> wishService.getImageForHost(
                                                host.getEmail(),
                                                event.id(),
                                                wish.id()));

                assertEquals(
                                HttpStatus.NOT_FOUND,
                                exception.getStatusCode());

                verifyNoInteractions(s3Client);
        }

        @ParameterizedTest
        @EnumSource(ImageAction.class)
        void shouldRespectWishImageAction(
                        ImageAction action) throws Exception {

                User host = createHost();

                var event = eventService.create(
                                host.getEmail(),
                                eventRequest());

                var wish = wishService.createForHost(
                                host.getEmail(),
                                event.id(),
                                new CreateWishRequest("Livro", null),
                                createImage("png"));

                String previousKey = wishRepository
                                .findById(wish.id())
                                .orElseThrow()
                                .getImageKey();

                var updated = wishService.updateForHost(
                                host.getEmail(),
                                event.id(),
                                wish.id(),
                                new CreateWishRequest("Teclado", null),
                                action,
                                action == ImageAction.REPLACE
                                                ? createImage("png")
                                                : null);

                String currentKey = wishRepository
                                .findById(wish.id())
                                .orElseThrow()
                                .getImageKey();

                switch (action) {
                        case KEEP -> {
                                assertEquals(previousKey, currentKey);
                                assertTrue(updated.hasImage());
                        }

                        case REPLACE -> {
                                assertNotNull(currentKey);
                                assertNotEquals(previousKey, currentKey);
                                assertTrue(updated.hasImage());
                        }

                        case REMOVE -> {
                                assertNull(currentKey);
                                assertFalse(updated.hasImage());
                        }
                }

                verify(s3Client, never())
                                .deleteObject(deletionOf(previousKey));
        }

        @Test
        void shouldRejectWishImageReplacementWithoutFile() {
                User host = createHost();

                var event = eventService.create(
                                host.getEmail(),
                                eventRequest());

                var wish = wishService.createForHost(
                                host.getEmail(),
                                event.id(),
                                new CreateWishRequest("Livro", null),
                                null);

                var exception = assertThrows(
                                ResponseStatusException.class,
                                () -> wishService.updateForHost(
                                                host.getEmail(),
                                                event.id(),
                                                wish.id(),
                                                new CreateWishRequest("Livro", null),
                                                ImageAction.REPLACE,
                                                null));

                assertEquals(
                                HttpStatus.BAD_REQUEST,
                                exception.getStatusCode());

                verifyNoInteractions(s3Client);
        }

        @ParameterizedTest
        @ValueSource(booleans = { true, false })
        void shouldDeleteWishImageOnlyAfterCommit(
                        boolean commitDeletion) throws Exception {

                User host = createHost();

                var event = eventService.create(
                                host.getEmail(),
                                eventRequest());

                var wish = wishService.createForHost(
                                host.getEmail(),
                                event.id(),
                                new CreateWishRequest("Livro", null),
                                createImage("png"));

                String imageKey = wishRepository
                                .findById(wish.id())
                                .orElseThrow()
                                .getImageKey();

                TestTransaction.flagForCommit();
                TestTransaction.end();

                try {
                        TestTransaction.start();

                        wishService.deleteForHost(
                                        host.getEmail(),
                                        event.id(),
                                        wish.id());

                        verify(s3Client, never())
                                        .deleteObject(deletionOf(imageKey));

                        if (commitDeletion) {
                                TestTransaction.flagForCommit();
                        } else {
                                TestTransaction.flagForRollback();
                        }

                        TestTransaction.end();

                        if (commitDeletion) {
                                verify(s3Client)
                                                .deleteObject(deletionOf(imageKey));

                                assertFalse(
                                                wishRepository.existsById(wish.id()));
                        } else {
                                verify(s3Client, never())
                                                .deleteObject(deletionOf(imageKey));

                                assertTrue(
                                                wishRepository.existsById(wish.id()));
                        }

                } finally {
                        if (TestTransaction.isActive()) {
                                TestTransaction.flagForRollback();
                                TestTransaction.end();
                        }

                        if (wishRepository.existsById(wish.id())) {
                                wishRepository.deleteById(wish.id());
                        }

                        eventRepository.deleteById(event.id());
                        userRepository.deleteById(host.getId());
                }
        }
}