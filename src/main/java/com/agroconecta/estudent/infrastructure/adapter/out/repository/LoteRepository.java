package com.agroconecta.estudent.infrastructure.adapter.out.repository;

import com.agroconecta.estudent.infrastructure.adapter.out.Entity.LoteEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface LoteRepository extends JpaRepository<LoteEntity, Long> {

    boolean existsByCodigoLote(String codigoLote);

    boolean existsByCodigoLoteAndIdLoteNot(String codigoLote, Long idLote);

    @Query("""
           select l from LoteEntity l
           join fetch l.producto
           join fetch l.centroAcopio
           """)
    List<LoteEntity> findAllConRelaciones();

    @Query("""
           select l from LoteEntity l
           join fetch l.producto producto
           join fetch l.centroAcopio centro
           where l.activo = true
             and producto.activo = true
             and centro.activo = true
           """)
    List<LoteEntity> findAllActivosParaComprador();

    @Query("""
           select l from LoteEntity l
           join fetch l.producto producto
           join fetch l.centroAcopio centro
           where l.idLote = :id
             and l.activo = true
             and producto.activo = true
             and centro.activo = true
           """)
    java.util.Optional<LoteEntity> findActivoParaComprador(
            @org.springframework.data.repository.query.Param("id") Long id);
}