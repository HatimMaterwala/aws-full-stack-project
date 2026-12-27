package com.amigoscode.s3;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.http.AbortableInputStream;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class S3ServiceTest {

    @Mock
    private S3Client s3Client;
    // A real presigner with fake keys. Signing happens on our own computer,
    // so this test never calls AWS.
    private final S3Presigner s3Presigner = S3Presigner.builder()
            .region(Region.CA_CENTRAL_1)
            .credentialsProvider(StaticCredentialsProvider.create(
                    AwsBasicCredentials.create("fake-key", "fake-secret")))
            .build();
    private S3Service underTest;

    @BeforeEach
    void setUp() {
        underTest = new S3Service(s3Client, s3Presigner);
    }

    @Test
    void canCreateTemporaryLink() {
        // When
        String url = underTest.createTemporaryLink(
                "customer", "profile-images/1/abc", Duration.ofMinutes(10));

        // Then the link points to our file, is signed, and stops working after 600 seconds
        assertThat(url)
                .startsWith("https://customer.s3.ca-central-1.amazonaws.com/profile-images/1/abc?")
                .contains("X-Amz-Expires=600")
                .contains("X-Amz-Signature=");
    }

    @Test
    void canPutObject() throws IOException {
        // Given
        String bucket = "customer";
        String key = "foo";
        byte[] data = "Hello World".getBytes();

        // When
        underTest.putObject(bucket, key, data);

        // Then
        ArgumentCaptor<PutObjectRequest> putObjectRequestArgumentCaptor =
                ArgumentCaptor.forClass(PutObjectRequest.class);
        ArgumentCaptor<RequestBody> requestBodyArgumentCaptor =
                ArgumentCaptor.forClass(RequestBody.class);

        verify(s3Client).putObject(
                putObjectRequestArgumentCaptor.capture(),
                requestBodyArgumentCaptor.capture()
        );

        PutObjectRequest putObjectRequestArgumentCaptorValue = putObjectRequestArgumentCaptor.getValue();
        assertThat(putObjectRequestArgumentCaptorValue.bucket()).isEqualTo(bucket);
        assertThat(putObjectRequestArgumentCaptorValue.key()).isEqualTo(key);

        RequestBody requestBodyArgumentCaptorValue = requestBodyArgumentCaptor.getValue();
        assertThat(
                requestBodyArgumentCaptorValue.contentStreamProvider().newStream().readAllBytes()
        ).isEqualTo(data);
    }

    @Test
    void canGetObject() throws IOException {
        // Given
        String bucket = "customer";
        String key = "foo";
        byte[] expected = "Hello World".getBytes();

        GetObjectRequest getObjectRequest = GetObjectRequest.builder()
                .bucket(bucket)
                .key(key)
                .build();

        // ResponseInputStream is a final class in recent SDKs, so Mockito can't mock it.
        // Build a real one around an in-memory stream instead.
        ResponseInputStream<GetObjectResponse> res = new ResponseInputStream<>(
                GetObjectResponse.builder().build(),
                AbortableInputStream.create(new ByteArrayInputStream(expected))
        );
        when(s3Client.getObject(getObjectRequest)).thenReturn(res);

        // When
        byte[] actual = underTest.getObject(bucket, key);

        // Then
        assertThat(actual).isEqualTo(expected);
    }

    @Test
    void willThrowWhenGetObjectFails() throws IOException {
        // Given
        String bucket = "customer";
        String key = "foo";

        GetObjectRequest getObjectRequest = GetObjectRequest.builder()
                .bucket(bucket)
                .key(key)
                .build();

        // a stream that blows up as soon as anyone tries to read it
        InputStream brokenStream = new InputStream() {
            @Override
            public int read() throws IOException {
                throw new IOException("Cannot read bytes");
            }
        };
        ResponseInputStream<GetObjectResponse> res = new ResponseInputStream<>(
                GetObjectResponse.builder().build(),
                AbortableInputStream.create(brokenStream)
        );
        when(s3Client.getObject(getObjectRequest)).thenReturn(res);

        // When + Then
        assertThatThrownBy(() -> underTest.getObject(bucket, key))
                .isInstanceOf(RuntimeException.class)
                .hasRootCauseInstanceOf(IOException.class)
                .hasRootCauseMessage("Cannot read bytes");
    }
}
