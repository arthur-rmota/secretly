package com.secretly.common.storage;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import javax.imageio.ImageWriteParam;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Locale;
import java.util.UUID;

@Service
public class ImageStorageService {

        private static final Logger LOGGER = LoggerFactory.getLogger(ImageStorageService.class);

        private static final long MAX_BYTES = 5 * 1024 * 1024;

        private static final long MAX_PIXELS = 12_000_000;

        private final S3Client s3Client;
        private final String bucket;

        public ImageStorageService(
                        S3Client s3Client,
                        @Value("${app.storage.bucket}") String bucket) {
                this.s3Client = s3Client;
                this.bucket = bucket;
        }

        public String uploadEventCover(MultipartFile file) {
                return uploadImage(file, "events/covers/");
        }

        public String uploadWishImage(MultipartFile file) {
                return uploadImage(file, "wishes/images/");
        }

        private String uploadImage(
                        MultipartFile file,
                        String prefix) {

                if (file.isEmpty() || file.getSize() > MAX_BYTES) {
                        throw invalidImage(
                                        "A imagem deve possuir até 5 MB.");
                }

                ValidatedImage image = validateImage(file);

                String key = prefix
                                + UUID.randomUUID()
                                + "."
                                + image.extension();

                registerRollbackCleanup(key);

                try {
                        s3Client.putObject(
                                        request -> request
                                                        .bucket(bucket)
                                                        .key(key)
                                                        .contentType(image.contentType()),
                                        RequestBody.fromBytes(image.content()));

                        return key;

                } catch (SdkException exception) {
                        throw new ResponseStatusException(
                                        HttpStatus.SERVICE_UNAVAILABLE,
                                        "Não foi possível armazenar a imagem.",
                                        exception);
                }
        }

        private ValidatedImage validateImage(MultipartFile file) {

                try (
                                var input = new MemoryCacheImageInputStream(
                                                new ByteArrayInputStream(file.getBytes()));
                                var output = new ByteArrayOutputStream()) {

                        var readers = ImageIO.getImageReaders(input);

                        if (!readers.hasNext()) {
                                throw invalidImage("Arquivo de imagem inválido.");
                        }

                        ImageReader reader = readers.next();

                        try {
                                reader.setInput(input, true, true);

                                String format = reader.getFormatName()
                                                .toLowerCase(Locale.ROOT);

                                boolean jpeg = format.equals("jpeg")
                                                || format.equals("jpg");

                                boolean png = format.equals("png");

                                if (!jpeg && !png) {
                                        throw invalidImage(
                                                        "Utilize uma imagem JPEG ou PNG.");
                                }

                                long pixels = (long) reader.getWidth(0)
                                                * reader.getHeight(0);

                                if (pixels <= 0 || pixels > MAX_PIXELS) {
                                        throw invalidImage(
                                                        "A imagem deve possuir até 12 megapixels.");
                                }

                                BufferedImage image = reader.read(0);

                                String extension = jpeg ? "jpg" : "png";

                                String contentType = jpeg
                                                ? "image/jpeg"
                                                : "image/png";

                                boolean encoded;

                                if (jpeg) {
                                        var writer = ImageIO
                                                        .getImageWritersByFormatName("jpeg")
                                                        .next();

                                        try (var imageOutput = new MemoryCacheImageOutputStream(output)) {

                                                writer.setOutput(imageOutput);

                                                var params = writer.getDefaultWriteParam();

                                                params.setCompressionMode(
                                                                ImageWriteParam.MODE_EXPLICIT);

                                                params.setCompressionQuality(0.95f);

                                                writer.write(
                                                                null,
                                                                new javax.imageio.IIOImage(image, null, null),
                                                                params);

                                                imageOutput.flush();

                                                encoded = true;

                                        } finally {
                                                writer.dispose();
                                        }
                                } else {
                                        encoded = ImageIO.write(image, "png", output);
                                }

                                if (!encoded || output.size() > MAX_BYTES) {
                                        throw invalidImage(
                                                        "Não foi possível processar a imagem.");
                                }

                                return new ValidatedImage(
                                                output.toByteArray(),
                                                extension,
                                                contentType);

                        } finally {
                                reader.dispose();
                        }

                } catch (IOException | IllegalArgumentException exception) {
                        throw invalidImage("Arquivo de imagem inválido.");
                }
        }

        private void registerRollbackCleanup(String key) {

                if (!TransactionSynchronizationManager
                                .isActualTransactionActive()) {
                        throw new IllegalStateException(
                                        "O upload exige uma transação ativa.");
                }

                TransactionSynchronizationManager.registerSynchronization(
                                new TransactionSynchronization() {

                                        @Override
                                        public void afterCompletion(int status) {

                                                if (status == STATUS_ROLLED_BACK) {
                                                        deleteQuietly(key);
                                                }
                                        }
                                });
        }

        private void deleteQuietly(String key) {
                try {
                        s3Client.deleteObject(request -> request
                                        .bucket(bucket)
                                        .key(key));

                } catch (SdkException exception) {
                        LOGGER.warn(
                                        "Não foi possível remover a imagem: {}",
                                        key);
                }
        }

        private ResponseStatusException invalidImage(String message) {
                return new ResponseStatusException(
                                HttpStatus.BAD_REQUEST,
                                message);
        }

        private record ValidatedImage(
                        byte[] content,
                        String extension,
                        String contentType) {
        }

        public StoredImage downloadImage(String key) {
                try {
                        var image = s3Client.getObjectAsBytes(
                                        GetObjectRequest.builder()
                                                        .bucket(bucket)
                                                        .key(key)
                                                        .build());

                        String contentType = key.endsWith(".png")
                                        ? "image/png"
                                        : "image/jpeg";

                        return new StoredImage(
                                        image.asByteArray(),
                                        contentType);

                } catch (S3Exception exception) {
                        if (exception.statusCode() == 404) {
                                throw new ResponseStatusException(
                                                HttpStatus.NOT_FOUND,
                                                "Imagem não encontrada.");
                        }

                        throw new ResponseStatusException(
                                        HttpStatus.SERVICE_UNAVAILABLE,
                                        "Não foi possível carregar a imagem.",
                                        exception);

                } catch (SdkException exception) {
                        throw new ResponseStatusException(
                                        HttpStatus.SERVICE_UNAVAILABLE,
                                        "Não foi possível carregar a imagem.",
                                        exception);
                }
        }

        public record StoredImage(
                        byte[] content,
                        String contentType) {
        }

        public void deleteAfterCommit(String key) {

                if (key == null) {
                        return;
                }

                if (!TransactionSynchronizationManager
                                .isActualTransactionActive()) {

                        throw new IllegalStateException(
                                        "A remoção exige uma transação ativa.");
                }

                TransactionSynchronizationManager.registerSynchronization(
                                new TransactionSynchronization() {

                                        @Override
                                        public void afterCommit() {
                                                deleteQuietly(key);
                                        }
                                });
        }
}