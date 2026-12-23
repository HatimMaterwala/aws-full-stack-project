package com.amigoscode.s3;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.Bucket;
import software.amazon.awssdk.services.s3.model.ListBucketsResponse;
import software.amazon.awssdk.services.s3.model.S3Exception;
import java.util.List;


@Configuration  
public class S3Config {
    @Value("${aws.region}")
    private String region;

    @Bean
    public S3Client s3Client() {
        Region myRegion = Region.of(region);
        return S3Client.builder().region(myRegion).build();
    }
    
}
