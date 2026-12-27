package com.ecommerce.controller;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SubmissionControllerTest {
    @Test void legacyAdvertisingEndpointsReturnGone() throws Exception {
        var mvc = MockMvcBuilders.standaloneSetup(new SubmissionController()).build();
        mvc.perform(get("/api/submissions")).andExpect(status().isGone());
        mvc.perform(post("/api/submissions")).andExpect(status().isGone());
        mvc.perform(post("/api/submissions/00000000-0000-0000-0000-000000000042/withdraw"))
            .andExpect(status().isGone());
    }
}
