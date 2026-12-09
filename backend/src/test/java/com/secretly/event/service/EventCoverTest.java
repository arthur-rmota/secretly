package com.secretly.event.service;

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
}