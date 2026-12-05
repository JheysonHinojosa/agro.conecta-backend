package com.agroconecta.estudent.application.exception;

import org.springframework.security.access.AccessDeniedException;

public class UnsupportedRoleException extends AccessDeniedException {

    public UnsupportedRoleException(String code) {
        super("Código de rol no autorizado: \"" + (code == null || code.isBlank() ? "(vacío)" : code)
                + "\". Roles permitidos: ADMINISTRADOR, OPERADOR, COMPRADOR y ANALISTA.");
    }
}
