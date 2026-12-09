package com.agroconecta.estudent.application.services.impl;

import com.agroconecta.estudent.application.dto.request.AjusteStockRequest;
import com.agroconecta.estudent.application.dto.response.InventarioResponse;
import com.agroconecta.estudent.application.exception.FieldValidationException;
import com.agroconecta.estudent.application.services.AuthenticatedBuyerService;
import com.agroconecta.estudent.application.services.InventarioService;
import com.agroconecta.estudent.infrastructure.adapter.out.Entity.CentroAcopioEntity;
import com.agroconecta.estudent.infrastructure.adapter.out.Entity.InventarioEntity;
import com.agroconecta.estudent.infrastructure.adapter.out.Entity.MovimientoInventarioEntity;
import com.agroconecta.estudent.infrastructure.adapter.out.Entity.ParTipoMovimientoEntity;
import com.agroconecta.estudent.infrastructure.adapter.out.Entity.ProductoEntity;
import com.agroconecta.estudent.infrastructure.adapter.out.mapper.InventarioMapperImpl;
import com.agroconecta.estudent.infrastructure.adapter.out.mapper.MovimientoInventarioMapperImpl;
import com.agroconecta.estudent.infrastructure.adapter.out.repository.CentroAcopioRepository;
import com.agroconecta.estudent.infrastructure.adapter.out.repository.InventarioRepository;
import com.agroconecta.estudent.infrastructure.adapter.out.repository.MovimientoInventarioRepository;
import com.agroconecta.estudent.infrastructure.adapter.out.repository.ParTipoMovimientoRepository;
import com.agroconecta.estudent.infrastructure.adapter.out.repository.ProductoRepository;
import com.agroconecta.estudent.config.JpaAuditConfig;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.transaction.TestTransaction;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:inventario-ajuste;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false"
})
@Import({
        InventarioServiceImpl.class,
        MovimientoInventarioServiceImpl.class,
        AuthenticatedBuyerService.class,
        InventarioMapperImpl.class,
        MovimientoInventarioMapperImpl.class,
        JpaAuditConfig.class
})
class InventarioStockAdjustmentServiceTest {

    @Autowired private InventarioService service;
    @Autowired private InventarioRepository inventarioRepository;
    @Autowired private CentroAcopioRepository centroAcopioRepository;
    @Autowired private ProductoRepository productoRepository;
    @Autowired private ParTipoMovimientoRepository tipoMovimientoRepository;
    @Autowired private MovimientoInventarioRepository movimientoRepository;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private PlatformTransactionManager transactionManager;

