package com.agroconecta.estudent;

import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = SecurityProbeController.class)
@Import(com.agroconecta.estudent.config.SecurityConfig.class)
class SecurityConfigAuthorizationTest {

    @Autowired private MockMvc mockMvc;

    @Test
    void analystIsReadOnlyAcrossPrimaryResourceRoutes() throws Exception {
        List<String> resources = List.of(
                "usuario", "productor", "comprador", "producto", "inventario", "lote",
                "pedido", "pedido-operacion", "detalle-pedido", "historial-estado-pedido",
                "resena-lote", "centro-acopio", "sensor-iot", "lectura-sensor",
                "movimiento-inventario", "alerta"
        );
        List<HttpMethod> methods = List.of(
                HttpMethod.POST, HttpMethod.PUT, HttpMethod.PATCH, HttpMethod.DELETE);

        for (String resource : resources) {
            for (HttpMethod method : methods) {
                String path = "/api/" + resource
                        + (method == HttpMethod.POST ? "" : "/1");
                mockMvc.perform(request(method, path)
                                .with(user("analista").authorities(
                                        () -> "ANALISTA", () -> "ROLE_ANALISTA"))
                                .sessionAttr("CSRF_TOKEN", "test-token")
                                .header("X-CSRF-Token", "test-token")
                                .contentType("application/json")
                                .content("{}"))
                        .andExpect(status().isForbidden());
            }
        }

        for (String authority : List.of("ANALISTA", "ROLE_ANALISTA", "COMPRADOR", "ROLE_COMPRADOR")) {
            mockMvc.perform(request(HttpMethod.PATCH, "/api/inventario/1/stock")
                            .with(user("read-only").authorities(() -> authority))
                            .sessionAttr("CSRF_TOKEN", "test-token")
                            .header("X-CSRF-Token", "test-token")
                            .contentType("application/json")
                            .content("{\"stockNuevo\":1}"))
                    .andExpect(status().isForbidden());
        }

        mockMvc.perform(request(HttpMethod.POST, "/api/auth/login")
                        .with(user("analista").authorities(
                                () -> "ANALISTA", () -> "ROLE_ANALISTA"))
                        .sessionAttr("CSRF_TOKEN", "test-token")
                        .header("X-CSRF-Token", "test-token")
                        .contentType("application/json")
                        .content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void stockAdjustmentIsAllowedOnlyForAdministratorAndOperatorAndRequiresCsrf() throws Exception {
        for (String authority : List.of("ADMINISTRADOR", "ROLE_ADMINISTRADOR", "OPERADOR", "ROLE_OPERADOR")) {
            mockMvc.perform(request(HttpMethod.PATCH, "/api/inventario/1/stock")
                            .with(user("writer").authorities(() -> authority))
                            .sessionAttr("CSRF_TOKEN", "test-token")
                            .header("X-CSRF-Token", "test-token")
                            .contentType("application/json")
                            .content("{\"stockNuevo\":1}"))
                    .andExpect(status().isOk());
        }

        mockMvc.perform(request(HttpMethod.PATCH, "/api/inventario/1/stock")
                        .with(user("operador").authorities(() -> "OPERADOR"))
                        .contentType("application/json")
                        .content("{\"stockNuevo\":1}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void operadorIsForbiddenFromUserManagement() throws Exception {
        mockMvc.perform(request(HttpMethod.GET, "/api/usuario")
                        .with(user("operador").authorities(
                                () -> "OPERADOR", () -> "ROLE_OPERADOR")))
                .andExpect(status().isForbidden());

        mockMvc.perform(request(HttpMethod.GET, "/api/productor")
                        .with(user("operador").authorities(
                                () -> "OPERADOR", () -> "ROLE_OPERADOR")))
                .andExpect(status().isOk());
    }

    @Test
    void administradorRetainsUserManagementAccess() throws Exception {
        mockMvc.perform(request(HttpMethod.GET, "/api/usuario")
                        .with(user("admin").authorities(
                                () -> "ADMINISTRADOR", () -> "ROLE_ADMINISTRADOR")))
                .andExpect(status().isOk());
    }

    @Test
    void compradorCannotReadForbiddenResources() throws Exception {
        List<String> paths = List.of(
                "/api/usuario", "/api/productor", "/api/sensor-iot",
                "/api/reportes/pedidos.pdf"
        );

        for (String path : paths) {
            mockMvc.perform(request(HttpMethod.GET, path)
                            .with(user("comprador").authorities(
                                    () -> "COMPRADOR", () -> "ROLE_COMPRADOR")))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void analystCanReadApiExceptUsersAndLogoutIsAllowed() throws Exception {
        mockMvc.perform(request(HttpMethod.GET, "/api/bootstrap")
                        .with(user("analista").authorities(
                                () -> "ANALISTA", () -> "ROLE_ANALISTA")))
                .andExpect(status().isOk());

        for (String path : List.of(
                "/api/producto", "/api/inventario", "/api/lote", "/api/sensor-iot",
                "/api/reportes/pedidos.pdf"
        )) {
            mockMvc.perform(request(HttpMethod.GET, path)
                            .with(user("analista").authorities(
                                    () -> "ANALISTA", () -> "ROLE_ANALISTA")))
                    .andExpect(status().isOk());
        }

        mockMvc.perform(request(HttpMethod.GET, "/api/usuario")
                        .with(user("analista").authorities(
                                () -> "ANALISTA", () -> "ROLE_ANALISTA")))
                .andExpect(status().isForbidden());

        mockMvc.perform(request(HttpMethod.POST, "/api/auth/logout")
                        .with(user("analista").authorities(
                                () -> "ANALISTA", () -> "ROLE_ANALISTA"))
                        .sessionAttr("CSRF_TOKEN", "test-token")
                        .header("X-CSRF-Token", "test-token"))
                .andExpect(status().isNoContent());
    }

    @Test
    void compradorCanReadCatalogAndPostOnlyAllowedOperations() throws Exception {
        mockMvc.perform(request(HttpMethod.GET, "/api/producto")
                        .with(user("comprador").authorities(
                                () -> "COMPRADOR", () -> "ROLE_COMPRADOR")))
                .andExpect(status().isOk());

        for (String path : List.of("/api/lote", "/api/inventario", "/api/par-categoria-producto")) {
            mockMvc.perform(request(HttpMethod.GET, path)
                            .with(user("comprador").authorities(
                                    () -> "COMPRADOR", () -> "ROLE_COMPRADOR")))
                    .andExpect(status().isOk());
        }

        for (String path : List.of(
                "/api/bootstrap", "/api/pedido", "/api/pedido-operacion",
                "/api/detalle-pedido", "/api/historial-estado-pedido", "/api/resena-lote"
        )) {
            mockMvc.perform(request(HttpMethod.GET, path)
                            .with(user("comprador").authorities(
                                    () -> "COMPRADOR", () -> "ROLE_COMPRADOR")))
                    .andExpect(status().isOk());
        }

        for (String path : List.of("/api/pedido-operacion", "/api/resena-lote")) {
            mockMvc.perform(request(HttpMethod.POST, path)
                            .with(user("comprador").authorities(
                                    () -> "COMPRADOR", () -> "ROLE_COMPRADOR"))
                            .sessionAttr("CSRF_TOKEN", "test-token")
                            .header("X-CSRF-Token", "test-token")
                            .contentType("application/json")
                            .content("{}"))
                    .andExpect(status().isOk());
        }
    }

}
