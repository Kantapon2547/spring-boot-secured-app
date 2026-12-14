
package ku.restaurant.controller;

import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import ku.restaurant.dto.GoogleAuthRequest;
import ku.restaurant.dto.LoginRequest;
import ku.restaurant.dto.SignupRequest;
import ku.restaurant.dto.UserInfoResponse;
import ku.restaurant.entity.User;
import ku.restaurant.security.AuthCookie;
import ku.restaurant.security.JwtUtil;
import ku.restaurant.service.UserService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Collections;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthenticationController {

    private static final Logger logger =
            LoggerFactory.getLogger(AuthenticationController.class);

    private UserService userService;
    private AuthenticationManager authenticationManager;
    private JwtUtil jwtUtils;

    @Value("${google.clientId}")
    private String googleClientId;

    @Autowired
    public AuthenticationController(
            UserService userService,
            AuthenticationManager authenticationManager,
            JwtUtil jwtUtils) {

        this.userService = userService;
        this.authenticationManager = authenticationManager;
        this.jwtUtils = jwtUtils;
    }

    // Normal username/password login
    @PostMapping("/login")
    public ResponseEntity<Map<String, String>> authenticateUser(
            @Valid @RequestBody LoginRequest request) {

        Authentication authentication =
                authenticationManager.authenticate(
                        new UsernamePasswordAuthenticationToken(
                                request.getUsername(),
                                request.getPassword()
                        )
                );

        UserDetails userDetails =
                (UserDetails) authentication.getPrincipal();

        String token =
                jwtUtils.generateToken(userDetails.getUsername());

        // Store JWT in HttpOnly cookie
        ResponseCookie cookie =
                AuthCookie.create(
                        token,
                        jwtUtils.getExpirationSeconds()
                );

        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(Map.of(
                        "message",
                        "Successfully logged in"
                ));
    }

    // Register using username/password
    @PostMapping("/signup")
    public ResponseEntity<String> registerUser(
            @Valid @RequestBody SignupRequest request) {

        userService.createUser(request);

        return ResponseEntity.ok(
                "User registered successfully!"
        );
    }

    // Google OAuth login
    @PostMapping("/google")
    public ResponseEntity<?> loginWithGoogle(
            @RequestBody GoogleAuthRequest request) throws Exception {

        if (request == null
                || request.getCredential() == null
                || request.getCredential().isBlank()) {

            return ResponseEntity.badRequest()
                    .body("Google credential is required");
        }

        // Verify Google ID token
        GoogleIdTokenVerifier verifier =
                new GoogleIdTokenVerifier.Builder(
                        new NetHttpTransport(),
                        new GsonFactory()
                )
                .setAudience(
                        Collections.singletonList(googleClientId)
                )
                .build();

        GoogleIdToken idToken =
                verifier.verify(request.getCredential());

        if (idToken == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body("Invalid Google token");
        }

        // Extract Google account information
        GoogleIdToken.Payload payload = idToken.getPayload();

        String email = payload.getEmail();
        String name = (String) payload.get("name");

        // Only accept verified Google email addresses
        if (!Boolean.TRUE.equals(payload.getEmailVerified())
                || email == null
                || email.isBlank()) {

            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body("Google email is not verified");
        }

        // Find existing Google user or create a new one
        User user =
                userService.findOrCreateGoogleUser(email, name);

        // Generate the application's normal JWT
        String token =
                jwtUtils.generateToken(user.getUsername());

        // Use the same HttpOnly cookie as normal login
        ResponseCookie cookie =
                AuthCookie.create(
                        token,
                        jwtUtils.getExpirationSeconds()
                );

        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(Map.of(
                        "message",
                        "Successfully logged in using Google"
                ));
    }

    // Get current authenticated user information
    @GetMapping("/me")
    public ResponseEntity<?> me() {

        Authentication auth =
                SecurityContextHolder.getContext()
                        .getAuthentication();

        if (auth == null
                || auth instanceof AnonymousAuthenticationToken
                || !auth.isAuthenticated()) {

            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body("Not authenticated");
        }

        String role = auth.getAuthorities()
                .stream()
                .findFirst()
                .map(GrantedAuthority::getAuthority)
                .orElse("");

        return ResponseEntity.ok(
                new UserInfoResponse(
                        auth.getName(),
                        role
                )
        );
    }

    // Logout and invalidate JWT
    @PostMapping("/logout")
    public ResponseEntity<String> logout(
            HttpServletRequest request) {

        String token = AuthCookie.extractToken(request);

        if (token != null) {
            jwtUtils.invalidateToken(token);
        }

        Authentication auth =
                SecurityContextHolder.getContext()
                        .getAuthentication();

        if (auth != null
                && !(auth instanceof AnonymousAuthenticationToken)) {

            logger.info(
                    "User '{}' has logged out",
                    auth.getName()
            );
        }

        // Clear browser authentication cookie
        return ResponseEntity.ok()
                .header(
                        HttpHeaders.SET_COOKIE,
                        AuthCookie.clear().toString()
                )
                .body("Logged out");
    }
}
