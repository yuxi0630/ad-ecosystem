package com.ecommerce.controller;
import com.ecommerce.dto.RegistrationContact;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class RegistrationAuthorizationTest {
    @Test void authorizationMustBeCheckedToRegister() {
        var contact=new RegistrationContact("email","member@example.com");
        try(var factory=Validation.buildDefaultValidatorFactory()) {
            var validator=factory.getValidator();
            assertTrue(validator.validate(new com.ecommerce.dto.ShopRequests.Registration("member_test","password123",contact,true)).isEmpty());
            assertTrue(validator.validate(new com.ecommerce.dto.ShopRequests.Registration("member_test","password123",contact,false)).stream()
                .anyMatch(error->error.getPropertyPath().toString().equals("advertisingAuthorized")));
        }
    }
}
