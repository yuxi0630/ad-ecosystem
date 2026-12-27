package com.socialmedia.controller;
import com.socialmedia.dto.RegistrationContact;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class RegistrationAuthorizationTest {
    @Test void authorizationMustBeCheckedToRegister() {
        var contact=new RegistrationContact("email","member@example.com");
        try(var factory=Validation.buildDefaultValidatorFactory()) {
            var validator=factory.getValidator();
            assertTrue(validator.validate(new com.socialmedia.dto.SocialInput.Registration("member_test","password123","昵称",contact,true)).isEmpty());
            assertTrue(validator.validate(new com.socialmedia.dto.SocialInput.Registration("member_test","password123","昵称",contact,false)).stream()
                .anyMatch(error->error.getPropertyPath().toString().equals("advertisingAuthorized")));
        }
    }
}
