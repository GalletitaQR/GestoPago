package com.proyecto.servicios.service.banco;

import com.proyecto.servicios.config.security.JwtService;
import com.proyecto.servicios.entity.banco.Usuario;
import com.proyecto.servicios.exception.banco.CredencialesInvalidasException;
import com.proyecto.servicios.exception.banco.UsuarioInactivoException;
import com.proyecto.servicios.model.banco.LoginRequestDto;
import com.proyecto.servicios.model.banco.LoginResponseDto;
import com.proyecto.servicios.model.banco.TwoFactorVerificationRequest;
import com.proyecto.servicios.repositorys.banco.UsuarioRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Slf4j
public class AuthService {

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private TotpService totpService;

    @Autowired
    private TwoFactorChallengeService twoFactorChallengeService;

    @Autowired
    private ActiveSessionService activeSessionService;

    @Autowired
    private com.proyecto.servicios.service.PinAutorizacionService pinService;

    /**
     * Valida las credenciales primarias y solicita el segundo factor antes de emitir un JWT.
     */
    @Transactional
    public LoginResponseDto login(LoginRequestDto request) {
        String correoLimpio = request.getCorreo().trim().toLowerCase();
        log.info("Intento de inicio de sesión.");

        Usuario usuario = usuarioRepository.findByCorreo(correoLimpio)
                .orElseThrow(() -> {
                    log.warn("Inicio de sesión fallido: correo no encontrado.");
                    return new CredencialesInvalidasException("Credenciales inválidas. Correo o contraseña incorrectos.");
                });

        // Validar si el usuario o su cliente están activos
        if (!Boolean.TRUE.equals(usuario.getActivo()) ||
                (usuario.getCliente() != null && !Boolean.TRUE.equals(usuario.getCliente().getActivo()))) {
            log.warn("Acceso denegado: el usuario se encuentra inactivo.");
            throw new UsuarioInactivoException("El usuario o cliente se encuentra inactivo. Acceso denegado.");
        }

        // Validar contraseña con BCrypt
        if (!passwordEncoder.matches(request.getPassword(), usuario.getPassword())) {
            log.warn("Inicio de sesión fallido: contraseña incorrecta.");
            throw new CredencialesInvalidasException("Credenciales inválidas. Correo o contraseña incorrectos.");
        }

        boolean configuracionRequerida = !Boolean.TRUE.equals(usuario.getTotpEnabled());
        String secreto = configuracionRequerida
                ? totpService.generarSecreto()
                : totpService.descifrarSecreto(usuario.getTotpSecret());
        String challengeId = twoFactorChallengeService.crear(usuario.getId(), secreto);

        return LoginResponseDto.builder()
                .requiere2fa(true)
                .configuracion2faRequerida(configuracionRequerida)
                .challengeId(challengeId)
                .provisioningUri(configuracionRequerida
                        ? totpService.generarUri(usuario.getCorreo(), secreto)
                        : null)
                .build();
    }

    @Transactional
    public LoginResponseDto verificar2fa(TwoFactorVerificationRequest request) {
        TwoFactorChallengeService.PendingChallenge challenge =
                twoFactorChallengeService.obtener(request.getChallengeId());
        if (challenge.verificado()) {
            throw new CredencialesInvalidasException("Confirme el reemplazo de la sesión activa para continuar.");
        }
        Usuario usuario = usuarioRepository.findById(challenge.usuarioId())
                .orElseThrow(() -> new CredencialesInvalidasException("El reto de autenticación ya no es válido."));

        if (!Boolean.TRUE.equals(usuario.getActivo())
                || (usuario.getCliente() != null && !Boolean.TRUE.equals(usuario.getCliente().getActivo()))) {
            throw new UsuarioInactivoException("El usuario o cliente se encuentra inactivo. Acceso denegado.");
        }

        if (!totpService.validarCodigo(challenge.secreto(), request.getCodigo())) {
            int intentos = twoFactorChallengeService.registrarIntentoFallido(request.getChallengeId());
            if (intentos >= TwoFactorChallengeService.MAX_INTENTOS) {
                twoFactorChallengeService.consumir(request.getChallengeId());
                throw new CredencialesInvalidasException("Se agotaron los intentos. Inicie sesión nuevamente.");
            }
            throw new CredencialesInvalidasException("El código de doble factor es incorrecto.");
        }

        if (!Boolean.TRUE.equals(usuario.getTotpEnabled())) {
            usuario.setTotpSecret(totpService.cifrarSecreto(challenge.secreto()));
            usuario.setTotpEnabled(true);
            usuarioRepository.save(usuario);
        }

        if (activeSessionService.tieneSesionActiva(usuario.getId())) {
            twoFactorChallengeService.marcarVerificado(request.getChallengeId());
            return LoginResponseDto.builder()
                    .requiereConfirmacionSesion(true)
                    .challengeId(request.getChallengeId())
                    .build();
        }

        twoFactorChallengeService.consumir(request.getChallengeId());
        return crearRespuestaAutenticada(usuario);
    }

