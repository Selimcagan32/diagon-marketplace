package com.selimcagan.diagon.catalog;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Ürün ya da varyant özelliğinin değeri: kısa metin, sayı ya da var/yok. Özellikler JSONB sütununda
 * serbestçe durduğu için sınır burada konur; iç içe nesne, liste ve çok uzun metin kabul edilmez.
 */
@Documented
@Constraint(validatedBy = AttributeValue.Validator.class)
@Target(ElementType.TYPE_USE)
@Retention(RetentionPolicy.RUNTIME)
public @interface AttributeValue {

    int MAX_LENGTH = 200;

    String message() default "Özellik değeri en fazla " + MAX_LENGTH + " karakterlik metin, sayı ya da var/yok olabilir";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    class Validator implements ConstraintValidator<AttributeValue, Object> {

        @Override
        public boolean isValid(Object value, ConstraintValidatorContext context) {
            return switch (value) {
                // PostgreSQL JSONB, metin içinde boş karakteri (\u0000) saklayamaz.
                case String text -> text.length() <= MAX_LENGTH && text.indexOf('\0') < 0;
                case Boolean ignored -> true;
                // Long'a sığmayan tam sayılar BigInteger gelir ve reddedilir.
                case Integer ignored -> true;
                case Long ignored -> true;
                case Double number -> Double.isFinite(number);
                case null, default -> false;
            };
        }
    }
}
