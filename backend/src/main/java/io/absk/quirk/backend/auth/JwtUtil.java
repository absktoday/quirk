package io.absk.quirk.backend.auth;

import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.ApplicationScoped;
import java.text.ParseException;
import java.util.Date;
import java.util.UUID;

@ApplicationScoped
public class JwtUtil {

    private static final long EXPIRATION_MS = 7 * 24 * 60 * 60 * 1000L; // 7 days

    private byte[] secret;

    @PostConstruct
    void init() {
        String envSecret = System.getenv("JWT_SECRET");
        if (envSecret == null || envSecret.isBlank()) {
            envSecret = System.getProperty("quirk.jwt.secret", "default-dev-secret-change-in-production-please");
        }
        // HMAC-SHA256 requires at least 32 bytes; pad if shorter
        this.secret = padSecret(envSecret);
    }

    /**
     * Generate a signed JWT for a given user ID.
     */
    public String generateToken(UUID userId, String username) {
        try {
            JWSSigner signer = new MACSigner(secret);

            JWTClaimsSet claims = new JWTClaimsSet.Builder()
                    .subject(userId.toString())
                    .claim("username", username)
                    .issueTime(new Date())
                    .expirationTime(new Date(System.currentTimeMillis() + EXPIRATION_MS))
                    .build();

            SignedJWT signedJWT = new SignedJWT(
                    new JWSHeader(JWSAlgorithm.HS256),
                    claims
            );
            signedJWT.sign(signer);

            return signedJWT.serialize();
        } catch (JOSEException e) {
            throw new RuntimeException("Failed to sign JWT", e);
        }
    }

    /**
     * Parse and validate a JWT token. Returns the claims if valid, null otherwise.
     */
    public JWTClaimsSet validateToken(String token) {
        try {
            SignedJWT signedJWT = SignedJWT.parse(token);
            JWSVerifier verifier = new MACVerifier(secret);

            if (!signedJWT.verify(verifier)) {
                return null;
            }

            JWTClaimsSet claims = signedJWT.getJWTClaimsSet();

            // Check expiration
            if (claims.getExpirationTime() != null && claims.getExpirationTime().before(new Date())) {
                return null;
            }

            return claims;
        } catch (ParseException | JOSEException e) {
            return null;
        }
    }

    /**
     * Extract user ID from a valid token.
     */
    public UUID getUserId(String token) {
        JWTClaimsSet claims = validateToken(token);
        if (claims == null) return null;
        return UUID.fromString(claims.getSubject());
    }

    private byte[] padSecret(String secret) {
        byte[] bytes = secret.getBytes();
        if (bytes.length >= 32) return bytes;
        byte[] padded = new byte[32];
        System.arraycopy(bytes, 0, padded, 0, bytes.length);
        return padded;
    }
}
