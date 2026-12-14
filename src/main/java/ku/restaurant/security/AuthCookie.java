package ku.restaurant.security;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseCookie;

/**
 * Builds, clears and reads the HttpOnly cookie that carries the JWT.
 * Kept in one place so login, logout and the filter always agree on the
 * cookie's attributes (OWASP ASVS: __Host- prefix, Secure, HttpOnly, SameSite).
 */
public final class AuthCookie {

    private AuthCookie() {
    }

    public static ResponseCookie create(String token, long maxAgeSeconds) {
        return ResponseCookie.from(SecurityConfig.AUTH_COOKIE_NAME, token)
                .httpOnly(true)      // JavaScript cannot read the cookie
                .secure(true)        // HTTPS only (required by the __Host- prefix)
                .path("/")           // required by the __Host- prefix
                .maxAge(maxAgeSeconds)
                .sameSite("Strict")
                .build();
    }

    // Same attributes with maxAge=0 makes the browser delete the cookie
    public static ResponseCookie clear() {
        return create("", 0);
    }

    public static String extractToken(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) return null;

        for (Cookie cookie : cookies) {
            if (SecurityConfig.AUTH_COOKIE_NAME.equals(cookie.getName()))
                return cookie.getValue();
        }
        return null;
    }
}
