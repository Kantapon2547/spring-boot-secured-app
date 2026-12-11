package ku.restaurant.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import ku.restaurant.service.CustomUserDetailsService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

import java.io.IOException;

@Component
public class JwtAuthFilter extends OncePerRequestFilter {

    private static final Logger logger = LoggerFactory.getLogger(JwtAuthFilter.class);

    @Autowired
    private JwtUtil jwtUtils;

    @Autowired
    private CustomUserDetailsService userDetailsService;

    // Lets exceptions thrown inside this filter be handled by the
    // @ControllerAdvice (GlobalExceptionHandler), which normally only
    // sees exceptions thrown from controllers.
    @Autowired
    @Qualifier("handlerExceptionResolver")
    private HandlerExceptionResolver exceptionResolver;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {

        try {
            String jwt = null;

            // Get authorization header and validate
            final String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);

            if (authHeader != null && authHeader.startsWith("Bearer "))
                jwt = authHeader.substring(7);

            // Get jwt token and validate
            if (jwt != null && !jwt.isBlank() && jwtUtils.validateJwtToken(jwt)) {

                String username = jwtUtils.getUsernameFromToken(jwt);
                UserDetails userDetails = userDetailsService.loadUserByUsername(username);
                UsernamePasswordAuthenticationToken auth =
                        new UsernamePasswordAuthenticationToken(
                                userDetails,
                                null,
                                userDetails.getAuthorities()
                        );
                auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                SecurityContextHolder.getContext().setAuthentication(auth);

                logger.info("User '{}' with roles {} requested {} {}",
                        userDetails.getUsername(),
                        userDetails.getAuthorities().stream()
                                .map(GrantedAuthority::getAuthority).toList(),
                        request.getMethod(), request.getRequestURI());
            }
        } catch (Exception e) {
            SecurityContextHolder.clearContext();
            // Detailed reason goes to the log only; the client gets a generic message
            logger.warn("Rejected JWT for {} {}: {}: {}", request.getMethod(),
                    request.getRequestURI(), e.getClass().getSimpleName(), e.getMessage());
            if (exceptionResolver.resolveException(request, response, null, e) == null) {
                // No handler matched: fail closed with a generic message
                response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                        "Internal server error");
            }
            return; // stop the chain: the error response has been written
        }

        filterChain.doFilter(request, response);
    }
}
