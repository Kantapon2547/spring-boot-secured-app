package ku.restaurant;

import com.jayway.jsonpath.JsonPath;
import ku.restaurant.entity.User;
import ku.restaurant.repository.UserRepository;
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
        "spring.datasource.password=test"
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
    void invalidBearerTokenReturns401() throws Exception {
        mockMvc.perform(get("/api/restaurants")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer invalid-token"))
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
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jennyToken))
                .andExpect(status().isOk())
                .andExpect(content().string("[]"));

        String bellinisBody = """
                {
                    "name": "Bellini's",
                    "rating": 4.8,
                    "location": "Bangkhen"
                }
                """;

        mockMvc.perform(post("/api/restaurants")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jennyToken)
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
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bossToken)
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
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jennyToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/restaurants")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bossToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Art of Coffee KU")));

        mockMvc.perform(delete("/api/restaurants/" + createdId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jennyToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/restaurants/" + createdId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bossToken))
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

    private String login(String username, String password) throws Exception {
        String loginBody = """
                {
                    "username": "%s",
                    "password": "%s"
                }
                """.formatted(username, password);

        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody))
                .andExpect(status().isOk())
                .andReturn();

        String token = result.getResponse().getContentAsString();
        assertFalse(token.isBlank());
        return token;
    }
}
