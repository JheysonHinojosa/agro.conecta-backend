package com.agroconecta.estudent.config;

import com.agroconecta.estudent.application.exception.FieldValidationException;
import com.agroconecta.estudent.application.exception.UnsupportedRoleException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class GlobalExceptionHandlerTest {

    private GlobalExceptionHandler handler;

    @BeforeEach
    void setUp() {
        handler = new GlobalExceptionHandler();
    }

    @Test
    @DisplayName("NoResourceFoundException devuelve HTTP 404 con mensaje comprensible y formato estándar")
    void noResourceFoundException_devuelve404() {
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/pedidos");
        NoResourceFoundException ex = new NoResourceFoundException(HttpMethod.GET, "api/pedidos", "Recurso no encontrado");

        ResponseEntity<Map<String, Object>> response = handler.notFound(ex, req);

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        Map<String, Object> body = response.getBody();
        assertNotNull(body);
        assertEquals(404, body.get("status"));
        assertEquals("Not Found", body.get("error"));
        assertEquals("El recurso solicitado no fue encontrado.", body.get("message"));
        assertEquals("/api/pedidos", body.get("path"));
        assertNotNull(body.get("timestamp"));
    }

    @Test
    @DisplayName("AuthenticationException devuelve HTTP 401 con formato estándar")
    void authenticationException_devuelve401() {
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/privado");
        BadCredentialsException ex = new BadCredentialsException("Credenciales inválidas");

        ResponseEntity<Map<String, Object>> response = handler.unauthorized(ex, req);

        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
        Map<String, Object> body = response.getBody();
        assertNotNull(body);
        assertEquals(401, body.get("status"));
        assertEquals("Unauthorized", body.get("error"));
        assertEquals("Credenciales inválidas", body.get("message"));
        assertEquals("/api/privado", body.get("path"));
    }

    @Test
    @DisplayName("AccessDeniedException devuelve HTTP 403 con formato estándar")
    void accessDeniedException_devuelve403() {
        MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/usuario");
        AccessDeniedException ex = new AccessDeniedException("Acceso denegado");

        ResponseEntity<Map<String, Object>> response = handler.forbidden(ex, req);

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        Map<String, Object> body = response.getBody();
        assertNotNull(body);
        assertEquals(403, body.get("status"));
        assertEquals("Forbidden", body.get("error"));
        assertEquals("No tienes permiso para esta operación.", body.get("message"));
        assertEquals("/api/usuario", body.get("path"));
    }

    @Test
    @DisplayName("Código de rol no soportado devuelve HTTP 403 con mensaje claro")
    void unsupportedRoleException_devuelve403ConMensajeEspecifico() {
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/auth/me");
        UnsupportedRoleException ex = new UnsupportedRoleException("SUPERVISOR");

        ResponseEntity<Map<String, Object>> response = handler.forbidden(ex, req);

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        assertEquals(ex.getMessage(), response.getBody().get("message"));
        assertEquals("/api/auth/me", response.getBody().get("path"));
    }

    @Test
    @DisplayName("Error de vínculo de comprador devuelve 400 asociado al campo idComprador")
    void fieldValidationException_devuelveErroresPorCampo() {
        MockHttpServletRequest req = new MockHttpServletRequest("PUT", "/api/usuario/2");
        FieldValidationException ex = new FieldValidationException(
                "idComprador", "El rol COMPRADOR requiere un idComprador");

        ResponseEntity<Map<String, Object>> response = handler.fieldValidation(ex, req);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals(Map.of("idComprador", "El rol COMPRADOR requiere un idComprador"),
                response.getBody().get("errors"));
    }
}
