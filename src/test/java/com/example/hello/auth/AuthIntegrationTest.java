package com.example.hello.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import javax.servlet.http.Cookie;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AuthIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void publicPagesAndHealthAreAccessible() throws Exception {
        mockMvc.perform(get("/login.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("vue.global.prod.js")));
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
        assertNotNull(csrfCookie(), "CSRF cookie should be issued");
    }

    @Test
    void unauthenticatedRequestReturnsProblemJson() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.type").value("urn:problem:hello-service:unauthorized"))
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void loginWithValidCredentialsEstablishesSession() throws Exception {
        Cookie csrf = csrfCookie();
        MvcResult result = postLogin("admin", "Admin@123", csrf, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("admin"))
                .andExpect(jsonPath("$.displayName").value("系统管理员"))
                .andExpect(jsonPath("$.message").value("Login successful"))
                .andExpect(jsonPath("$.requestId").isNotEmpty())
                .andReturn();
        assertNotNull(result.getRequest().getSession(false), "Session should be created on login");
    }

    @Test
    void loginWithInvalidPasswordReturns401() throws Exception {
        postLogin("admin", "wrong-password", csrfCookie(), null)
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.detail").value("Invalid username or password"));
    }

    @Test
    void loginWithBlankUsernameReturns400() throws Exception {
        postLogin("  ", "Admin@123", csrfCookie(), null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("urn:problem:hello-service:invalid-parameter"));
    }

    @Test
    void loginWithoutCsrfTokenReturns403() throws Exception {
        Map<String, String> body = new HashMap<>();
        body.put("username", "admin");
        body.put("password", "Admin@123");
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.type").value("urn:problem:hello-service:forbidden"));
    }

    @Test
    void authenticatedSessionCanAccessMeAndLogout() throws Exception {
        Cookie csrf = csrfCookie();
        MockHttpSession session = (MockHttpSession) postLogin("admin", "Admin@123", csrf, null)
                .andExpect(status().isOk())
                .andReturn().getRequest().getSession(false);
        assertNotNull(session);

        mockMvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("admin"));

        mockMvc.perform(post("/api/auth/logout").session(session)
                        .cookie(csrf).header("X-XSRF-TOKEN", csrf.getValue()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Logged out"));

        mockMvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().isUnauthorized());
    }

    private org.springframework.test.web.servlet.ResultActions postLogin(
            String username, String password, Cookie csrf, MockHttpSession session) throws Exception {
        Map<String, String> body = new HashMap<>();
        body.put("username", username);
        body.put("password", password);
        org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder builder = post("/api/auth/login")
                .cookie(csrf)
                .header("X-XSRF-TOKEN", csrf.getValue())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body));
        if (session != null) {
            builder.session(session);
        }
        return mockMvc.perform(builder);
    }

    private Cookie csrfCookie() throws Exception {
        Cookie cookie = mockMvc.perform(get("/api/auth/csrf"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getCookie("XSRF-TOKEN");
        assertNotNull(cookie, "XSRF-TOKEN cookie must be set by /api/auth/csrf");
        assertEquals("XSRF-TOKEN", cookie.getName());
        return cookie;
    }
}
