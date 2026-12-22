package com.selimcagan.diagon.common.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import jakarta.validation.ReportAsSingleViolation;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Satıcının girdiği görsel adresi: sitedeki bir görselin yolu (/images/...) ya da izin verilen görsel
 * sitelerinden biri. Görsel her ziyaretçinin tarayıcısında açılır; serbest adres kabul edilseydi satıcı
 * kendi sunucusuyla ziyaretçileri izleyebilir ya da onaylı görünen görseli sonradan değiştirebilirdi.
 *
 * İzin verilen siteler frontend/src/utils/imageUrl.js ile aynı olmalıdır. null geçerlidir.
 */
@Documented
@Constraint(validatedBy = {})
@Size(max = 300)
@Pattern(regexp = ImageUrl.REGEXP)
@ReportAsSingleViolation
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.ANNOTATION_TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface ImageUrl {

    /** ".." kabul edilmez; "/images/../api/..." gibi bir yol görsel klasöründen çıkardı. */
    String REGEXP = "^(?!.*\\.\\.)(/images/[A-Za-z0-9._/-]+"
            + "|https://(images\\.unsplash\\.com|upload\\.wikimedia\\.org)/\\S+)$";

    String message() default "Görsel adresi /images/ ile başlamalı ya da images.unsplash.com veya "
            + "upload.wikimedia.org adresi olmalı (en fazla 300 karakter)";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
