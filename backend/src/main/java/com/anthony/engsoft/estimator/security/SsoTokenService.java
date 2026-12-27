package com.anthony.engsoft.estimator.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Service;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@Service
public class SsoTokenService {

    private static final String SITE_ISSUER = "https://anthonyengsoft.com.br";
    private static final String APP_ISSUER = "project-estimator";
    private static final String SITE_AUDIENCE = "project-estimator";
    private static final String APP_AUDIENCE = "project-estimator-api";
    private static final long SITE_TICKET_MAX_AGE_SECONDS = 120;
    private static final long APP_TOKEN_LIFETIME_SECONDS = 8 * 60 * 60;
    private static final Pattern USERNAME_PATTERN = Pattern.compile("[a-z0-9](?:[a-z0-9-]{0,37}[a-z0-9])?");
    private static final TypeReference<Map<String, Object>> CLAIMS_TYPE = new TypeReference<>() {};

    private final ObjectMapper objectMapper;
    private final JdbcTemplate jdbcTemplate;

    @Value("${app.sso.secret:}")
    private String configuredSecret;

    public SsoTokenService(ObjectMapper objectMapper, JdbcTemplate jdbcTemplate) {
        this.objectMapper = objectMapper;
        this.jdbcTemplate = jdbcTemplate;
    }

    public String exchangeSiteTicket(String ticket) {
        Map<String, Object> claims = verify(ticket);
        validateClaims(claims, SITE_ISSUER, SITE_AUDIENCE, SITE_TICKET_MAX_AGE_SECONDS);
        String username = requiredString(claims, "sub").toLowerCase(Locale.ROOT);
        if (!USERNAME_PATTERN.matcher(username).matches()) {
            throw new IllegalArgumentException("Invalid SSO username.");
        }
        String ticketId = requiredString(claims, "jti");
        if (!ticketId.matches("[a-f0-9]{32}")) {
            throw new IllegalArgumentException("Invalid SSO ticket identifier.");
        }
        jdbcTemplate.update("DELETE FROM used_sso_tickets WHERE expires_at < NOW()");
        int ticketCount = jdbcTemplate.update(
            "INSERT INTO used_sso_tickets (ticket_id, expires_at) "
                + "VALUES (?, ?) ON CONFLICT (ticket_id) DO NOTHING",
            ticketId,
            Timestamp.from(Instant.ofEpochSecond(requiredLong(claims, "exp")))
        );
        if (ticketCount != 1) {
            throw new IllegalArgumentException("SSO ticket has already been used.");
        }
        String role = requiredString(claims, "role");
        if (!List.of("ADMIN", "USER").contains(role)) {
            throw new IllegalArgumentException("Invalid SSO role.");
        }
        long now = Instant.now().getEpochSecond();
        return sign(Map.of(
            "iss", APP_ISSUER,
            "aud", APP_AUDIENCE,
            "sub", username,
            "role", role,
            "iat", now,
            "exp", now + APP_TOKEN_LIFETIME_SECONDS
        ));
    }

    public Authentication authenticate(String token) {
        Map<String, Object> claims = verify(token);
        validateClaims(claims, APP_ISSUER, APP_AUDIENCE, APP_TOKEN_LIFETIME_SECONDS);
        String username = requiredString(claims, "sub").toLowerCase(Locale.ROOT);
        if (!USERNAME_PATTERN.matcher(username).matches()) {
            throw new IllegalArgumentException("Invalid SSO username.");
        }
        String role = requiredString(claims, "role");
        if (!List.of("ADMIN", "USER").contains(role)) {
            throw new IllegalArgumentException("Invalid SSO role.");
        }
        return UsernamePasswordAuthenticationToken.authenticated(
            username,
            null,
            List.of(new SimpleGrantedAuthority("ROLE_" + role))
        );
    }

    private Map<String, Object> verify(String token) {
        try {
            String[] parts = token.split("\\.", -1);
            if (parts.length != 3) {
                throw new IllegalArgumentException("Invalid SSO token.");
            }
            Map<String, Object> header = decodeJson(parts[0]);
            if (!"HS256".equals(header.get("alg")) || !"JWT".equals(header.get("typ"))) {
                throw new IllegalArgumentException("Invalid SSO token header.");
            }
            byte[] expected = signBytes(parts[0] + "." + parts[1]);
            byte[] supplied = Base64.getUrlDecoder().decode(parts[2]);
            if (!MessageDigest.isEqual(expected, supplied)) {
                throw new IllegalArgumentException("Invalid SSO token signature.");
            }
            return decodeJson(parts[1]);
        } catch (IllegalArgumentException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new IllegalArgumentException("Invalid SSO token.", exception);
        }
    }

    private void validateClaims(Map<String, Object> claims, String issuer, String audience, long maxAgeSeconds) {
        if (!issuer.equals(requiredString(claims, "iss"))
            || !audience.equals(requiredString(claims, "aud"))) {
            throw new IllegalArgumentException("Invalid SSO token issuer or audience.");
        }
        long issuedAt = requiredLong(claims, "iat");
        long expiresAt = requiredLong(claims, "exp");
        long now = Instant.now().getEpochSecond();
        if (issuedAt > now + 30 || expiresAt <= now || expiresAt <= issuedAt
            || expiresAt - issuedAt > maxAgeSeconds) {
            throw new IllegalArgumentException("SSO token is expired or has an invalid lifetime.");
        }
    }

    private String sign(Map<String, Object> claims) {
        try {
            String header = encodeJson(Map.of("alg", "HS256", "typ", "JWT"));
            String payload = encodeJson(claims);
            String content = header + "." + payload;
            return content + "." + Base64.getUrlEncoder().withoutPadding().encodeToString(signBytes(content));
        } catch (Exception exception) {
            throw new IllegalStateException("Could not issue SSO token.", exception);
        }
    }

    private byte[] signBytes(String content) throws Exception {
        if (configuredSecret == null) {
            throw new IllegalStateException("PROJECT_ESTIMATOR_SSO_SECRET must contain a base64-encoded 32-byte key.");
        }
        byte[] key;
        try {
            key = Base64.getDecoder().decode(configuredSecret);
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException("PROJECT_ESTIMATOR_SSO_SECRET must contain a base64-encoded 32-byte key.", exception);
        }
        if (key.length != 32) {
            throw new IllegalStateException("PROJECT_ESTIMATOR_SSO_SECRET must contain a base64-encoded 32-byte key.");
        }
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key, "HmacSHA256"));
        return mac.doFinal(content.getBytes(StandardCharsets.US_ASCII));
    }

    private Map<String, Object> decodeJson(String value) throws Exception {
        byte[] decoded = Base64.getUrlDecoder().decode(value);
        return objectMapper.readValue(decoded, CLAIMS_TYPE);
    }

    private String encodeJson(Map<String, Object> value) throws Exception {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(objectMapper.writeValueAsBytes(value));
    }

    private String requiredString(Map<String, Object> claims, String key) {
        Object value = claims.get(key);
        if (!(value instanceof String text) || text.isBlank()) {
            throw new IllegalArgumentException("Invalid SSO token claim.");
        }
        return text;
    }

    private long requiredLong(Map<String, Object> claims, String key) {
        Object value = claims.get(key);
        if (!(value instanceof Number number)) {
            throw new IllegalArgumentException("Invalid SSO token claim.");
        }
        return number.longValue();
    }
}