    @Transactional
    public LoginResponseDto reemplazarSesion(String challengeId) {
        TwoFactorChallengeService.PendingChallenge challenge = twoFactorChallengeService.obtener(challengeId);
        if (!challenge.verificado()) {
            throw new CredencialesInvalidasException("Debe validar el código TOTP antes de reemplazar la sesión.");
        }
        Usuario usuario = usuarioRepository.findById(challenge.usuarioId())
                .orElseThrow(() -> new CredencialesInvalidasException("El reto de autenticación ya no es válido."));
        if (!Boolean.TRUE.equals(usuario.getActivo())
                || (usuario.getCliente() != null && !Boolean.TRUE.equals(usuario.getCliente().getActivo()))) {
            throw new UsuarioInactivoException("El usuario o cliente se encuentra inactivo. Acceso denegado.");
        }

        twoFactorChallengeService.consumir(challengeId);
        activeSessionService.revocar(usuario.getId());
        return crearRespuestaAutenticada(usuario);
    }

    @Transactional
    public void cerrarSesion(String correo) {
        if (correo == null || correo.isBlank()) {
            throw new CredencialesInvalidasException("Se requiere una sesión activa para cerrar sesión.");
        }
        Usuario usuario = usuarioRepository.findByCorreo(correo.trim().toLowerCase())
                .orElseThrow(() -> new CredencialesInvalidasException("La sesión de usuario no es válida."));
        activeSessionService.revocar(usuario.getId());
    }

    @Transactional
    public void solicitarRecuperacionPassword(String correo) {
        if (correo == null || correo.isBlank()) {
            throw new CredencialesInvalidasException("El correo es obligatorio.");
        }
        String correoLimpio = correo.trim().toLowerCase();
        Usuario usuario = usuarioRepository.findByCorreo(correoLimpio).orElse(null);
        if (usuario != null && Boolean.TRUE.equals(usuario.getActivo())) {
            pinService.generarYEnviarPin(correoLimpio, null, "Recuperación de contraseña");
        }
    }

    @Transactional
    public void confirmarRecuperacionPassword(String correo, String codigo, String nuevaPassword) {
        if (correo == null || correo.isBlank() || codigo == null || codigo.isBlank() || nuevaPassword == null || nuevaPassword.isBlank()) {
            throw new CredencialesInvalidasException("Todos los campos son obligatorios.");
        }
        String correoLimpio = correo.trim().toLowerCase();
        Usuario usuario = usuarioRepository.findByCorreo(correoLimpio)
                .orElseThrow(() -> new CredencialesInvalidasException("Usuario no encontrado."));

        if (!Boolean.TRUE.equals(usuario.getActivo())) {
            throw new UsuarioInactivoException("El usuario se encuentra inactivo.");
        }

        pinService.validarPin(correoLimpio, codigo);
        usuario.setPassword(passwordEncoder.encode(nuevaPassword));
        usuarioRepository.save(usuario);
        activeSessionService.revocar(usuario.getId());
        log.info("Contraseña actualizada exitosamente para {}", correoLimpio);
    }

