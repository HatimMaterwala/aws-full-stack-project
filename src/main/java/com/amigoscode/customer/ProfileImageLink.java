package com.amigoscode.customer;

/**
 * What we send to React when it asks for a profile photo.
 * We send a temporary link, not the photo itself.
 */
public record ProfileImageLink(
        String url,
        long expiresInSeconds
) {}
