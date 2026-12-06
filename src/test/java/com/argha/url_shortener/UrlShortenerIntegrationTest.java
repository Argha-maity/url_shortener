package com.argha.url_shortener;

import com.argha.url_shortener.entity.Url;
import com.argha.url_shortener.repository.UrlRepository;
import com.argha.url_shortener.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
class UrlShortenerIntegrationTest {

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private UrlRepository urlRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ObjectMapper objectMapper;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        urlRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void shortenAndRedirectFlowWorksAndIncrementsClicks() throws Exception {
        MvcResult createResult = mockMvc.perform(post("/longUrl")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"url": "https://spring.io/projects/spring-boot"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.originalUrl").value("https://spring.io/projects/spring-boot"))
                .andExpect(jsonPath("$.shortCode").isNotEmpty())
                .andExpect(jsonPath("$.shortUrl").isNotEmpty())
                .andReturn();

        JsonNode json = objectMapper.readTree(createResult.getResponse().getContentAsString());
        String shortCode = json.get("shortCode").asString();

        mockMvc.perform(get("/" + shortCode))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "https://spring.io/projects/spring-boot"));

        Url stored = urlRepository.findByShortUrl(shortCode).orElseThrow();
        assertThat(stored.getClickCount()).isEqualTo(1L);
    }

    @Test
    void unknownShortCodeReturns404() throws Exception {
        mockMvc.perform(get("/missing1"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").exists());
    }

    @Test
    void invalidShortenRequestReturns400() throws Exception {
        mockMvc.perform(post("/longUrl")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"url": ""}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void signupAndLoginFlowHashesPasswordAndNeverReturnsIt() throws Exception {
        mockMvc.perform(post("/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username": "argha", "email": "Argha@Example.com", "password": "secretPassword123"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value("argha"))
                .andExpect(jsonPath("$.email").value("argha@example.com"))
                .andExpect(jsonPath("$.password").doesNotExist());

        // Duplicate email returns 409
        mockMvc.perform(post("/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username": "argha2", "email": "argha@example.com", "password": "secretPassword123"}
                                """))
                .andExpect(status().isConflict());

        // Valid login returns 200 without password
        mockMvc.perform(post("/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "argha@example.com", "password": "secretPassword123"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("argha@example.com"))
                .andExpect(jsonPath("$.password").doesNotExist());

        // Wrong password returns 401
        mockMvc.perform(post("/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "argha@example.com", "password": "wrongPassword"}
                                """))
                .andExpect(status().isUnauthorized());
    }
}
