package com.agroconecta.estudent.infrastructure.adapter.out.repository;

import com.agroconecta.estudent.infrastructure.adapter.out.Entity.InventarioEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import java.util.Optional;

public interface InventarioRepository extends JpaRepository<InventarioEntity, Long> {
    boolean existsByCentroAcopioIdCentroAcopioAndProductoIdProducto(Long idCentroAcopio, Long idProducto);
    boolean existsByCentroAcopioIdCentroAcopioAndProductoIdProductoAndIdInventarioNot(
            Long idCentroAcopio, Long idProducto, Long idInventario);

    Optional<InventarioEntity> findByCentroAcopioIdCentroAcopioAndProductoIdProducto(Long idCentroAcopio, Long idProducto);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from InventarioEntity i where i.idInventario = :id")
    Optional<InventarioEntity> findByIdForUpdate(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
           select i from InventarioEntity i
           where i.centroAcopio.idCentroAcopio = :idCentroAcopio
             and i.producto.idProducto = :idProducto
           """)
    Optional<InventarioEntity> findByCentroAndProductoForUpdate(
            @Param("idCentroAcopio") Long idCentroAcopio,
            @Param("idProducto") Long idProducto);

    @Query("""
           select i from InventarioEntity i
           join fetch i.centroAcopio
           join fetch i.producto
           """)
    java.util.List<InventarioEntity> findAllConRelaciones();

    @Query("""
           select i from InventarioEntity i
           join fetch i.centroAcopio centro
           join fetch i.producto producto
           where centro.activo = true
             and producto.activo = true
             and exists (
                 select l.idLote from LoteEntity l
                 where l.centroAcopio.idCentroAcopio = centro.idCentroAcopio
                   and l.producto.idProducto = producto.idProducto
                   and l.activo = true
             )
           """)
    java.util.List<InventarioEntity> findAllParaComprador();

    @Query("""
           select i from InventarioEntity i
           join fetch i.centroAcopio centro
           join fetch i.producto producto
           where i.idInventario = :id
             and centro.activo = true
             and producto.activo = true
             and exists (
                 select l.idLote from LoteEntity l
                 where l.centroAcopio.idCentroAcopio = centro.idCentroAcopio
                   and l.producto.idProducto = producto.idProducto
                   and l.activo = true
             )
           """)
    Optional<InventarioEntity> findParaCompradorById(@Param("id") Long id);
}