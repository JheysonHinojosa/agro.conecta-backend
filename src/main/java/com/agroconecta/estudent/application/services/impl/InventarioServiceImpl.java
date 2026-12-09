package com.agroconecta.estudent.application.services.impl;

import com.agroconecta.estudent.application.dto.request.AjusteStockRequest;
import com.agroconecta.estudent.application.dto.request.InventarioRequest;
import com.agroconecta.estudent.application.dto.request.MovimientoInventarioRequest;
import com.agroconecta.estudent.application.dto.response.InventarioResponse;
import com.agroconecta.estudent.application.exception.FieldValidationException;
import com.agroconecta.estudent.application.services.AuthenticatedBuyerService;
import com.agroconecta.estudent.application.services.InventarioService;
import com.agroconecta.estudent.application.services.MovimientoInventarioService;
import com.agroconecta.estudent.infrastructure.adapter.out.Entity.CentroAcopioEntity;
import com.agroconecta.estudent.infrastructure.adapter.out.Entity.InventarioEntity;
import com.agroconecta.estudent.infrastructure.adapter.out.Entity.ParTipoMovimientoEntity;
import com.agroconecta.estudent.infrastructure.adapter.out.Entity.ProductoEntity;
import com.agroconecta.estudent.infrastructure.adapter.out.mapper.InventarioMapper;
import com.agroconecta.estudent.infrastructure.adapter.out.repository.CentroAcopioRepository;
import com.agroconecta.estudent.infrastructure.adapter.out.repository.InventarioRepository;
import com.agroconecta.estudent.infrastructure.adapter.out.repository.ParTipoMovimientoRepository;
import com.agroconecta.estudent.infrastructure.adapter.out.repository.ProductoRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional
public class InventarioServiceImpl implements InventarioService {

    private final InventarioRepository inventarioRepository;
    private final CentroAcopioRepository centroAcopioRepository;
    private final ProductoRepository productoRepository;
    private final InventarioMapper inventarioMapper;
    private final AuthenticatedBuyerService authenticatedBuyerService;
    private final MovimientoInventarioService movimientoInventarioService;
    private final ParTipoMovimientoRepository tipoMovimientoRepository;

    private static final Set<String> TIPOS_POSITIVOS = Set.of("ENTRADA_ACOPIO", "AJUSTE_POSITIVO");
    private static final Set<String> TIPOS_NEGATIVOS = Set.of("MERMA", "AJUSTE_NEGATIVO");
    private static final BigDecimal STOCK_MAXIMO = new BigDecimal("999999999999.99");

    @Override
    public InventarioResponse crear(InventarioRequest request) {

        if (inventarioRepository.existsByCentroAcopioIdCentroAcopioAndProductoIdProducto(
                request.idCentroAcopio(), request.idProducto())) {
            throw new IllegalArgumentException(
                    "Ya existe un inventario de ese producto en el centro de acopio");
        }

        InventarioEntity entity = inventarioMapper.toEntity(request);
        asignarRelaciones(entity, request);

        return inventarioMapper.toResponse(inventarioRepository.save(entity));
    }

