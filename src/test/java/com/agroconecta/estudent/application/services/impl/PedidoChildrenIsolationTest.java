package com.agroconecta.estudent.application.services.impl;

import com.agroconecta.estudent.application.services.AuthenticatedBuyerService;
import com.agroconecta.estudent.application.services.PedidoService;
import com.agroconecta.estudent.infrastructure.adapter.out.Entity.*;
import com.agroconecta.estudent.infrastructure.adapter.out.mapper.DetallePedidoMapper;
import com.agroconecta.estudent.infrastructure.adapter.out.mapper.HistorialEstadoPedidoMapper;
import com.agroconecta.estudent.infrastructure.adapter.out.repository.*;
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
class PedidoChildrenIsolationTest {

    @Mock private DetallePedidoRepository detalleRepository;
    @Mock private PedidoRepository pedidoRepository;
    @Mock private ProductoRepository productoRepository;
    @Mock private LoteRepository loteRepository;
    @Mock private DetallePedidoMapper detalleMapper;
    @Mock private PedidoService pedidoService;
    @Mock private HistorialEstadoPedidoRepository historialRepository;
    @Mock private ParEstadoPedidoRepository estadoRepository;
    @Mock private HistorialEstadoPedidoMapper historialMapper;
    @Mock private AuthenticatedBuyerService authenticatedBuyerService;

    private DetallePedidoServiceImpl detalleService;
    private HistorialEstadoPedidoServiceImpl historialService;
    private PedidoEntity pedidoPropio;
    private PedidoEntity pedidoAjeno;

    @BeforeEach
    void setUp() {
        detalleService = new DetallePedidoServiceImpl(
                detalleRepository, pedidoRepository, productoRepository, loteRepository,
                detalleMapper, pedidoService, authenticatedBuyerService);
        historialService = new HistorialEstadoPedidoServiceImpl(
                historialRepository, pedidoRepository, estadoRepository, historialMapper,
                authenticatedBuyerService);

        CompradorEntity propio = new CompradorEntity();
        propio.setIdComprador(1L);
        CompradorEntity ajeno = new CompradorEntity();
        ajeno.setIdComprador(2L);
        pedidoPropio = new PedidoEntity();
        pedidoPropio.setIdPedido(10L);
        pedidoPropio.setComprador(propio);
        pedidoAjeno = new PedidoEntity();
        pedidoAjeno.setIdPedido(20L);
        pedidoAjeno.setComprador(ajeno);

        when(authenticatedBuyerService.isComprador()).thenReturn(true);
        when(authenticatedBuyerService.getIdComprador()).thenReturn(1L);
    }

    @Test
    void detallePedido_filtraColeccionYOcultaDetalleAjeno() {
        DetallePedidoEntity propio = new DetallePedidoEntity();
        propio.setPedido(pedidoPropio);
        DetallePedidoEntity ajeno = new DetallePedidoEntity();
        ajeno.setPedido(pedidoAjeno);
        when(detalleRepository.findAllConRelaciones()).thenReturn(List.of(propio, ajeno));
        when(detalleRepository.findById(2L)).thenReturn(Optional.of(ajeno));

        assertEquals(1, detalleService.listar().size());
        assertThrows(EntityNotFoundException.class, () -> detalleService.buscarPorId(2L));

        verify(detalleMapper).toResponse(propio);
        verify(detalleMapper, never()).toResponse(ajeno);
    }

    @Test
    void historialPedido_filtraColeccionYOcultaHistorialAjeno() {
        HistorialEstadoPedidoEntity propio = new HistorialEstadoPedidoEntity();
        propio.setPedido(pedidoPropio);
        HistorialEstadoPedidoEntity ajeno = new HistorialEstadoPedidoEntity();
        ajeno.setPedido(pedidoAjeno);
        when(historialRepository.findAllConRelaciones()).thenReturn(List.of(propio, ajeno));
        when(historialRepository.findById(2L)).thenReturn(Optional.of(ajeno));

        assertEquals(1, historialService.listar().size());
        assertThrows(EntityNotFoundException.class, () -> historialService.buscarPorId(2L));

        verify(historialMapper).toResponse(propio);
        verify(historialMapper, never()).toResponse(ajeno);
    }
}
