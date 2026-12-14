package ku.restaurant.security;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.WebSecurityCustomizer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
public class SecurityConfig {

    // Cookie name shared by login, logout and the filter (DRY)
    public static final String AUTH_COOKIE_NAME = "__Host-token";

    private UnauthorizedEntryPointJwt unauthorizedHandler;
    private AccessDeniedHandlerLogger accessDeniedHandler;

    @Autowired
    public SecurityConfig(UnauthorizedEntryPointJwt unauthorizedHandler,
                          AccessDeniedHandlerLogger accessDeniedHandler) {
        this.unauthorizedHandler = unauthorizedHandler;
        this.accessDeniedHandler = accessDeniedHandler;
    }

    @Bean
    public JwtCookieAuthFilter authenticationJwtCookieFilter() {
        return new JwtCookieAuthFilter();
    }

    @Bean
    public AuthenticationManager authenticationManager(
            AuthenticationConfiguration authenticationConfiguration
    ) throws Exception {
        return authenticationConfiguration.getAuthenticationManager();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                // Use the CorsFilter bean from CorsConfig
                .cors(Customizer.withDefaults())

                // Disable CSRF: the JWT cookie is SameSite=Strict, so other sites
                // cannot make the browser send it
                .csrf(csrf -> csrf.disable())

                // Set session management to stateless
                .sessionManagement(sessionMnt ->
                        sessionMnt.sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                )

                // Set unauthorized (401) and forbidden (403) handlers; both log the event
                .exceptionHandling(exceptionHandling ->
                        exceptionHandling
                                .authenticationEntryPoint(unauthorizedHandler)
                                .accessDeniedHandler(accessDeniedHandler)
                )

                // Set permissions on endpoints
                .authorizeHttpRequests(authorizeRequests ->
                        authorizeRequests
                                // Our public endpoints
                                .requestMatchers("/api/auth/**").permitAll()

                                // Role-based endpoints
                                .requestMatchers(HttpMethod.GET, "/api/restaurants/**").hasAnyAuthority("ROLE_USER", "ROLE_ADMIN")
                                .requestMatchers(HttpMethod.POST, "/api/restaurants").hasAnyAuthority("ROLE_ADMIN")
                                .requestMatchers(HttpMethod.PUT, "/api/restaurants").hasAnyAuthority("ROLE_ADMIN")
                                .requestMatchers(HttpMethod.DELETE, "/api/restaurants/**").hasAnyAuthority("ROLE_ADMIN")
                                .requestMatchers("/admin/**").hasAuthority("ROLE_ADMIN")

                                // All other endpoints require authentication
                                .anyRequest().authenticated()
                );

        // Add the JWT Token filter
        http.addFilterBefore(authenticationJwtCookieFilter(),
                UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8();
    }

    @Bean
    public WebSecurityCustomizer webSecurityCustomizer() {
        return (web) -> web.ignoring()
                .requestMatchers("/h2-console/**");
    }
}
