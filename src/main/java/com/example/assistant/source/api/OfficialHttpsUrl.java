package com.example.assistant.source.api;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = OfficialHttpsUrlValidator.class)
public @interface OfficialHttpsUrl {
    String message() default "officialUrl must be an absolute HTTPS URL without embedded credentials";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
