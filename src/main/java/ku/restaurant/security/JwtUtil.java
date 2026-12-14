package ku.restaurant.security;

import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class JwtUtil {

    @Value("${jwt.secret}")
    private String jwtSecret;

    @Value("${jwt.expiration}")
    private int jwtExpirationMs;

    private SecretKey key;

    // Tokens that are currently valid (key: token -> value: username).
    // Logging out removes the token, so a copied token stops working.
    // In production this would be an expiring store such as Redis; here
    // it is in memory, so a restart also logs everybody out.
    private final Map<String, String> tokenStore = new ConcurrentHashMap<>();

    // Initializes the key after the class is instantiated and
    // the jwtSecret is injected, preventing the repeated creation
    // of the key and enhancing performance
    @PostConstruct
    public void init() {
        this.key = Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
    }

    // Generate JWT token
    public String generateToken(String username) {
        String token = Jwts.builder()
                .subject(username)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + jwtExpirationMs))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
        tokenStore.put(token, username);
        return token;
    }

    // Get username from JWT token
    public String getUsernameFromToken(String token) {
        return Jwts.parser()
                .verifyWith(key).build()
                .parseSignedClaims(token)
                .getPayload().getSubject();
    }

    // Validate JWT token.
    // Invalid tokens throw a JwtException (malformed, expired, bad signature,
    // unsupported); JwtCookieAuthFilter catches that and leaves the
    // request unauthenticated.
    public boolean validateJwtToken(String token) {
        Jwts.parser()
                .verifyWith(key).build()
                .parseSignedClaims(token);
        // Signature and expiry are fine; also require that it was not logged out
        return tokenStore.containsKey(token);
    }

    public void invalidateToken(String token) {
        tokenStore.remove(token);
    }

    // Lifetime of a token, used for the cookie's max age
    public long getExpirationSeconds() {
        return jwtExpirationMs / 1000L;
    }
}
