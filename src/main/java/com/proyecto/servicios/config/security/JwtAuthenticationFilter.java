package com.proyecto.servicios.config.security;

import com.proyecto.servicios.entity.banco.Usuario;
import com.proyecto.servicios.repositorys.banco.UsuarioRepository;
import com.proyecto.servicios.service.banco.ActiveSessionService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Collections;
import java.util.Optional;

@Component
@Slf4j
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    @Autowired
    private JwtService jwtService;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private ActiveSessionService activeSessionService;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        try {
            String authHeader = request.getHeader("Authorization");
            if (authHeader != null && authHeader.startsWith("Bearer ")) {
                String token = authHeader.substring(7);
                if (jwtService.validarToken(token)) {
                    String correo = jwtService.obtenerCorreoDesdeToken(token);
                    Long usuarioId = jwtService.obtenerUsuarioIdDesdeToken(token);
                    String idSesion = jwtService.obtenerIdSesionDesdeToken(token);
                    Optional<Usuario> usuarioOpt = usuarioRepository.findByCorreo(correo);

                    if (usuarioOpt.isPresent()
                            && usuarioOpt.get().getId().equals(usuarioId)
                            && Boolean.TRUE.equals(usuarioOpt.get().getActivo())
                            && (usuarioOpt.get().getCliente() == null
                                || Boolean.TRUE.equals(usuarioOpt.get().getCliente().getActivo()))
                            && activeSessionService.esSesionActiva(usuarioId, idSesion)) {
                        activeSessionService.refrescarActividad(usuarioId, idSesion);
                        Usuario usuario = usuarioOpt.get();
                        UsernamePasswordAuthenticationToken authToken = new UsernamePasswordAuthenticationToken(
                                usuario.getCorreo(),
                                null,
                                Collections.emptyList()
                        );
                        authToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                        SecurityContextHolder.getContext().setAuthentication(authToken);
                    }
                }
            }
        } catch (Exception e) {
            log.error("No se pudo establecer la autenticación del usuario en el contexto de seguridad: {}", e.getMessage());
        }

        filterChain.doFilter(request, response);
    }
}
