package com.agroconecta.estudent.application.services.impl;

import com.agroconecta.estudent.application.dto.response.InventarioResponse;
import com.agroconecta.estudent.application.services.AuthenticatedBuyerService;
import com.agroconecta.estudent.infrastructure.adapter.out.Entity.InventarioEntity;
import com.agroconecta.estudent.infrastructure.adapter.out.mapper.InventarioMapper;
import com.agroconecta.estudent.infrastructure.adapter.out.repository.CentroAcopioRepository;
import com.agroconecta.estudent.infrastructure.adapter.out.repository.InventarioRepository;
import com.agroconecta.estudent.infrastructure.adapter.out.repository.ProductoRepository;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InventarioServiceBuyerVisibilityTest {

    @Mock private InventarioRepository inventarioRepository;
    @Mock private CentroAcopioRepository centroAcopioRepository;
    @Mock private ProductoRepository productoRepository;
    @Mock private InventarioMapper inventarioMapper;
    @Mock private AuthenticatedBuyerService authenticatedBuyerService;

    @InjectMocks private InventarioServiceImpl service;

    @Test
    void buyerListingUsesInventoryForActiveLotsAndCenters() {
        InventarioEntity inventory = new InventarioEntity();
        InventarioResponse response = new InventarioResponse(
                1L, 2L, "Centro", 3L, "Producto",
                BigDecimal.TEN, BigDecimal.ONE, false);
        when(authenticatedBuyerService.isComprador()).thenReturn(true);
        when(inventarioRepository.findAllParaComprador()).thenReturn(List.of(inventory));
        when(inventarioMapper.toResponse(inventory)).thenReturn(response);

        assertEquals(List.of(response), service.listar());
        verify(inventarioRepository).findAllParaComprador();
    }

    @Test
    void buyerCannotReadInventoryWithoutAnActiveLot() {
        when(authenticatedBuyerService.isComprador()).thenReturn(true);
        when(inventarioRepository.findParaCompradorById(7L)).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class, () -> service.buscarPorId(7L));
    }
}
