package com.agroconecta.estudent.infrastructure.adapter.in.web;

import com.agroconecta.estudent.application.dto.response.AuthLoginResponse;
import com.agroconecta.estudent.application.dto.response.AuthMeResponse;
import com.agroconecta.estudent.application.exception.UnsupportedRoleException;
import com.agroconecta.estudent.infrastructure.adapter.out.Entity.ParRolEntity;
import com.agroconecta.estudent.infrastructure.adapter.out.Entity.UsuarioEntity;
import com.agroconecta.estudent.infrastructure.adapter.out.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class AuthControllerMeTest {

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    private AuthController authController;

    @BeforeEach
    void setUp() {
        authController = new AuthController(usuarioRepository, passwordEncoder);
    }

    @Test
    void meWithoutSessionReturnsAuthenticatedFalse() {
        MockHttpServletRequest request = new MockHttpServletRequest();

        ResponseEntity<AuthMeResponse> response = authController.me(request);

        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertFalse(response.getBody().authenticated());
        assertNull(response.getBody().user());
        assertNull(response.getBody().csrfToken());
        assertNull(request.getSession(false));
    }

    @Test
    void meWithAnonymousTokenReturnsAuthenticatedFalse() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpSession session = new MockHttpSession();
        SecurityContext context = new SecurityContextImpl();
        context.setAuthentication(new AnonymousAuthenticationToken(
                "key", "anonymousUser", List.of(new SimpleGrantedAuthority("ROLE_ANONYMOUS"))));
        session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, context);
        request.setSession(session);

        ResponseEntity<AuthMeResponse> response = authController.me(request);

        assertEquals(200, response.getStatusCode().value());
        assertFalse(response.getBody().authenticated());
        assertNull(response.getBody().user());
        assertNull(response.getBody().csrfToken());
    }

    @Test
    void meWithSessionReturnsAuthenticatedTrueAndCsrf() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("CSRF_TOKEN", "csrf-abc");

        SecurityContext context = new SecurityContextImpl();
        context.setAuthentication(new UsernamePasswordAuthenticationToken(
                "administrador", null,
                List.of(new SimpleGrantedAuthority("ADMINISTRADOR"))));
        session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, context);
        request.setSession(session);

        ParRolEntity rol = new ParRolEntity();
        rol.setCodigo("ADMINISTRADOR");
        rol.setNombre("Administrador");
        UsuarioEntity user = new UsuarioEntity();
        user.setIdUsuario(1L);
        user.setUsername("administrador");
        user.setActivo(true);
        user.setRol(rol);
        when(usuarioRepository.findByUsername("administrador")).thenReturn(Optional.of(user));

        ResponseEntity<AuthMeResponse> response = authController.me(request);

        assertEquals(200, response.getStatusCode().value());
        assertTrue(response.getBody().authenticated());
        assertEquals("administrador", response.getBody().user().username());
        assertEquals("Administrador", response.getBody().user().rol());
        assertEquals("csrf-abc", response.getBody().csrfToken());
    }

    @Test
    void loginAcceptsAllSupportedRolesAndReturnsTheirRealNames() {
        List<String> codes = List.of("ADMINISTRADOR", "OPERADOR", "COMPRADOR", "ANALISTA");
        List<String> storedNames = List.of("Administrador", "Operador de acopio", "Comprador", "Analista");
        List<String> displayNames = List.of("Administrador", "Operador", "Comprador", "Analista");

        for (int i = 0; i < codes.size(); i++) {
            String roleCode = codes.get(i);
            String roleName = storedNames.get(i);
            ParRolEntity rol = new ParRolEntity();
            rol.setCodigo(roleCode);
            rol.setNombre(roleName);
            UsuarioEntity user = new UsuarioEntity();
            user.setIdUsuario((long) i + 1);
            user.setUsername("usuario" + i);
            user.setPasswordHash("hash");
            user.setActivo(true);
            user.setRol(rol);
            when(usuarioRepository.findByUsername("usuario" + i)).thenReturn(Optional.of(user));
            when(passwordEncoder.matches("clave", "hash")).thenReturn(true);
            when(usuarioRepository.save(user)).thenReturn(user);

            MockHttpServletRequest request = new MockHttpServletRequest();
            request.getSession(true);
            AuthLoginResponse response = authController.login(
                    new com.agroconecta.estudent.application.dto.request.AuthLoginRequest(
                            "usuario" + i, "clave"),
                    request
            ).getBody();

            assertNotNull(response);
            assertEquals(displayNames.get(i), response.user().rol());
            assertEquals(roleName, user.getRol().getNombre());
            assertEquals(codes.get(i), SecurityContextHolder.getContext().getAuthentication()
                    .getAuthorities().stream()
                    .filter(authority -> authority.getAuthority().equals(roleCode))
                    .findFirst().orElseThrow().getAuthority());
            verify(usuarioRepository).save(user);
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void meReturnsCanonicalRoleNameForEverySupportedRole() {
        for (String[] role : List.of(
                new String[]{"ADMINISTRADOR", "Administrador", "Administrador"},
                new String[]{"OPERADOR", "Operador de acopio", "Operador"},
                new String[]{"COMPRADOR", "Comprador", "Comprador"},
                new String[]{"ANALISTA", "Analista", "Analista"})) {
            MockHttpServletRequest request = new MockHttpServletRequest();
            MockHttpSession session = new MockHttpSession();
            session.setAttribute("CSRF_TOKEN", "csrf-" + role[0]);
            SecurityContext context = new SecurityContextImpl();
            context.setAuthentication(new UsernamePasswordAuthenticationToken(
                    "usuario-" + role[0], null, List.of(new SimpleGrantedAuthority(role[0]))));
            session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, context);
            request.setSession(session);

            ParRolEntity parRol = new ParRolEntity();
            parRol.setCodigo(role[0]);
            parRol.setNombre(role[1]);
            UsuarioEntity user = new UsuarioEntity();
            user.setUsername("usuario-" + role[0]);
            user.setActivo(true);
            user.setRol(parRol);
            when(usuarioRepository.findByUsername(user.getUsername())).thenReturn(Optional.of(user));

            ResponseEntity<AuthMeResponse> response = authController.me(request);

            assertTrue(response.getBody().authenticated());
            assertEquals(role[2], response.getBody().user().rol());
            assertEquals(role[1], user.getRol().getNombre());
        }
    }

    @Test
    void loginRejectsUnsupportedRoleWithClearForbiddenMessage() {
        ParRolEntity rol = new ParRolEntity();
        rol.setCodigo("SUPERVISOR");
        rol.setNombre("Supervisor");
        UsuarioEntity user = new UsuarioEntity();
        user.setUsername("supervisor");
        user.setPasswordHash("hash");
        user.setActivo(true);
        user.setRol(rol);
        when(usuarioRepository.findByUsername("supervisor")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("clave", "hash")).thenReturn(true);

        UnsupportedRoleException exception = assertThrows(UnsupportedRoleException.class,
                () -> authController.login(
                        new com.agroconecta.estudent.application.dto.request.AuthLoginRequest("supervisor", "clave"),
                        new MockHttpServletRequest()));

        assertTrue(exception.getMessage().contains("SUPERVISOR"));
    }
}
