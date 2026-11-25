package com.proyecto.servicios.service.banco;

import com.proyecto.servicios.config.security.JwtService;
import com.proyecto.servicios.entity.banco.Cliente;
import com.proyecto.servicios.entity.banco.Usuario;
import com.proyecto.servicios.exception.banco.CredencialesInvalidasException;
import com.proyecto.servicios.exception.banco.UsuarioInactivoException;
import com.proyecto.servicios.model.banco.LoginRequestDto;
import com.proyecto.servicios.model.banco.LoginResponseDto;
import com.proyecto.servicios.model.banco.TwoFactorVerificationRequest;
import com.proyecto.servicios.repositorys.banco.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    @Mock
    private TotpService totpService;

    @Mock
    private TwoFactorChallengeService twoFactorChallengeService;

    @Mock
    private ActiveSessionService activeSessionService;

    @InjectMocks
    private AuthService authService;

    private Usuario usuarioActivo;
    private Cliente clienteActivo;
    private LoginRequestDto loginDto;

    @BeforeEach
    void setUp() {
        clienteActivo = Cliente.builder()
                .id(1L)
                .nombre("Juan")
                .activo(true)
                .build();

        usuarioActivo = Usuario.builder()
                .id(10L)
                .correo("juan@example.com")
                .password("$2a$10$encodedPassword")
                .activo(true)
                .cliente(clienteActivo)
                .build();

        loginDto = LoginRequestDto.builder()
                .correo("juan@example.com")
                .password("Password123!")
                .build();
    }

    @Test
    @DisplayName("Debe solicitar el segundo factor después de validar las credenciales")
    void login_Exitoso() {
        when(usuarioRepository.findByCorreo("juan@example.com")).thenReturn(Optional.of(usuarioActivo));
        when(passwordEncoder.matches("Password123!", "$2a$10$encodedPassword")).thenReturn(true);
        when(totpService.generarSecreto()).thenReturn("JBSWY3DPEHPK3PXP");
        when(totpService.generarUri("juan@example.com", "JBSWY3DPEHPK3PXP"))
                .thenReturn("otpauth://totp/GestoPago:juan%40example.com");
        when(twoFactorChallengeService.crear(10L, "JBSWY3DPEHPK3PXP")).thenReturn("challenge-id");

        LoginResponseDto response = authService.login(loginDto);

        assertNotNull(response);
        assertTrue(response.isRequiere2fa());
        assertTrue(response.isConfiguracion2faRequerida());
        assertEquals("challenge-id", response.getChallengeId());
        assertEquals("otpauth://totp/GestoPago:juan%40example.com", response.getProvisioningUri());
        assertNull(response.getToken());
    }

    @Test
    @DisplayName("Debe emitir JWT después de validar el código TOTP")
    void verificar2fa_Exitoso() {
        usuarioActivo.setTotpEnabled(true);
        usuarioActivo.setTotpSecret("encrypted-secret");
        when(twoFactorChallengeService.obtener("challenge-id"))
                .thenReturn(new TwoFactorChallengeService.PendingChallenge(10L, "JBSWY3DPEHPK3PXP", 9999999999L));
        when(usuarioRepository.findById(10L)).thenReturn(Optional.of(usuarioActivo));
        when(totpService.validarCodigo("JBSWY3DPEHPK3PXP", "123456")).thenReturn(true);
        when(activeSessionService.tieneSesionActiva(10L)).thenReturn(false);
        when(jwtService.generarToken(usuarioActivo)).thenReturn("mocked-jwt-token-12345");
        when(jwtService.obtenerIdSesionDesdeToken("mocked-jwt-token-12345")).thenReturn("session-id");
        when(jwtService.getJwtExpirationMs()).thenReturn(86400000L);

        TwoFactorVerificationRequest request = new TwoFactorVerificationRequest();
        request.setChallengeId("challenge-id");
        request.setCodigo("123456");

        LoginResponseDto response = authService.verificar2fa(request);

        assertEquals("mocked-jwt-token-12345", response.getToken());
        assertFalse(response.isRequiere2fa());
        verify(twoFactorChallengeService).consumir("challenge-id");
        verify(activeSessionService).registrar(10L, "session-id");
    }

    @Test
    @DisplayName("Debe pedir confirmación antes de reemplazar una sesión existente")
    void verificar2fa_SesionActivaSolicitaConfirmacion() {
        usuarioActivo.setTotpEnabled(true);
        when(twoFactorChallengeService.obtener("challenge-id"))
                .thenReturn(new TwoFactorChallengeService.PendingChallenge(10L, "JBSWY3DPEHPK3PXP", 9999999999L));
        when(usuarioRepository.findById(10L)).thenReturn(Optional.of(usuarioActivo));
        when(totpService.validarCodigo("JBSWY3DPEHPK3PXP", "123456")).thenReturn(true);
        when(activeSessionService.tieneSesionActiva(10L)).thenReturn(true);

        TwoFactorVerificationRequest request = new TwoFactorVerificationRequest();
        request.setChallengeId("challenge-id");
        request.setCodigo("123456");

        LoginResponseDto response = authService.verificar2fa(request);

        assertTrue(response.isRequiereConfirmacionSesion());
        assertEquals("challenge-id", response.getChallengeId());
        assertNull(response.getToken());
        verify(twoFactorChallengeService).marcarVerificado("challenge-id");
        verify(twoFactorChallengeService, never()).consumir("challenge-id");
    }

    @Test
    @DisplayName("Debe reemplazar la sesión solo con un reto TOTP ya validado")
    void reemplazarSesion_RevocaLaAnteriorYEmiteUnTokenNuevo() {
        when(twoFactorChallengeService.obtener("challenge-id"))
                .thenReturn(new TwoFactorChallengeService.PendingChallenge(
                        10L, "JBSWY3DPEHPK3PXP", 9999999999L, true));
        when(usuarioRepository.findById(10L)).thenReturn(Optional.of(usuarioActivo));
        when(jwtService.generarToken(usuarioActivo)).thenReturn("new-session-token");
        when(jwtService.obtenerIdSesionDesdeToken("new-session-token")).thenReturn("new-session-id");
        when(jwtService.getJwtExpirationMs()).thenReturn(86400000L);

        LoginResponseDto response = authService.reemplazarSesion("challenge-id");

        assertEquals("new-session-token", response.getToken());
        verify(twoFactorChallengeService).consumir("challenge-id");
        verify(activeSessionService).revocar(10L);
        verify(activeSessionService).registrar(10L, "new-session-id");
    }

    @Test
    @DisplayName("Debe lanzar CredencialesInvalidasException cuando el correo no existe")
    void login_CorreoNoExiste_LanzaExcepcion() {
        when(usuarioRepository.findByCorreo("inexistente@example.com")).thenReturn(Optional.empty());

        loginDto.setCorreo("inexistente@example.com");

        assertThrows(CredencialesInvalidasException.class, () -> authService.login(loginDto));
    }

    @Test
    @DisplayName("Debe lanzar CredencialesInvalidasException cuando la contraseña es incorrecta")
    void login_PasswordIncorrecto_LanzaExcepcion() {
        when(usuarioRepository.findByCorreo("juan@example.com")).thenReturn(Optional.of(usuarioActivo));
        when(passwordEncoder.matches("WrongPass123!", "$2a$10$encodedPassword")).thenReturn(false);

        loginDto.setPassword("WrongPass123!");

        assertThrows(CredencialesInvalidasException.class, () -> authService.login(loginDto));
    }

    @Test
    @DisplayName("Debe lanzar UsuarioInactivoException cuando el usuario está inactivo")
    void login_UsuarioInactivo_LanzaExcepcion() {
        usuarioActivo.setActivo(false);
        when(usuarioRepository.findByCorreo("juan@example.com")).thenReturn(Optional.of(usuarioActivo));

        assertThrows(UsuarioInactivoException.class, () -> authService.login(loginDto));
    }

    @Test
    @DisplayName("Debe lanzar UsuarioInactivoException cuando el cliente asociado está inactivo")
    void login_ClienteInactivo_LanzaExcepcion() {
        clienteActivo.setActivo(false);
        when(usuarioRepository.findByCorreo("juan@example.com")).thenReturn(Optional.of(usuarioActivo));

        assertThrows(UsuarioInactivoException.class, () -> authService.login(loginDto));
    }
}