    @Override
    @Transactional(readOnly = true)
    public List<InventarioResponse> listar() {
        List<InventarioEntity> inventarios = authenticatedBuyerService.isComprador()
                ? inventarioRepository.findAllParaComprador()
                : inventarioRepository.findAll();
        return inventarios
                .stream()
                .map(inventarioMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public InventarioResponse buscarPorId(Long id) {
        if (authenticatedBuyerService.isComprador()) {
            return inventarioRepository.findParaCompradorById(id)
                    .map(inventarioMapper::toResponse)
                    .orElseThrow(() -> new EntityNotFoundException("Inventario no encontrado"));
        }
        return inventarioMapper.toResponse(buscarInventario(id));
    }

    @Override
    public InventarioResponse actualizar(Long id, InventarioRequest request) {

        InventarioEntity entity = buscarInventario(id);

        if (inventarioRepository.existsByCentroAcopioIdCentroAcopioAndProductoIdProductoAndIdInventarioNot(
                request.idCentroAcopio(), request.idProducto(), id)) {
            throw new IllegalArgumentException(
                    "Ya existe un inventario de ese producto en el centro de acopio");
        }

        inventarioMapper.updateEntity(entity, request);
        asignarRelaciones(entity, request);

        return inventarioMapper.toResponse(inventarioRepository.save(entity));
    }

    @Override
    public InventarioResponse actualizarMinimo(Long id, java.math.BigDecimal stockMinimo) {
        InventarioEntity entity = buscarInventario(id);
        entity.setStockMinimo(stockMinimo);
        return inventarioMapper.toResponse(inventarioRepository.save(entity));
    }

    @Override
    public InventarioResponse ajustarStock(Long id, AjusteStockRequest request) {
        validarStockNuevo(request.stockNuevo());
        InventarioEntity inventario = inventarioRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new EntityNotFoundException("Inventario no encontrado"));

        BigDecimal stockActual = inventario.getStockActual() != null
                ? inventario.getStockActual() : BigDecimal.ZERO;
        BigDecimal diferencia = request.stockNuevo().subtract(stockActual);
        if (diferencia.signum() == 0) {
            throw new IllegalArgumentException("El stock nuevo es igual al actual");
        }
        if (request.observacion() != null && request.observacion().length() > 300) {
            throw new FieldValidationException("observacion", "La observación admite máximo 300 caracteres");
        }

        String codigoTipo = resolverTipoMovimiento(request, diferencia.signum());
        ParTipoMovimientoEntity tipo = tipoMovimientoRepository.findByCodigo(codigoTipo)
                .filter(ParTipoMovimientoEntity::isActivo)
                .orElseThrow(() -> new FieldValidationException(
                        "tipoMovimiento", "El tipo de movimiento no existe o está inactivo"));

        short signoEsperado = (short) diferencia.signum();
        if (tipo.getSigno() == null || tipo.getSigno() != signoEsperado) {
            throw new FieldValidationException(
                    "tipoMovimiento", "El tipo de movimiento no corresponde a la dirección del ajuste");
        }

        movimientoInventarioService.crear(new MovimientoInventarioRequest(
                id,
                tipo.getIdTipoMovimiento(),
                diferencia.abs(),
                null,
                null,
                null,
                request.observacion()
        ));

        return inventarioMapper.toResponse(inventario);
    }

    @Override
    public void eliminar(Long id) {
        // La tabla inventario no tiene columna "activo", por eso el borrado es físico
        inventarioRepository.delete(buscarInventario(id));
    }

    // ---------- métodos privados ----------

    private void asignarRelaciones(InventarioEntity entity, InventarioRequest request) {
        entity.setCentroAcopio(buscarCentroAcopio(request.idCentroAcopio()));
        entity.setProducto(buscarProducto(request.idProducto()));
    }

    private InventarioEntity buscarInventario(Long id) {
        return inventarioRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Inventario no encontrado"));
    }

    private CentroAcopioEntity buscarCentroAcopio(Long id) {
        return centroAcopioRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Centro de acopio no encontrado"));
    }

    private ProductoEntity buscarProducto(Long id) {
        return productoRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Producto no encontrado"));
    }

    private void validarStockNuevo(BigDecimal stockNuevo) {
        if (stockNuevo == null) {
            throw new FieldValidationException("stockNuevo", "El stock nuevo es requerido");
        }
        if (stockNuevo.signum() < 0) {
            throw new FieldValidationException("stockNuevo", "El stock nuevo no puede ser negativo");
        }
        if (stockNuevo.compareTo(STOCK_MAXIMO) > 0) {
            throw new FieldValidationException("stockNuevo", "El stock nuevo no puede superar 999999999999.99");
        }
        if (stockNuevo.scale() > 2) {
            throw new FieldValidationException("stockNuevo", "El stock nuevo admite máximo 2 decimales");
        }
    }

    private String resolverTipoMovimiento(AjusteStockRequest request, int signo) {
        String tipoSolicitado = request.tipoMovimiento();
        if (signo < 0) {
            validarObservacionBajada(request.observacion());
            if (tipoSolicitado == null || tipoSolicitado.isBlank()) {
                throw new FieldValidationException(
                        "tipoMovimiento", "El tipo de movimiento es obligatorio al bajar el stock");
            }
        }

        String codigo = tipoSolicitado == null || tipoSolicitado.isBlank()
                ? "ENTRADA_ACOPIO"
                : tipoSolicitado.trim().toUpperCase(Locale.ROOT);
        Set<String> tiposPermitidos = signo > 0 ? TIPOS_POSITIVOS : TIPOS_NEGATIVOS;
        if (!tiposPermitidos.contains(codigo)) {
            throw new FieldValidationException("tipoMovimiento", "El tipo de movimiento no es válido para el ajuste");
        }
        return codigo;
    }

    private void validarObservacionBajada(String observacion) {
        if (observacion == null || observacion.trim().length() < 5 || observacion.length() > 300) {
            throw new FieldValidationException(
                    "observacion", "La observación es obligatoria y debe tener entre 5 y 300 caracteres");
        }
    }
}