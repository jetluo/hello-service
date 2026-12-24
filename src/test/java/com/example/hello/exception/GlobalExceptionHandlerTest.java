package com.example.hello.exception;

import com.example.hello.common.ErrorCode;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GlobalExceptionHandlerTest {

    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new ProbeController())
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();

    @Test
    void businessExceptionReturnsProblemJson() throws Exception {
        mockMvc.perform(get("/infra/business"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.type").value("urn:problem:hello-service:invalid-parameter"))
                .andExpect(jsonPath("$.title").value("Invalid Request Parameter"))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.detail").value("bad input"))
                .andExpect(jsonPath("$.instance").value("/infra/business"))
                .andExpect(jsonPath("$.requestId").isNotEmpty())
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }

    @Test
    void unexpectedExceptionDoesNotLeakStackTrace() throws Exception {
        mockMvc.perform(get("/infra/unexpected"))
                .andExpect(status().isInternalServerError())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.type").value("urn:problem:hello-service:internal-server-error"))
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.detail").value("An unexpected error occurred"))
                .andExpect(jsonPath("$.detail", not(containsString("ProbeController"))));
    }

    @Test
    void errorCodeUrisMatchSpec() {
        org.junit.jupiter.api.Assertions.assertEquals(401, ErrorCode.UNAUTHORIZED.getStatus());
        org.junit.jupiter.api.Assertions.assertEquals("urn:problem:hello-service:unauthorized", ErrorCode.UNAUTHORIZED.getType());
    }

    @RestController
    static class ProbeController {
        @GetMapping("/infra/business")
        public void business() {
            throw new BusinessException(ErrorCode.INVALID_PARAMETER, "bad input");
        }

        @GetMapping("/infra/unexpected")
        public void unexpected() {
            throw new IllegalStateException("secret internal detail from ProbeController");
        }
    }
}