    @Transactional
    public void solicitarRecuperacion2fa(String correo, String password) {
        if (correo == null || correo.isBlank() || password == null || password.isBlank()) {
            throw new CredencialesInvalidasException("El correo y contraseña son obligatorios.");
        }
        String correoLimpio = correo.trim().toLowerCase();
        Usuario usuario = usuarioRepository.findByCorreo(correoLimpio)
                .orElseThrow(() -> new CredencialesInvalidasException("Credenciales inválidas."));

        if (!Boolean.TRUE.equals(usuario.getActivo()) ||
                (usuario.getCliente() != null && !Boolean.TRUE.equals(usuario.getCliente().getActivo()))) {
            throw new UsuarioInactivoException("El usuario o cliente se encuentra inactivo. Acceso denegado.");
        }

        if (!passwordEncoder.matches(password, usuario.getPassword())) {
            throw new CredencialesInvalidasException("Credenciales inválidas.");
        }

        pinService.generarYEnviarPin(correoLimpio, null, "Recuperación de segundo factor (2FA)");
    }

    public void validarCodigoRecuperacionPassword(String correo, String codigo) {
        if (correo == null || correo.isBlank() || codigo == null || codigo.isBlank()) {
            throw new CredencialesInvalidasException("El correo y el código de verificación son obligatorios.");
        }
        String correoLimpio = correo.trim().toLowerCase();
        Usuario usuario = usuarioRepository.findByCorreo(correoLimpio)
                .orElseThrow(() -> new CredencialesInvalidasException("No existe un usuario activo con ese correo."));
        if (!Boolean.TRUE.equals(usuario.getActivo())) {
            throw new UsuarioInactivoException("El usuario se encuentra inactivo.");
        }
        pinService.verificarPinSinConsumir(correoLimpio, codigo);
    }

    @Transactional
    public LoginResponseDto confirmarRecuperacion2fa(String correo, String codigo) {
        if (correo == null || correo.isBlank() || codigo == null || codigo.isBlank()) {
            throw new CredencialesInvalidasException("El correo y código son obligatorios.");
        }
        String correoLimpio = correo.trim().toLowerCase();
        Usuario usuario = usuarioRepository.findByCorreo(correoLimpio)
                .orElseThrow(() -> new CredencialesInvalidasException("Usuario no encontrado."));

        if (!Boolean.TRUE.equals(usuario.getActivo())) {
            throw new UsuarioInactivoException("El usuario se encuentra inactivo.");
        }

        pinService.validarPin(correoLimpio, codigo);

        usuario.setTotpEnabled(false);
        usuario.setTotpSecret(null);
        usuarioRepository.save(usuario);
        activeSessionService.revocar(usuario.getId());

        String nuevoSecreto = totpService.generarSecreto();
        String challengeId = twoFactorChallengeService.crear(usuario.getId(), nuevoSecreto);
        String provisioningUri = totpService.generarUri(usuario.getCorreo(), nuevoSecreto);

        log.info("Segundo factor 2FA restablecido exitosamente para {}", correoLimpio);
        return LoginResponseDto.builder()
                .requiere2fa(true)
                .configuracion2faRequerida(true)
                .provisioningUri(provisioningUri)
                .challengeId(challengeId)
                .correo(usuario.getCorreo())
                .usuarioId(usuario.getId())
                .build();
    }

    private LoginResponseDto crearRespuestaAutenticada(Usuario usuario) {
        String token = jwtService.generarToken(usuario);
        activeSessionService.registrar(usuario.getId(), jwtService.obtenerIdSesionDesdeToken(token));
        log.info("Autenticación de doble factor completada para el usuario {}", usuario.getId());
        return LoginResponseDto.builder()
                .token(token)
                .tipoToken("Bearer")
                .correo(usuario.getCorreo())
                .usuarioId(usuario.getId())
                .clienteId(usuario.getCliente() != null ? usuario.getCliente().getId() : null)
                .expiracionMs(jwtService.getJwtExpirationMs())
                .build();
    }
}
