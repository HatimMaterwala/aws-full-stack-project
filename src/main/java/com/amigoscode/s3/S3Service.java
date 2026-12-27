package com.amigoscode.s3;

import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;

import java.io.IOException;
import java.time.Duration;

@Service
public class S3Service {
    private final S3Client client;
    private final S3Presigner presigner;

    public S3Service(S3Client s3Client, S3Presigner s3Presigner) {
        this.client = s3Client;
        this.presigner = s3Presigner;
    }

    public void putObject(String bucketName, String key, byte[] file){
        PutObjectRequest objectRequest = PutObjectRequest.builder()
                .bucket(bucketName)
                .key(key)
                .build();

        client.putObject(objectRequest, RequestBody.fromBytes(file));
    }

    public byte[] getObject(String bucketName, String keyName){
        GetObjectRequest objectRequest = GetObjectRequest.builder()
                .key(keyName)
                .bucket(bucketName)
                .build();

        try (ResponseInputStream<GetObjectResponse> res = client.getObject(objectRequest)){
            byte[] data = res.readAllBytes();
            return data;
        }catch (IOException e){
            throw new RuntimeException(e);
        }

    }

    /**
     * Makes a temporary link to ONE private file in S3.
     *
     * Think of a movie ticket: it works for one movie, for a short time.
     * After that, S3 says "Access Denied", even if someone copied the link.
     */
    public String createTemporaryLink(String bucketName, String key, Duration validFor) {
        // 1. Which file do we want to share?
        GetObjectRequest fileRequest = GetObjectRequest.builder()
                .bucket(bucketName)
                .key(key)
                .build();

        // 2. How long should the link work?
        GetObjectPresignRequest linkRequest = GetObjectPresignRequest.builder()
                .signatureDuration(validFor)
                .getObjectRequest(fileRequest)
                .build();

        // 3. Sign it. The signature inside the link proves that WE allowed it.
        //    If anyone changes the file name or the time, the signature stops matching.
        return presigner.presignGetObject(linkRequest).url().toString();
    }
}
