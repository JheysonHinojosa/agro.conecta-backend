package com.agroconecta.estudent.infrastructure.adapter.in.web;

import com.agroconecta.estudent.application.dto.request.AjusteStockRequest;
import com.agroconecta.estudent.application.dto.response.InventarioResponse;
import com.agroconecta.estudent.application.services.InventarioService;
import com.agroconecta.estudent.config.GlobalExceptionHandler;
import com.agroconecta.estudent.config.SecurityConfig;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = InventarioExtensionController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class InventarioStockControllerTest {

    @Autowired private MockMvc mockMvc;
    @MockitoBean private InventarioService inventarioService;

    @Test
    void patchStock_devuelveInventarioActualizado() throws Exception {
        when(inventarioService.ajustarStock(eq(7L), any(AjusteStockRequest.class)))
                .thenReturn(new InventarioResponse(
                        7L, 2L, "Centro", 3L, "Producto",
                        new BigDecimal("12.00"), new BigDecimal("8.00"), false));

        mockMvc.perform(patch("/api/inventario/7/stock")
                        .with(user("operador").authorities(() -> "OPERADOR"))
                        .sessionAttr("CSRF_TOKEN", "csrf-test")
                        .header("X-CSRF-Token", "csrf-test")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"stockNuevo":12.00,"observacion":"Recepción"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stockActual").value(12.00))
                .andExpect(jsonPath("$.bajoMinimo").value(false));
    }

    @Test
    void patchStock_stockNuevoRequeridoDevuelveErrorPorCampo() throws Exception {
        mockMvc.perform(patch("/api/inventario/7/stock")
                        .with(user("operador").authorities(() -> "OPERADOR"))
                        .sessionAttr("CSRF_TOKEN", "csrf-test")
                        .header("X-CSRF-Token", "csrf-test")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tipoMovimiento":"ENTRADA_ACOPIO"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.stockNuevo").exists());
    }

    @Test
    void patchStock_inventarioInexistenteDevuelve404() throws Exception {
        when(inventarioService.ajustarStock(eq(7L), any(AjusteStockRequest.class)))
                .thenThrow(new EntityNotFoundException("Inventario no encontrado"));

        mockMvc.perform(patch("/api/inventario/7/stock")
                        .with(user("administrador").authorities(() -> "ADMINISTRADOR"))
                        .sessionAttr("CSRF_TOKEN", "csrf-test")
                        .header("X-CSRF-Token", "csrf-test")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"stockNuevo":12.00}
                                """))
                .andExpect(status().isNotFound());
    }
}
