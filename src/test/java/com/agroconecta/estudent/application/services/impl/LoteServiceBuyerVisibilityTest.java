package com.agroconecta.estudent.application.services.impl;

import com.agroconecta.estudent.application.dto.response.LoteResponse;
import com.agroconecta.estudent.application.services.AuthenticatedBuyerService;
import com.agroconecta.estudent.infrastructure.adapter.out.Entity.LoteEntity;
import com.agroconecta.estudent.infrastructure.adapter.out.mapper.LoteMapper;
import com.agroconecta.estudent.infrastructure.adapter.out.repository.CentroAcopioRepository;
import com.agroconecta.estudent.infrastructure.adapter.out.repository.LoteRepository;
import com.agroconecta.estudent.infrastructure.adapter.out.repository.ProductoRepository;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LoteServiceBuyerVisibilityTest {

    @Mock private LoteRepository loteRepository;
    @Mock private ProductoRepository productoRepository;
    @Mock private CentroAcopioRepository centroAcopioRepository;
    @Mock private LoteMapper loteMapper;
    @Mock private AuthenticatedBuyerService authenticatedBuyerService;

    @InjectMocks private LoteServiceImpl service;

    @Test
    void buyerListingUsesOnlyActiveLotQuery() {
        LoteEntity activeLot = new LoteEntity();
        LoteResponse response = new LoteResponse(
                1L, "L-1", 10L, "Producto", 20L, "Centro",
                null, null, null, null, null, true);
        when(authenticatedBuyerService.isComprador()).thenReturn(true);
        when(loteRepository.findAllActivosParaComprador()).thenReturn(List.of(activeLot));
        when(loteMapper.toResponse(activeLot)).thenReturn(response);

        assertEquals(List.of(response), service.listar());
        verify(loteRepository).findAllActivosParaComprador();
    }

    @Test
    void buyerCannotReadInactiveLotById() {
        when(authenticatedBuyerService.isComprador()).thenReturn(true);
        when(loteRepository.findActivoParaComprador(2L)).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class, () -> service.buscarPorId(2L));
    }

    @Test
    void nonBuyerListingKeepsExistingAllLotsBehavior() {
        LoteEntity inactiveLot = new LoteEntity();
        LoteResponse response = new LoteResponse(
                2L, "L-2", 10L, "Producto", 20L, "Centro",
                null, null, null, null, null, false);
        when(authenticatedBuyerService.isComprador()).thenReturn(false);
        when(loteRepository.findAllConRelaciones()).thenReturn(List.of(inactiveLot));
        when(loteMapper.toResponse(inactiveLot)).thenReturn(response);

        assertEquals(List.of(response), service.listar());
        verify(loteRepository).findAllConRelaciones();
    }
}
