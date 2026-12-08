package com.secretly.common.storage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;

import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@EnabledIfEnvironmentVariable(
        named = "RUN_STORAGE_TESTS",
        matches = "true"
)
class StorageIntegrationTest {

    @Autowired
    private S3Client s3Client;

    @Value("${app.storage.bucket}")
    private String bucket;

    @Test
    void shouldUploadDownloadAndDeleteObject() {
        String key = "tests/" + UUID.randomUUID() + ".txt";

        String content = "Secretly Storage Test";

        s3Client.headBucket(request -> request
                .bucket(bucket));

        try {
            s3Client.putObject(
                    request -> request
                            .bucket(bucket)
                            .key(key)
                            .contentType("text/plain"),
                    RequestBody.fromString(content)
            );

            String downloadedContent = s3Client
                    .getObjectAsBytes(request -> request
                            .bucket(bucket)
                            .key(key))
                    .asUtf8String();

            assertEquals(content, downloadedContent);

        } finally {
            s3Client.deleteObject(request -> request
                    .bucket(bucket)
                    .key(key));
        }
    }
}