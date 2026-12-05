package com.agroconecta.estudent.application.services.impl;

import com.agroconecta.estudent.application.dto.response.BootstrapResponse;
import com.agroconecta.estudent.infrastructure.adapter.out.Entity.*;
import com.agroconecta.estudent.infrastructure.adapter.out.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BootstrapServiceBuyerIsolationTest {

    @Mock private ParPaisRepository parPaisRepository;
    @Mock private ParCategoriaProductoRepository parCategoriaProductoRepository;
    @Mock private CentroAcopioRepository centroAcopioRepository;
    @Mock private ProductorRepository productorRepository;
    @Mock private CompradorRepository compradorRepository;
    @Mock private ProductoRepository productoRepository;
    @Mock private InventarioRepository inventarioRepository;
    @Mock private LoteRepository loteRepository;
    @Mock private PedidoRepository pedidoRepository;
    @Mock private DetallePedidoRepository detallePedidoRepository;
    @Mock private HistorialEstadoPedidoRepository historialEstadoPedidoRepository;
    @Mock private ResenaLoteRepository resenaLoteRepository;
    @Mock private SensorIOTRepository sensorIOTRepository;
    @Mock private LecturaSensorRepository lecturaSensorRepository;
    @Mock private UsuarioRepository usuarioRepository;

    private BootstrapServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new BootstrapServiceImpl(
                parPaisRepository,
                parCategoriaProductoRepository,
                centroAcopioRepository,
                productorRepository,
                compradorRepository,
                productoRepository,
                inventarioRepository,
                loteRepository,
                pedidoRepository,
                detallePedidoRepository,
                historialEstadoPedidoRepository,
                resenaLoteRepository,
                sensorIOTRepository,
                lecturaSensorRepository,
                usuarioRepository
        );
    }

    @Test
    void obtenerSnapshot_compradorSoloRecibeSusPedidosYResenasYSinLotes() {
        CompradorEntity propio = comprador(1L);
        CompradorEntity ajeno = comprador(2L);
        UsuarioEntity usuario = new UsuarioEntity();
        usuario.setUsername("comprador");
        usuario.setComprador(propio);

        PedidoEntity pedidoPropio = new PedidoEntity();
        pedidoPropio.setIdPedido(10L);
        pedidoPropio.setComprador(propio);
        PedidoEntity pedidoAjeno = new PedidoEntity();
        pedidoAjeno.setIdPedido(20L);
        pedidoAjeno.setComprador(ajeno);

        ResenaLoteEntity resenaPropia = new ResenaLoteEntity();
        resenaPropia.setIdResena(100L);
        resenaPropia.setComprador(propio);
        ResenaLoteEntity resenaAjena = new ResenaLoteEntity();
        resenaAjena.setIdResena(200L);
        resenaAjena.setComprador(ajeno);

        when(compradorRepository.findAllConRelaciones()).thenReturn(List.of(propio, ajeno));
        when(pedidoRepository.findAllConRelaciones()).thenReturn(List.of(pedidoPropio, pedidoAjeno));
        when(resenaLoteRepository.findAllConRelaciones()).thenReturn(List.of(resenaPropia, resenaAjena));
        when(usuarioRepository.findByUsernameWithComprador("comprador")).thenReturn(Optional.of(usuario));

        var authentication = new UsernamePasswordAuthenticationToken(
                "comprador", null, List.of(new SimpleGrantedAuthority("COMPRADOR")));

        BootstrapResponse response = service.obtenerSnapshot(authentication);

        assertEquals(List.of(1L), response.compradores().stream()
                .map(BootstrapResponse.CompradorBootstrapDto::id_comprador).toList());
        assertEquals(List.of(10L), response.pedidos().stream()
                .map(BootstrapResponse.PedidoBootstrapDto::id_pedido).toList());
        assertEquals(List.of(100L), response.resenas().stream()
                .map(BootstrapResponse.ResenaBootstrapDto::id_resena).toList());
        assertTrue(response.productores().isEmpty());
        assertTrue(response.inventario().isEmpty());
        assertTrue(response.lotes().isEmpty());
        assertTrue(response.sensores().isEmpty());
        assertTrue(response.usuarios().isEmpty());
    }

    @Test
    void obtenerSnapshotDevuelveNombresDeRolCanonicosSinCambiarLosAlmacenados() {
        List<UsuarioEntity> usuarios = List.of(
                usuario("administrador", "ADMINISTRADOR", "Administrador"),
                usuario("operador", "OPERADOR", "Operador de acopio"),
                usuario("comprador", "COMPRADOR", "Comprador"),
                usuario("analista", "ANALISTA", "Analista")
        );
        when(usuarioRepository.findAllConRol()).thenReturn(usuarios);
        var authentication = new UsernamePasswordAuthenticationToken(
                "analista", null, List.of(new SimpleGrantedAuthority("ANALISTA")));

        BootstrapResponse response = service.obtenerSnapshot(authentication);

        assertEquals(List.of("Administrador", "Operador", "Comprador", "Analista"),
                response.usuarios().stream().map(BootstrapResponse.UsuarioBootstrapDto::rol).toList());
        assertEquals("Operador de acopio", usuarios.get(1).getRol().getNombre());
    }

    private CompradorEntity comprador(Long id) {
        CompradorEntity comprador = new CompradorEntity();
        comprador.setIdComprador(id);
        comprador.setNombreRazonSocial("Comprador " + id);
        comprador.setActivo(true);
        return comprador;
    }

    private UsuarioEntity usuario(String username, String roleCode, String storedRoleName) {
        ParRolEntity role = new ParRolEntity();
        role.setCodigo(roleCode);
        role.setNombre(storedRoleName);
        UsuarioEntity usuario = new UsuarioEntity();
        usuario.setUsername(username);
        usuario.setActivo(true);
        usuario.setRol(role);
        return usuario;
    }
}
