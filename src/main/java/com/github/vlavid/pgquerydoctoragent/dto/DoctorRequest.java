package com.github.vlavid.pgquerydoctoragent.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Request DTO para el endpoint /doctor con validaciones robustas
 */
public record DoctorRequest(

        @NotBlank(message = "SQL query no puede estar vacío") @Size(min = 10, max = 10000, message = "SQL query debe tener entre 10 y 10000 caracteres") @Pattern(regexp = "^(?i)(SELECT|WITH).*", message = "Solo se permiten queries SELECT o WITH (CTEs)") String sql) {
}
