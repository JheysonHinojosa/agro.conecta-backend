package com.agroconecta.estudent.application.services.impl;

import com.agroconecta.estudent.infrastructure.adapter.out.Entity.CompradorEntity;
import com.agroconecta.estudent.infrastructure.adapter.out.Entity.PedidoEntity;
import com.agroconecta.estudent.infrastructure.adapter.out.mapper.PedidoMapper;
import com.agroconecta.estudent.infrastructure.adapter.out.repository.*;
import com.agroconecta.estudent.application.services.AuthenticatedBuyerService;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PedidoServiceIsolationTest {

    @Mock private PedidoRepository pedidoRepository;
    @Mock private CompradorRepository compradorRepository;
    @Mock private CentroAcopioRepository centroAcopioRepository;
    @Mock private ParMonedaRepository monedaRepository;
    @Mock private ParEstadoPedidoRepository estadoPedidoRepository;
    @Mock private HistorialEstadoPedidoRepository historialRepository;
    @Mock private DetallePedidoRepository detallePedidoRepository;
    @Mock private PedidoMapper pedidoMapper;
    @Mock private AuthenticatedBuyerService authenticatedBuyerService;

    private PedidoServiceImpl service;
    private PedidoEntity pedidoPropio;
    private PedidoEntity pedidoAjeno;

    @BeforeEach
    void setUp() {
        service = new PedidoServiceImpl(
                pedidoRepository,
                compradorRepository,
                centroAcopioRepository,
                monedaRepository,
                estadoPedidoRepository,
                historialRepository,
                detallePedidoRepository,
                pedidoMapper,
                authenticatedBuyerService
        );
        CompradorEntity compradorPropio = new CompradorEntity();
        compradorPropio.setIdComprador(1L);
        CompradorEntity otroComprador = new CompradorEntity();
        otroComprador.setIdComprador(2L);

        pedidoPropio = new PedidoEntity();
        pedidoPropio.setIdPedido(10L);
        pedidoPropio.setComprador(compradorPropio);
        pedidoAjeno = new PedidoEntity();
        pedidoAjeno.setIdPedido(20L);
        pedidoAjeno.setComprador(otroComprador);

        when(authenticatedBuyerService.isComprador()).thenReturn(true);
        when(authenticatedBuyerService.getIdComprador()).thenReturn(1L);
    }

    @Test
    void listar_devuelveSoloPedidosDelCompradorAutenticado() {
        when(pedidoRepository.findAllConRelaciones()).thenReturn(List.of(pedidoPropio, pedidoAjeno));

        assertEquals(1, service.listar().size());

        verify(pedidoMapper).toResponse(pedidoPropio);
        verify(pedidoMapper, never()).toResponse(pedidoAjeno);
    }

    @Test
    void buscarPorId_pedidoAjenoRespondeComoNoEncontrado() {
        when(pedidoRepository.findById(20L)).thenReturn(Optional.of(pedidoAjeno));

        assertThrows(EntityNotFoundException.class, () -> service.buscarPorId(20L));

        verifyNoInteractions(pedidoMapper);
    }
}
