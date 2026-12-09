package com.agroconecta.estudent.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.List;

@Configuration
public class SecurityConfig {

    private final List<String> allowedOrigins;

    public SecurityConfig(@Value("${app.cors.allowed-origins:http://localhost:5500}") String configuredOrigins) {
        this.allowedOrigins = Arrays.stream(configuredOrigins.split(","))
                .map(String::trim)
                .filter(origin -> !origin.isEmpty())
                .toList();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(allowedOrigins);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Content-Type", "X-CSRF-Token", "Accept", "Authorization", "Origin"));
        config.setExposedHeaders(List.of("Content-Type", "X-CSRF-Token"));
        config.setAllowCredentials(true);
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                // CORS antes de los filtros de seguridad
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                // Deshabilitar cache de peticiones en sesión para evitar Set-Cookie en 401
                .requestCache(cache -> cache.disable())
                // Deshabilitar CSRF nativo de Spring porque usamos CsrfValidationFilter con verificación en tiempo constante
                .csrf(csrf -> csrf.disable())
                // Gestión de sesión basada en cookies HttpOnly
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED))
                // Reglas de autorización
                .authorizeHttpRequests(auth -> auth
                        // Permitir preflight OPTIONS libremente
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        // El login sigue público, pero un Analista autenticado no puede usar POST
                        .requestMatchers(HttpMethod.POST, "/api/auth/login")
                        .access((authentication, context) -> new AuthorizationDecision(
                                authentication.get().getAuthorities().stream()
                                        .noneMatch(authority -> "ANALISTA".equals(authority.getAuthority())
                                                || "ROLE_ANALISTA".equals(authority.getAuthority()))))
                        .requestMatchers(HttpMethod.GET, "/api/auth/me", "/actuator/health").permitAll()
                        // Cerrar sesión es una operación de sesión permitida para los cuatro roles
                        .requestMatchers(HttpMethod.POST, "/api/auth/logout")
                        .hasAnyAuthority("ADMINISTRADOR", "OPERADOR", "COMPRADOR", "ANALISTA",
                                "ROLE_ADMINISTRADOR", "ROLE_OPERADOR", "ROLE_COMPRADOR", "ROLE_ANALISTA")
                        // Gestión de usuarios: exclusiva para ADMINISTRADOR
                        .requestMatchers("/api/usuario/**").hasAnyAuthority("ADMINISTRADOR", "ROLE_ADMINISTRADOR")
                        .requestMatchers(HttpMethod.PATCH, "/api/inventario/*/stock")
                        .hasAnyAuthority("ADMINISTRADOR", "OPERADOR", "ROLE_ADMINISTRADOR", "ROLE_OPERADOR")
                        // COMPRADOR: lectura de datos necesarios y únicamente sus recursos transaccionales
                        .requestMatchers(HttpMethod.GET,
                                "/api/par-*", "/api/producto/**", "/api/lote/**",
                                "/api/inventario/**", "/api/bootstrap",
                                "/api/pedido/**", "/api/pedido-operacion/**",
                                "/api/detalle-pedido/**", "/api/historial-estado-pedido/**",
                                "/api/resena-lote/**")
                        .hasAnyAuthority("ADMINISTRADOR", "OPERADOR", "COMPRADOR", "ANALISTA",
                                "ROLE_ADMINISTRADOR", "ROLE_OPERADOR", "ROLE_COMPRADOR", "ROLE_ANALISTA")
                        // ANALISTA: lectura de cualquier GET salvo usuarios (regla exclusiva anterior)
                        .requestMatchers(HttpMethod.GET, "/api/**")
                        .hasAnyAuthority("ADMINISTRADOR", "OPERADOR", "ANALISTA",
                                "ROLE_ADMINISTRADOR", "ROLE_OPERADOR", "ROLE_ANALISTA")
                        .requestMatchers(HttpMethod.POST, "/api/pedido-operacion", "/api/resena-lote")
                        .hasAnyAuthority("ADMINISTRADOR", "OPERADOR", "COMPRADOR",
                                "ROLE_ADMINISTRADOR", "ROLE_OPERADOR", "ROLE_COMPRADOR")
                        // ADMINISTRADOR y OPERADOR conservan acceso completo al resto de la API
                        .requestMatchers("/api/**")
                        .hasAnyAuthority("ADMINISTRADOR", "OPERADOR", "ROLE_ADMINISTRADOR", "ROLE_OPERADOR")
                        // Denegar cualquier otra ruta API/método a Comprador, Analista u otros roles
                        .requestMatchers("/api/**").denyAll()
                        // Cualquier otra petición requiere autenticación
                        .anyRequest().authenticated()
                )
                // Manejo uniforme de errores 401 y 403 con formato del GlobalExceptionHandler
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(customAuthenticationEntryPoint())
                        .accessDeniedHandler(customAccessDeniedHandler())
                )
                // Filtro CSRF con comparación de tiempo constante
                .addFilterBefore(new CsrfValidationFilter(), UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    private AuthenticationEntryPoint customAuthenticationEntryPoint() {
        return (request, response, authException) -> {
            response.setStatus(HttpStatus.UNAUTHORIZED.value());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding("UTF-8");

            String json = String.format(
                    "{\"timestamp\":\"%s\",\"status\":%d,\"error\":\"%s\",\"message\":\"%s\",\"path\":\"%s\"}",
                    OffsetDateTime.now(), HttpStatus.UNAUTHORIZED.value(), HttpStatus.UNAUTHORIZED.getReasonPhrase(),
                    "Tu sesión venció o no has iniciado sesión.", request.getRequestURI()
            );

            response.getWriter().write(json);
        };
    }

    private AccessDeniedHandler customAccessDeniedHandler() {
        return (request, response, accessDeniedException) -> {
            response.setStatus(HttpStatus.FORBIDDEN.value());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding("UTF-8");

            String json = String.format(
                    "{\"timestamp\":\"%s\",\"status\":%d,\"error\":\"%s\",\"message\":\"%s\",\"path\":\"%s\"}",
                    OffsetDateTime.now(), HttpStatus.FORBIDDEN.value(), HttpStatus.FORBIDDEN.getReasonPhrase(),
                    "No tienes permiso para esta operación.", request.getRequestURI()
            );

            response.getWriter().write(json);
        };
    }
}
