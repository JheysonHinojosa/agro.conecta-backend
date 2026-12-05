package com.agroconecta.estudent.application.services;

import com.agroconecta.estudent.infrastructure.adapter.out.Entity.UsuarioEntity;
import com.agroconecta.estudent.infrastructure.adapter.out.repository.UsuarioRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthenticatedBuyerService {

    private final UsuarioRepository usuarioRepository;

    public boolean isComprador() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> "COMPRADOR".equals(authority.getAuthority())
                        || "ROLE_COMPRADOR".equals(authority.getAuthority()));
    }

    public Long getIdComprador() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new EntityNotFoundException("Comprador autenticado no encontrado");
        }

        UsuarioEntity usuario = usuarioRepository.findByUsernameWithComprador(authentication.getName())
                .orElseThrow(() -> new EntityNotFoundException("Comprador autenticado no encontrado"));
        if (usuario.getComprador() == null) {
            throw new EntityNotFoundException("Comprador autenticado no encontrado");
        }
        return usuario.getComprador().getIdComprador();
    }
}
