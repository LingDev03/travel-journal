package com.traveljournal.config;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

class ApiExceptionHandlerTest {
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new ErrorController())
                .setControllerAdvice(new ApiExceptionHandler())
                .addFilters(new ApiRequestIdFilter())
                .build();
    }

    @Test
    void statusErrorsUseTheSharedErrorContractAndRequestId() throws Exception {
        mvc.perform(get("/missing").header("X-Request-Id", "phase1-check-17"))
                .andExpect(status().isNotFound())
                .andExpect(header().string("X-Request-Id", "phase1-check-17"))
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Resource not found"))
                .andExpect(jsonPath("$.requestId").value("phase1-check-17"))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }

    @Test
    void validationErrorsIncludeFieldDetails() throws Exception {
        mvc.perform(post("/validation").contentType("application/json").content("{\"name\":\" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.details[0].field").value("name"))
                .andExpect(jsonPath("$.requestId").isNotEmpty());
    }

    @Test
    void unexpectedErrorsDoNotExposeInternalMessages() throws Exception {
        mvc.perform(get("/unexpected"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.message").value("An unexpected error occurred"));
    }

    @RestController
    static class ErrorController {
        record SampleRequest(@NotBlank String name) {}

        @GetMapping("/missing") String missing() {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Resource not found");
        }

        @GetMapping("/unexpected") String unexpected() {
            throw new IllegalStateException("private implementation detail");
        }

        @PostMapping("/validation") String validation(@Valid @RequestBody SampleRequest request) {
            return request.name();
        }
    }
}
