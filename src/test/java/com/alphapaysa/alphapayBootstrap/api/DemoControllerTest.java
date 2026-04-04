package com.alphapaysa.alphapayBootstrap.api;

import com.alphapaysa.alphapayBootstrap.domain.DemoNote;
import com.alphapaysa.alphapayBootstrap.domain.DemoNoteService;
import com.alphapaysa.alphapayBootstrap.infrastructure.security.SecurityConfig;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(DemoController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = "spring.cloud.gcp.sql.enabled=false")
class DemoControllerTest {

    @Autowired MockMvc mockMvc;
    @MockBean JwtDecoder jwtDecoder;
    @MockBean DemoNoteService demoNoteService;

    @Test
    @DisplayName("GET /ping is publicly accessible without a token")
    void ping_isPublic() throws Exception {
        mockMvc.perform(get("/ping"))
                .andExpect(status().isOk())
                .andExpect(content().string("pong!"));
    }

    @Test
    @DisplayName("GET /echo without a token returns 401 Unauthorized")
    void echo_withoutToken_returns401() throws Exception {
        mockMvc.perform(get("/echo").param("q", "hello"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("GET /echo with a valid JWT returns the query parameter value")
    void echo_withToken_returnsValue() throws Exception {
        mockMvc.perform(get("/echo").param("q", "hello").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(content().string("hello"));
    }

    @Test
    @DisplayName("GET /notes with a valid JWT returns the list of notes")
    void listNotes_withToken_returnsNotes() throws Exception {
        when(demoNoteService.findAll()).thenReturn(List.of(
                new DemoNote("hello", Instant.now())
        ));

        mockMvc.perform(get("/notes").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].message").value("hello"));
    }

    @Test
    @DisplayName("POST /notes with a valid JWT returns 201 with the created note")
    void createNote_withToken_returns201() throws Exception {
        when(demoNoteService.save("hello")).thenReturn(new DemoNote("hello", Instant.now()));

        mockMvc.perform(post("/notes").param("message", "hello").with(jwt()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.message").value("hello"));
    }

    @Test
    @DisplayName("GET /boom with a valid JWT returns 500 with INTERNAL_ERROR code")
    void boom_withToken_returns500() throws Exception {
        mockMvc.perform(get("/boom").with(jwt()))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"));
    }
}
