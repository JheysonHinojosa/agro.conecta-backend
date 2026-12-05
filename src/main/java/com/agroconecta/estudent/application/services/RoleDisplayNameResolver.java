package com.agroconecta.estudent.application.services;

import com.agroconecta.estudent.application.exception.UnsupportedRoleException;

import java.util.Locale;

public final class RoleDisplayNameResolver {

    private RoleDisplayNameResolver() {}

    public static String fromCode(String code) {
        String normalized = code == null ? "" : code.trim().toUpperCase(Locale.ROOT);
        return switch (normalized) {
            case "ADMINISTRADOR" -> "Administrador";
            case "OPERADOR" -> "Operador";
            case "COMPRADOR" -> "Comprador";
            case "ANALISTA" -> "Analista";
            default -> throw new UnsupportedRoleException(code);
        };
    }
}
