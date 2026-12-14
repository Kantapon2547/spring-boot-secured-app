package ku.restaurant;

import com.jayway.jsonpath.JsonPath;
import ku.restaurant.entity.User;
import ku.restaurant.repository.UserRepository;
import jakarta.servlet.http.Cookie;
import ku.restaurant.security.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:restaurant",
        "spring.datasource.username=test",
        "spring.datasource.password=test",
        "db.secret=F3229A0B371ED2D9441B830D21A390C3"
})
@ActiveProfiles("test")
@AutoConfigureMockMvc
class SecurityAndSignupTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Test
    void unauthenticatedRestaurantRequestReturns401() throws Exception {
        mockMvc.perform(get("/api/restaurants"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void invalidCookieTokenReturns401() throws Exception {
        mockMvc.perform(get("/api/restaurants")
                        .cookie(authCookie("invalid-token")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rbacEnforcesUserAndAdminPermissions() throws Exception {
        // Sign up ROLE_USER (jenny)
        String jennySignup = """
                {
                    "name": "JennySmith",
                    "username": "jenny",
                    "password": "pr3ttypr3tty"
                }
                """;

        mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jennySignup))
                .andExpect(status().isOk())
                .andExpect(content().string("User registered successfully!"));

        mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jennySignup))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("Error: Username is already taken!"));

        // Sign up boss and promote to ROLE_ADMIN
        String bossSignup = """
                {
                    "name": "BossTrump",
                    "username": "boss",
                    "password": "s4p3rs4p3r"
                }
                """;

        mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bossSignup))
                .andExpect(status().isOk())
                .andExpect(content().string("User registered successfully!"));

        User boss = userRepository.findByUsername("boss");
        assertNotNull(boss);
        boss.setRole("ROLE_ADMIN");
        userRepository.save(boss);

        String jennyToken = login("jenny", "pr3ttypr3tty");
        String bossToken = login("boss", "s4p3rs4p3r");

        // ROLE_USER can GET, but cannot POST / PUT / DELETE
        mockMvc.perform(get("/api/restaurants")
                        .cookie(authCookie(jennyToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty());

        String bellinisBody = """
                {
                    "name": "Bellini's",
                    "rating": 4.8,
                    "location": "Bangkhen"
                }
                """;

        mockMvc.perform(post("/api/restaurants")
                        .cookie(authCookie(jennyToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bellinisBody))
                .andExpect(status().isForbidden());

        // ROLE_ADMIN can POST, GET, PUT, and DELETE
        String artOfCoffeeBody = """
                {
                    "name": "Art of Coffee",
                    "rating": 5.0,
                    "location": "Bangkhen"
                }
                """;

        MvcResult createResult = mockMvc.perform(post("/api/restaurants")
                        .cookie(authCookie(bossToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(artOfCoffeeBody))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Art of Coffee")))
                .andReturn();

        String createdId = JsonPath.read(createResult.getResponse().getContentAsString(), "$.id");

        String updateBody = """
                {
                    "id": "%s",
                    "name": "Art of Coffee KU",
                    "rating": 4.9,
                    "location": "Bangkhen"
                }
                """.formatted(createdId);

        mockMvc.perform(put("/api/restaurants")
                        .cookie(authCookie(jennyToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/restaurants")
                        .cookie(authCookie(bossToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Art of Coffee KU")));

        mockMvc.perform(delete("/api/restaurants/" + createdId)
                        .cookie(authCookie(jennyToken)))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/restaurants/" + createdId)
                        .cookie(authCookie(bossToken)))
                .andExpect(status().isOk());
    }

    @Test
    void invalidSignupReturns400WithFieldErrors() throws Exception {
        String badSignup = """
                {
                    "name": "Jenny",
                    "username": "aa",
                    "password": "bb"
                }
                """;

        mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(badSignup))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.username").value("Username must be at least 4 characters in length"))
                .andExpect(jsonPath("$.password").value("Password must be at least 8 characters in length"));
    }

    @Test
    void badLoginReturns401() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\": \"abc\", \"password\": \"abc\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void loginSetsSecureHttpOnlyCookieAndMeReturnsUserInfo() throws Exception {
        signup("Mia", "miauser", "pr3ttypr3tty");

        MvcResult result = loginResult("miauser", "pr3ttypr3tty");
        String setCookie = result.getResponse().getHeader(HttpHeaders.SET_COOKIE);

        assertNotNull(setCookie);
        assertTrue(setCookie.startsWith(SecurityConfig.AUTH_COOKIE_NAME + "="));
        assertTrue(setCookie.contains("HttpOnly"));
        assertTrue(setCookie.contains("Secure"));
        assertTrue(setCookie.contains("SameSite=Strict"));
        assertTrue(setCookie.contains("Path=/"));
        // The token must not be in the response body
        assertFalse(result.getResponse().getContentAsString().contains("eyJ"));

        mockMvc.perform(get("/api/auth/me")
                        .cookie(authCookie(tokenFrom(result))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("miauser"))
                .andExpect(jsonPath("$.role").value("ROLE_USER"));
    }

    @Test
    void meWithoutCookieReturns401() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void logoutRevokesTokenAndClearsCookie() throws Exception {
        signup("Leo", "leouser", "pr3ttypr3tty");
        String token = login("leouser", "pr3ttypr3tty");

        mockMvc.perform(get("/api/restaurants").cookie(authCookie(token)))
                .andExpect(status().isOk());

        MvcResult logout = mockMvc.perform(post("/api/auth/logout")
                        .cookie(authCookie(token)))
                .andExpect(status().isOk())
                .andReturn();
        assertTrue(logout.getResponse().getHeader(HttpHeaders.SET_COOKIE).contains("Max-Age=0"));

        // The old token no longer works, even though it has not expired
        mockMvc.perform(get("/api/restaurants").cookie(authCookie(token)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void staleCookieDoesNotBreakLogin() throws Exception {
        signup("Ann", "annuser", "pr3ttypr3tty");

        mockMvc.perform(post("/api/auth/login")
                        .cookie(authCookie("stale-or-invalid-token"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\": \"annuser\", \"password\": \"pr3ttypr3tty\"}"))
                .andExpect(status().isOk());
    }

    private Cookie authCookie(String token) {
        return new Cookie(SecurityConfig.AUTH_COOKIE_NAME, token);
    }

    private void signup(String name, String username, String password) throws Exception {
        String body = """
                {
                    "name": "%s",
                    "username": "%s",
                    "password": "%s"
                }
                """.formatted(name, username, password);

        mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk());
    }

    private MvcResult loginResult(String username, String password) throws Exception {
        String loginBody = """
                {
                    "username": "%s",
                    "password": "%s"
                }
                """.formatted(username, password);

        return mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody))
                .andExpect(status().isOk())
                .andReturn();
    }

    // Reads the JWT out of the Set-Cookie header, like a browser would store it
    private String tokenFrom(MvcResult result) {
        String setCookie = result.getResponse().getHeader(HttpHeaders.SET_COOKIE);
        assertNotNull(setCookie);
        String prefix = SecurityConfig.AUTH_COOKIE_NAME + "=";
        int end = setCookie.indexOf(';');
        String token = setCookie.substring(prefix.length(), end);
        assertFalse(token.isBlank());
        return token;
    }

    private String login(String username, String password) throws Exception {
        return tokenFrom(loginResult(username, password));
    }
}
