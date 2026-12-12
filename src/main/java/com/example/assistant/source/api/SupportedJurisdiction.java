package com.example.assistant.source.api;

import com.example.assistant.source.domain.Jurisdiction;
import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = SupportedJurisdiction.Validator.class)
public @interface SupportedJurisdiction {
    String message() default "jurisdiction is not supported";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};

    class Validator implements ConstraintValidator<SupportedJurisdiction, String> {
        @Override
        public boolean isValid(String value, ConstraintValidatorContext context) {
            if (value == null || value.isBlank()) {
                return true;
            }
            try {
                Jurisdiction.fromCode(value.trim());
                return true;
            } catch (IllegalArgumentException exception) {
                return false;
            }
        }
    }
}
