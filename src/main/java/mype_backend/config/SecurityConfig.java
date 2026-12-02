package mype_backend.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import mype_backend.repository.UsuarioRepository;

import java.util.ArrayList;
import java.util.Collection;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private static final Logger log = LoggerFactory.getLogger(SecurityConfig.class);
    private static final String[] PERSONAL_INTERNO = {
            "ROLE_ADMIN", "ROLE_CONTABILIDAD", "ROLE_VENTAS", "ROLE_MARKETING", "ROLE_LECTURA", "ROLE_USUARIO"
    };

    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter(UsuarioRepository usuarios) {
        JwtGrantedAuthoritiesConverter scopeConverter = new JwtGrantedAuthoritiesConverter();
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> authoritiesFor(jwt, usuarios, scopeConverter));
        return converter;
    }

    private Collection<GrantedAuthority> authoritiesFor(
            Jwt jwt,
            UsuarioRepository usuarios,
            JwtGrantedAuthoritiesConverter scopeConverter) {
        Collection<GrantedAuthority> authorities = new ArrayList<>();
        Collection<GrantedAuthority> scopes = scopeConverter.convert(jwt);
        if (scopes != null) authorities.addAll(scopes);

        String firebaseUid = jwt.getSubject();
        if (firebaseUid == null || firebaseUid.isBlank()) return authorities;

        usuarios.findByFirebaseUid(firebaseUid)
                .filter(usuario -> Boolean.TRUE.equals(usuario.getActivo()))
                .map(usuario -> usuario.getRol())
                .filter(rol -> rol != null && Boolean.TRUE.equals(rol.getActivo()))
                .map(rol -> rol.getCodigo())
                .filter(codigo -> codigo != null && !codigo.isBlank())
                .map(codigo -> "ROLE_" + codigo.trim().toUpperCase(java.util.Locale.ROOT))
                .map(SimpleGrantedAuthority::new)
                .ifPresent(authorities::add);

        return authorities;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, JwtAuthenticationConverter jwtAuthenticationConverter) throws Exception {
        http
                .cors(Customizer.withDefaults())
                .csrf(csrf -> csrf.disable())
                .exceptionHandling(exceptions -> exceptions.accessDeniedHandler((request, response, exception) -> {
                    log.warn("Spring Security denegó {} {} antes de entrar al controlador.",
                            request.getMethod(), request.getRequestURI());
                    response.setStatus(403);
                    response.setContentType("application/json");
                    response.getWriter().write("{\"message\":\"Tu rol no tiene permiso para realizar esta operación.\"}");
                }))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/public/**").permitAll()

                        // Login and self-profile synchronization must also work before a new
                        // ecommerce Firebase account has a row in public.usuarios.
                        .requestMatchers("/api/auth/**").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/usuarios/firebase/**").authenticated()

                        // Customer storefront: checkout, own orders and delivery feedback.
                        .requestMatchers(HttpMethod.POST, "/api/tienda/checkout").hasAuthority("ROLE_CLIENTE_TIENDA")
                        .requestMatchers(HttpMethod.POST, "/api/tienda/pedidos/*/pago").hasAuthority("ROLE_CLIENTE_TIENDA")
                        .requestMatchers(HttpMethod.GET, "/api/tienda/pedidos/mis").hasAuthority("ROLE_CLIENTE_TIENDA")
                        .requestMatchers(HttpMethod.POST, "/api/tienda/pedidos/*/cancelar").hasAuthority("ROLE_CLIENTE_TIENDA")
                        .requestMatchers(HttpMethod.POST, "/api/tienda/pedidos/*/calificacion").hasAuthority("ROLE_CLIENTE_TIENDA")
                        // Customers need read-only SUNAT geography catalogs to select a delivery ubigeo.
                        .requestMatchers(HttpMethod.GET,
                                "/api/catalogos-sunat/departamentos",
                                "/api/catalogos-sunat/provincias",
                                "/api/catalogos-sunat/distritos",
                                "/api/catalogos-sunat/ubigeos/**")
                                .hasAnyAuthority("ROLE_CLIENTE_TIENDA", "ROLE_ADMIN", "ROLE_CONTABILIDAD",
                                        "ROLE_VENTAS", "ROLE_MARKETING", "ROLE_LECTURA", "ROLE_USUARIO")
                        .requestMatchers(HttpMethod.POST, "/api/storage/upload")
                                .hasAnyAuthority("ROLE_ADMIN", "ROLE_CONTABILIDAD", "ROLE_VENTAS", "ROLE_MARKETING", "ROLE_LECTURA", "ROLE_USUARIO", "ROLE_CLIENTE_TIENDA")

                        // The employee portal owns billing, order management and dispatch planning.
                        .requestMatchers("/api/tienda/facturacion/**", "/api/logistica/despachos/**")
                                .hasAnyAuthority(PERSONAL_INTERNO)
                        .requestMatchers(HttpMethod.GET, "/api/tienda/pedidos/gestion")
                                .hasAnyAuthority(PERSONAL_INTERNO)
                        .requestMatchers(HttpMethod.GET, "/api/usuarios/transportistas")
                                .hasAnyAuthority(PERSONAL_INTERNO)

                        // Transporters can only read and update their assigned routes.
                        .requestMatchers("/api/transportista/rutas/**").hasAuthority("ROLE_TRANSPORTISTA")

                        // User and role administration remains restricted to administrators.
                        .requestMatchers("/api/usuarios/admin", "/api/usuarios/admin/**", "/api/roles/**")
                                .hasAuthority("ROLE_ADMIN")

                        // All remaining ERP APIs are internal-only. This prevents a valid
                        // customer or transporter JWT from reaching catalogs, sales and settings.
                        .requestMatchers("/api/**").hasAnyAuthority(PERSONAL_INTERNO)
                        .anyRequest().authenticated())
                .oauth2ResourceServer(oauth2 -> oauth2.jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter)));

        return http.build();
    }
}

