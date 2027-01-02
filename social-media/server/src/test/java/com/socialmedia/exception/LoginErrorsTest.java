package com.socialmedia.exception;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.web.bind.annotation.*;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class LoginErrorsTest {
    @RestController
    static class Login {
        @PostMapping("/login/{failure}")
        void login(@PathVariable String failure) {
            switch (failure) {
                case "missing" -> throw new UsernameNotFoundException("internal account lookup");
                case "disabled" -> throw new DisabledException("internal disabled state");
                default -> throw new BadCredentialsException("internal password check");
            }
        }
    }
    @Test void invalidUsernameAndPasswordHaveTheSameMessageAndOnlyDisabledAccountsShowDisabled() throws Exception {
        var mvc = standaloneSetup(new Login()).setControllerAdvice(new ApiErrors()).build();
        for (String failure : new String[]{"missing", "password"})
            mvc.perform(post("/login/" + failure)).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("用户名或密码错误"));
        mvc.perform(post("/login/disabled")).andExpect(status().isForbidden())
            .andExpect(jsonPath("$.message").value("账号已停用"));
    }
}