package com.agroconecta.estudent.application.dto.request;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record AjusteStockRequest(
        @NotNull(message = "El stock nuevo es requerido")
        @PositiveOrZero(message = "El stock nuevo debe ser mayor o igual a cero")
        @Digits(integer = 12, fraction = 2,
                message = "El stock nuevo admite hasta 12 enteros y 2 decimales")
        BigDecimal stockNuevo,

        String tipoMovimiento,

        @Size(max = 300, message = "La observación admite máximo 300 caracteres")
        String observacion
) {}
