package ku.restaurant.security;

import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import ku.restaurant.service.CustomUserDetailsService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Same JWT validation as before, but the token comes from the HttpOnly
 * cookie instead of an "Authorization: Bearer" header.
 *
 * A missing, expired, tampered or revoked token never fails the request here:
 * the request simply stays unauthenticated, so public endpoints (login, signup)
 * keep working even if the browser holds a stale cookie, and protected
 * endpoints answer 401 through the normal entry point. A stale cookie is
 * also cleared, because JavaScript cannot remove an HttpOnly cookie.
 */
@Component
public class JwtCookieAuthFilter extends OncePerRequestFilter {

    private static final Logger logger = LoggerFactory.getLogger(JwtCookieAuthFilter.class);

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private CustomUserDetailsService userDetailsService;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain)
            throws ServletException, IOException {

        String token = AuthCookie.extractToken(request);

        if (token != null && !token.isBlank()) {
            try {
                if (jwtUtil.validateJwtToken(token)) {
                    String username = jwtUtil.getUsernameFromToken(token);
                    UserDetails userDetails = userDetailsService.loadUserByUsername(username);

                    UsernamePasswordAuthenticationToken auth =
                            new UsernamePasswordAuthenticationToken(
                                    userDetails, null, userDetails.getAuthorities());
                    auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                    SecurityContextHolder.getContext().setAuthentication(auth);

                    logger.info("User '{}' with roles {} requested {} {}",
                            userDetails.getUsername(),
                            userDetails.getAuthorities().stream()
                                    .map(GrantedAuthority::getAuthority).toList(),
                            request.getMethod(), request.getRequestURI());
                } else {
                    logger.warn("Rejected revoked or unknown token for {} {}",
                            request.getMethod(), request.getRequestURI());
                    rejectCookie(response);
                }
            } catch (JwtException | UsernameNotFoundException e) {
                // Details go to the log only; the client just sees "unauthenticated"
                logger.warn("Rejected JWT cookie for {} {}: {}: {}",
                        request.getMethod(), request.getRequestURI(),
                        e.getClass().getSimpleName(), e.getMessage());
                rejectCookie(response);
            }
        }

        filterChain.doFilter(request, response);
    }

    private void rejectCookie(HttpServletResponse response) {
        SecurityContextHolder.clearContext();
        response.addHeader(HttpHeaders.SET_COOKIE, AuthCookie.clear().toString());
    }
}