    private TransactionTemplate isolatedTransaction;
    private Long inventarioId;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();
        isolatedTransaction = new TransactionTemplate(transactionManager);
        isolatedTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        isolatedTransaction.executeWithoutResult(status -> {
            movimientoRepository.deleteAllInBatch();
            inventarioRepository.deleteAllInBatch();
            productoRepository.deleteAllInBatch();
            centroAcopioRepository.deleteAllInBatch();
            tipoMovimientoRepository.deleteAllInBatch();

            CentroAcopioEntity centro = new CentroAcopioEntity();
            centro.setNombre("Centro de prueba");
            centro.setActivo(true);
            centro = centroAcopioRepository.saveAndFlush(centro);

            ProductoEntity producto = new ProductoEntity();
            producto.setNombre("Producto de prueba");
            producto.setActivo(true);
            producto = productoRepository.saveAndFlush(producto);

            InventarioEntity inventario = new InventarioEntity();
            inventario.setCentroAcopio(centro);
            inventario.setProducto(producto);
            inventario.setStockActual(new BigDecimal("10.00"));
            inventario.setStockMinimo(new BigDecimal("8.00"));
            inventarioId = inventarioRepository.saveAndFlush(inventario).getIdInventario();

            guardarTipo("ENTRADA_ACOPIO", (short) 1, true);
            guardarTipo("AJUSTE_POSITIVO", (short) 1, true);
            guardarTipo("MERMA", (short) -1, true);
            guardarTipo("AJUSTE_NEGATIVO", (short) -1, true);
        });
    }

    @Test
    void ajustarStock_subidaRegistraEntradaYDevuelveInventarioActualizado() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("operador-prueba", null,
                        List.of(new SimpleGrantedAuthority("OPERADOR"))));

        InventarioResponse response = service.ajustarStock(
                inventarioId, new AjusteStockRequest(new BigDecimal("12.00"), null, null));

        MovimientoInventarioEntity movimiento = movimientoRepository.findAll().get(0);
        assertEquals(new BigDecimal("12.00"), response.stockActual());
        assertFalse(response.bajoMinimo());
        assertEquals("ENTRADA_ACOPIO", movimiento.getTipoMovimiento().getCodigo());
        assertEquals(new BigDecimal("2.00"), movimiento.getCantidad());
        assertEquals(new BigDecimal("10.00"), movimiento.getStockAnterior());
        assertEquals(new BigDecimal("12.00"), movimiento.getStockPosterior());
        assertEquals(null, movimiento.getLote());
        assertEquals("operador-prueba", movimiento.getCreatedBy());
    }

    @Test
    void ajustarStock_bajadaConMermaRecalculaBajoMinimo() {
        InventarioResponse response = service.ajustarStock(
                inventarioId, new AjusteStockRequest(new BigDecimal("5.00"), "MERMA", "Producto dañado"));

        MovimientoInventarioEntity movimiento = movimientoRepository.findAll().get(0);
        assertEquals(new BigDecimal("5.00"), response.stockActual());
        assertTrue(response.bajoMinimo());
        assertEquals("MERMA", movimiento.getTipoMovimiento().getCodigo());
        assertEquals(new BigDecimal("5.00"), movimiento.getCantidad());
    }

    @Test
    void ajustarStock_bajadaConAjusteNegativo() {
        InventarioResponse response = service.ajustarStock(
                inventarioId, new AjusteStockRequest(new BigDecimal("7.50"), "AJUSTE_NEGATIVO", "Corrección"));

        MovimientoInventarioEntity movimiento = movimientoRepository.findAll().get(0);
        assertEquals(new BigDecimal("7.50"), response.stockActual());
        assertEquals("AJUSTE_NEGATIVO", movimiento.getTipoMovimiento().getCodigo());
        assertEquals(new BigDecimal("10.00"), movimiento.getStockAnterior());
        assertEquals(new BigDecimal("7.50"), movimiento.getStockPosterior());
    }

    @Test
    void ajustarStock_subidaDesdeDebajoDelMinimoRecalculaBajoMinimo() {
        InventarioEntity inventario = inventarioRepository.findById(inventarioId).orElseThrow();
        inventario.setStockActual(new BigDecimal("4.00"));
        inventarioRepository.saveAndFlush(inventario);

        InventarioResponse response = service.ajustarStock(
                inventarioId, new AjusteStockRequest(new BigDecimal("9.00"), null, null));

        assertEquals(new BigDecimal("9.00"), response.stockActual());
        assertFalse(response.bajoMinimo());
    }

    @Test
    void ajustarStock_bajadaSinObservacionRechazaElCampo() {
        FieldValidationException error = assertThrows(FieldValidationException.class, () ->
                service.ajustarStock(
                        inventarioId, new AjusteStockRequest(new BigDecimal("9.00"), "MERMA", "  ")));

        assertEquals("observacion", error.getField());
        assertEquals(0, movimientoRepository.count());
    }

    @Test
    void ajustarStock_bajadaRequiereTipoMovimiento() {
        FieldValidationException error = assertThrows(FieldValidationException.class, () ->
                service.ajustarStock(
                        inventarioId, new AjusteStockRequest(new BigDecimal("9.00"), null, "Ajuste válido")));

        assertEquals("tipoMovimiento", error.getField());
        assertEquals(0, movimientoRepository.count());
    }

    @Test
    void ajustarStock_rechazaSaldoNegativo() {
        FieldValidationException error = assertThrows(FieldValidationException.class, () ->
                service.ajustarStock(
                        inventarioId, new AjusteStockRequest(new BigDecimal("-0.01"), "MERMA", "Motivo")));

        assertEquals("stockNuevo", error.getField());
        assertEquals(0, movimientoRepository.count());
    }

    @Test
    void ajustarStock_rechazaValorIgualAlActual() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () ->
                service.ajustarStock(
                        inventarioId, new AjusteStockRequest(new BigDecimal("10.00"), null, null)));

        assertEquals("El stock nuevo es igual al actual", error.getMessage());
        assertEquals(0, movimientoRepository.count());
    }

    @Test
    void ajustarStock_rechazaMasDeDosDecimalesYLimiteExcedido() {
        FieldValidationException decimales = assertThrows(FieldValidationException.class, () ->
                service.ajustarStock(
                        inventarioId, new AjusteStockRequest(new BigDecimal("10.001"), null, null)));
        FieldValidationException limite = assertThrows(FieldValidationException.class, () ->
                service.ajustarStock(
                        inventarioId, new AjusteStockRequest(new BigDecimal("1000000000000.00"), null, null)));

        assertEquals("stockNuevo", decimales.getField());
        assertEquals("stockNuevo", limite.getField());
        assertEquals(0, movimientoRepository.count());
    }

    @Test
    void ajustarStock_aceptaElLimiteMaximo() {
        InventarioResponse response = service.ajustarStock(
                inventarioId, new AjusteStockRequest(new BigDecimal("999999999999.99"), null, null));

        assertEquals(new BigDecimal("999999999999.99"), response.stockActual());
    }

    @Test
    void ajustarStock_tipoAusenteOInactivoDevuelveErrorDeCampo() {
        ParTipoMovimientoEntity merma = tipoMovimientoRepository.findByCodigo("MERMA").orElseThrow();
        tipoMovimientoRepository.delete(merma);
        FieldValidationException ausente = assertThrows(FieldValidationException.class, () ->
                service.ajustarStock(
                        inventarioId, new AjusteStockRequest(new BigDecimal("9.00"), "MERMA", "Motivo válido")));

        guardarTipo("MERMA", (short) -1, false);
        merma = tipoMovimientoRepository.findByCodigo("MERMA").orElseThrow();
        merma.setActivo(false);
        tipoMovimientoRepository.saveAndFlush(merma);
        FieldValidationException inactivo = assertThrows(FieldValidationException.class, () ->
                service.ajustarStock(
                        inventarioId, new AjusteStockRequest(new BigDecimal("9.00"), "MERMA", "Motivo válido")));

        assertEquals("tipoMovimiento", ausente.getField());
        assertEquals("El tipo de movimiento no existe o está inactivo", inactivo.getMessage());
    }

    @Test
    void ajustarStock_inventarioInexistenteDevuelveNoEncontrado() {
        assertThrows(EntityNotFoundException.class, () -> service.ajustarStock(
                -1L, new AjusteStockRequest(new BigDecimal("12.00"), null, null)));
    }

    @Test
    void ajustarStock_errorAlGuardarMovimientoRevierteElStock() {
        TestTransaction.flagForRollback();
        TestTransaction.end();
        jdbcTemplate.execute("""
                ALTER TABLE movimiento_inventario
                ADD CONSTRAINT chk_test_stock_ajuste CHECK (observacion <> 'FORZAR_FALLO')
                """);

        try {
            assertThrows(RuntimeException.class, () -> service.ajustarStock(
                    inventarioId, new AjusteStockRequest(new BigDecimal("12.00"), null, "FORZAR_FALLO")));
        } finally {
            jdbcTemplate.execute("ALTER TABLE movimiento_inventario DROP CONSTRAINT chk_test_stock_ajuste");
        }

        assertEquals(new BigDecimal("10.00"),
                inventarioRepository.findById(inventarioId).orElseThrow().getStockActual());
        assertEquals(0, movimientoRepository.count());
    }

    @Test
    void ajustarStock_dosSolicitudesSimultaneasIgualesSoloRegistranUnMovimiento() throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch preparados = new CountDownLatch(2);
        CountDownLatch iniciar = new CountDownLatch(1);
        try {
            Future<Boolean> primero = executor.submit(() -> ajustarConcurrente(preparados, iniciar));
            Future<Boolean> segundo = executor.submit(() -> ajustarConcurrente(preparados, iniciar));

            assertTrue(preparados.await(5, TimeUnit.SECONDS));
            iniciar.countDown();

            assertNotEquals(primero.get(10, TimeUnit.SECONDS), segundo.get(10, TimeUnit.SECONDS));
            assertEquals(new BigDecimal("8.00"),
                    inventarioRepository.findById(inventarioId).orElseThrow().getStockActual());
            assertEquals(1, movimientoRepository.count());
        } finally {
            iniciar.countDown();
            executor.shutdownNow();
        }
    }

    private void guardarTipo(String codigo, short signo, boolean activo) {
        ParTipoMovimientoEntity tipo = new ParTipoMovimientoEntity();
        tipo.setCodigo(codigo);
        tipo.setNombre(codigo);
        tipo.setSigno(signo);
        tipo.setActivo(activo);
        tipoMovimientoRepository.saveAndFlush(tipo);
    }

    private boolean ajustarConcurrente(CountDownLatch preparados, CountDownLatch iniciar) throws Exception {
        preparados.countDown();
        iniciar.await();
        try {
            isolatedTransaction.executeWithoutResult(status -> service.ajustarStock(
                    inventarioId, new AjusteStockRequest(new BigDecimal("8.00"), "MERMA", "Ajuste simultáneo")));
            return true;
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }
}
