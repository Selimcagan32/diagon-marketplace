package com.selimcagan.diagon.catalog;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/**
 * Admin'in kategori ekleme ve güncelleme isteği. parentId boşsa kök kategori olur.
 */
public record CategoryRequest(
        UUID parentId,

        @NotBlank(message = "Kategori adı boş olamaz")
        @Size(max = 100, message = "Kategori adı en fazla 100 karakter olabilir")
        String name,

        @NotBlank(message = "Slug boş olamaz")
        @Size(max = 120, message = "Slug en fazla 120 karakter olabilir")
        @Pattern(regexp = "^[a-z0-9]+(-[a-z0-9]+)*$",
                message = "Slug sadece küçük harf, rakam ve tire içerebilir")
        String slug,

        @Min(value = 0, message = "Sıra negatif olamaz")
        int sortOrder
) {
}
