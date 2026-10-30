package com.proyecto.servicios.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.proyecto.servicios.client.GestoPagoTransaccionClient;
import com.proyecto.servicios.config.security.SecurityHelper;
import com.proyecto.servicios.entity.banco.Cliente;
import com.proyecto.servicios.entity.banco.Cuenta;
import com.proyecto.servicios.entity.banco.EstatusCuenta;
import com.proyecto.servicios.entity.banco.Usuario;
import com.proyecto.servicios.entity.gestopago.GestoPagoProducto;
import com.proyecto.servicios.entity.gestopago.GestoPagoTransaccion;
import com.proyecto.servicios.exception.banco.ReglaNegocioException;
import com.proyecto.servicios.model.gestopago.CompraResponseDto;
import com.proyecto.servicios.model.gestopago.CompraServicioRequest;
import com.proyecto.servicios.repositorys.banco.CuentaRepository;
import com.proyecto.servicios.repositorys.banco.UsuarioRepository;
import com.proyecto.servicios.repositorys.gestopago.GestoPagoProductoRepository;
import com.proyecto.servicios.repositorys.gestopago.GestoPagoTransaccionRepository;
import com.proyecto.servicios.service.banco.CuentaService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Pruebas Unitarias - GestoPagoCompraService (Flujo Paso a Paso)")
class GestoPagoCompraServiceTest {

    @Mock
    private SecurityHelper securityHelper;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private CuentaRepository cuentaRepository;

    @Mock
    private CuentaService cuentaService;

    @Mock
    private GestoPagoProductoRepository productoRepository;

    @Mock
    private GestoPagoTokenService tokenService;

    @Mock
    private GestoPagoTransaccionClient transaccionClient;

    @Mock
    private GestoPagoTransaccionRepository transaccionRepository;

    @Mock
    private PinAutorizacionService pinService;

    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();

    @InjectMocks
    private GestoPagoCompraService compraService;

    private Usuario usuario;
    private Cliente cliente;
    private Cuenta cuenta;
    private CompraServicioRequest request;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(compraService, "aesKey", "R2VzdG9QYWdvS2V5MjAyNg==");
        ReflectionTestUtils.setField(compraService, "aesIv", "R2VzdG9QYWdvSVZfMjAyNg==");
        ReflectionTestUtils.setField(compraService, "apiKey", "test-api-key");
        ReflectionTestUtils.setField(compraService, "unidadDefault", "SucursalCentro");
        ReflectionTestUtils.setField(compraService, "mockMode", false);

        cliente = Cliente.builder()
                .id(1L)
                .nombre("Juan")
                .apellidoPaterno("Perez")
                .correo("juan.perez@banco.com")
                .telefonoMovil("5512345678")
                .build();

        usuario = Usuario.builder()
                .id(1L)
                .correo("juan.perez@banco.com")
                .cliente(cliente)
                .activo(true)
                .build();

        cuenta = Cuenta.builder()
                .id(1L)
                .numeroCuenta("74201234567890")
                .saldo(new BigDecimal("500.00"))
                .estatus(EstatusCuenta.ACTIVA)
                .cliente(cliente)
                .build();

        request = CompraServicioRequest.builder()
                .idProducto(123)
                .idServicio(456)
                .telefono("5512345678")
                .referencia("REF123456")
                .monto(new BigDecimal("100.00"))
                .pin("123456")
                .upc("UPC789")
                .unidad("SucursalCentro")
                .build();
    }

    @Test
    @DisplayName("Paso a Paso Exitoso: Sesión activa -> Cuenta activa -> Saldo ok -> 2FA validado -> Token ok -> Firma AES -> sendTx.do -> Débito")
    void testProcesarCompraExitosa() {
        when(securityHelper.obtenerCorreoAutenticado()).thenReturn("juan.perez@banco.com");
        when(usuarioRepository.findByCorreo("juan.perez@banco.com")).thenReturn(Optional.of(usuario));
        when(cuentaRepository.findByClienteId(1L)).thenReturn(List.of(cuenta));
        when(productoRepository.findById(123)).thenReturn(Optional.empty());
        when(productoRepository.findByCodigoProducto("123")).thenReturn(Optional.empty());
        doNothing().when(pinService).validarPin("juan.perez@banco.com", "123456");
        when(tokenService.obtenerBearerTokenValido()).thenReturn("mock-bearer-token");

        String respuestaGestoPagoJson = "{\"codigo\":200,\"mensaje\":\"Transaccion Exitosa\",\"folio\":\"TX-9999\"}";
        when(transaccionClient.sendTx(eq("Bearer mock-bearer-token"), eq("application/json"), anyString(), eq("test-api-key"), any()))
                .thenReturn(respuestaGestoPagoJson);

        Cuenta cuentaDebitada = Cuenta.builder()
                .id(1L)
                .numeroCuenta("74201234567890")
                .saldo(new BigDecimal("400.00"))
                .estatus(EstatusCuenta.ACTIVA)
                .build();
        when(cuentaService.debitarSaldo("74201234567890", new BigDecimal("100.00"))).thenReturn(cuentaDebitada);

        CompraResponseDto resultado = compraService.procesarCompra(request);

        assertNotNull(resultado);
        assertEquals("74201234567890", resultado.getNumeroCuenta());
        assertEquals(new BigDecimal("500.00"), resultado.getSaldoAnterior());
        assertEquals(new BigDecimal("100.00"), resultado.getMontoDebitado());
        assertEquals(new BigDecimal("400.00"), resultado.getNuevoSaldo());
        assertEquals("EXITOSA", resultado.getEstatus());
        assertNotNull(resultado.getFirmaAes());
        assertNotNull(resultado.getHoraLocal());

        verify(pinService).validarPin("juan.perez@banco.com", "123456");
        verify(tokenService).obtenerBearerTokenValido();
        verify(transaccionClient).sendTx(anyString(), anyString(), anyString(), anyString(), any());
        verify(cuentaService).debitarSaldo("74201234567890", new BigDecimal("100.00"));
        verify(transaccionRepository).save(any(GestoPagoTransaccion.class));
    }

    @Test
    @DisplayName("Paso 1 - Debe fallar por saldo insuficiente y no consumir GestoPago ni debitar cuenta")
    void testProcesarCompraSaldoInsuficiente() {
        cuenta.setSaldo(new BigDecimal("50.00")); // Saldo $50 < Monto $100

        when(securityHelper.obtenerCorreoAutenticado()).thenReturn("juan.perez@banco.com");
        when(usuarioRepository.findByCorreo("juan.perez@banco.com")).thenReturn(Optional.of(usuario));
        when(cuentaRepository.findByClienteId(1L)).thenReturn(List.of(cuenta));
        when(productoRepository.findById(123)).thenReturn(Optional.empty());
        when(productoRepository.findByCodigoProducto("123")).thenReturn(Optional.empty());

        ReglaNegocioException ex = assertThrows(ReglaNegocioException.class, () ->
                compraService.procesarCompra(request)
        );

        assertTrue(ex.getMessage().contains("Saldo insuficiente"));
        verifyNoInteractions(pinService);
        verifyNoInteractions(tokenService);
        verifyNoInteractions(transaccionClient);
        verify(cuentaService, never()).debitarSaldo(anyString(), any());
    }

    @Test
    @DisplayName("Paso 1 - Debe fallar si la cuenta está INACTIVA o BLOQUEADA")
    void testProcesarCompraCuentaInactiva() {
        cuenta.setEstatus(EstatusCuenta.BLOQUEADA);

        when(securityHelper.obtenerCorreoAutenticado()).thenReturn("juan.perez@banco.com");
        when(usuarioRepository.findByCorreo("juan.perez@banco.com")).thenReturn(Optional.of(usuario));
        when(cuentaRepository.findByClienteId(1L)).thenReturn(List.of(cuenta));

        ReglaNegocioException ex = assertThrows(ReglaNegocioException.class, () ->
                compraService.procesarCompra(request)
        );

        assertTrue(ex.getMessage().contains("no está disponible") || ex.getMessage().contains("no posee cuentas bancarias en estatus ACTIVA"));
        verifyNoInteractions(pinService);
        verifyNoInteractions(tokenService);
        verifyNoInteractions(transaccionClient);
    }

    @Test
    @DisplayName("Paso 1.6 - Debe fallar si el PIN 2FA es incorrecto")
    void testProcesarCompraPinInvalido() {
        when(securityHelper.obtenerCorreoAutenticado()).thenReturn("juan.perez@banco.com");
        when(usuarioRepository.findByCorreo("juan.perez@banco.com")).thenReturn(Optional.of(usuario));
        when(cuentaRepository.findByClienteId(1L)).thenReturn(List.of(cuenta));
        when(productoRepository.findById(123)).thenReturn(Optional.empty());
        when(productoRepository.findByCodigoProducto("123")).thenReturn(Optional.empty());

        doThrow(new ReglaNegocioException("El PIN de autorización ingresado es incorrecto."))
                .when(pinService).validarPin("juan.perez@banco.com", "123456");

        ReglaNegocioException ex = assertThrows(ReglaNegocioException.class, () ->
                compraService.procesarCompra(request)
        );

        assertEquals("El PIN de autorización ingresado es incorrecto.", ex.getMessage());
        verifyNoInteractions(tokenService);
        verifyNoInteractions(transaccionClient);
        verify(cuentaService, never()).debitarSaldo(anyString(), any());
    }

    @Test
    @DisplayName("Paso 4 - Si GestoPago falla con error de comunicación, NO se debita la cuenta bancaria")
    void testProcesarCompraFalloGestoPagoNoDebitaSaldo() {
        when(securityHelper.obtenerCorreoAutenticado()).thenReturn("juan.perez@banco.com");
        when(usuarioRepository.findByCorreo("juan.perez@banco.com")).thenReturn(Optional.of(usuario));
        when(cuentaRepository.findByClienteId(1L)).thenReturn(List.of(cuenta));
        when(productoRepository.findById(123)).thenReturn(Optional.empty());
        when(productoRepository.findByCodigoProducto("123")).thenReturn(Optional.empty());
        doNothing().when(pinService).validarPin("juan.perez@banco.com", "123456");
        when(tokenService.obtenerBearerTokenValido()).thenReturn("mock-bearer-token");

        when(transaccionClient.sendTx(anyString(), anyString(), anyString(), anyString(), any()))
                .thenThrow(new RuntimeException("Connection timed out"));

        ReglaNegocioException ex = assertThrows(ReglaNegocioException.class, () ->
                compraService.procesarCompra(request)
        );

        assertTrue(ex.getMessage().contains("No se pudo completar la transacción con GestoPago"));
        verify(cuentaService, never()).debitarSaldo(anyString(), any());
        verify(transaccionRepository).save(argThat(tx -> "ERROR_COMUNICACION".equals(tx.getEstatus())));
    }

    @Test
    @DisplayName("Paso 4 - Si el carrier no responde (NUM_AUTORIZACION=-1 en XML), NO se debita saldo y se registra como RECHAZADA")
    void testProcesarCompraRechazoCarrierNoDebitaSaldo() {
        when(securityHelper.obtenerCorreoAutenticado()).thenReturn("juan.perez@banco.com");
        when(usuarioRepository.findByCorreo("juan.perez@banco.com")).thenReturn(Optional.of(usuario));
        when(cuentaRepository.findByClienteId(1L)).thenReturn(List.of(cuenta));
        when(productoRepository.findById(123)).thenReturn(Optional.empty());
        when(productoRepository.findByCodigoProducto("123")).thenReturn(Optional.empty());
        doNothing().when(pinService).validarPin("juan.perez@banco.com", "123456");
        when(tokenService.obtenerBearerTokenValido()).thenReturn("mock-bearer-token");

        String xmlRechazoCarrier = "<?xml version='1.0' encoding='UTF-8'?>" +
                "<AUTORIZACION>" +
                " <NUM_AUTORIZACION>-1</NUM_AUTORIZACION>" +
                " <CODIGO_MENSAJE>03</CODIGO_MENSAJE>" +
                " <MENSAJE>Por el momento el carrier no responde, favor de intentar mas tarde.</MENSAJE>" +
                "</AUTORIZACION>";

        when(transaccionClient.sendTx(anyString(), anyString(), anyString(), anyString(), any()))
                .thenReturn(xmlRechazoCarrier);

        ReglaNegocioException ex = assertThrows(ReglaNegocioException.class, () ->
                compraService.procesarCompra(request)
        );

        assertTrue(ex.getMessage().contains("Por el momento el carrier no responde"));
        verify(cuentaService, never()).debitarSaldo(anyString(), any());
        verify(transaccionRepository).save(argThat(tx -> "RECHAZADA".equals(tx.getEstatus())));
    }

    @Test
    @DisplayName("Paso 4 - Si GestoPago autoriza exitosamente con XML positivo, SÍ se debita el saldo bancario")
    void testProcesarCompraAutorizacionXmlExitosa() {
        when(securityHelper.obtenerCorreoAutenticado()).thenReturn("juan.perez@banco.com");
        when(usuarioRepository.findByCorreo("juan.perez@banco.com")).thenReturn(Optional.of(usuario));
        when(cuentaRepository.findByClienteId(1L)).thenReturn(List.of(cuenta));
        when(productoRepository.findById(123)).thenReturn(Optional.empty());
        when(productoRepository.findByCodigoProducto("123")).thenReturn(Optional.empty());
        doNothing().when(pinService).validarPin("juan.perez@banco.com", "123456");
        when(tokenService.obtenerBearerTokenValido()).thenReturn("mock-bearer-token");

        String xmlExitoso = "<?xml version='1.0' encoding='UTF-8'?>" +
                "<AUTORIZACION>" +
                " <NUM_AUTORIZACION>837192</NUM_AUTORIZACION>" +
                " <CODIGO_MENSAJE>00</CODIGO_MENSAJE>" +
                " <MENSAJE>Transaccion Exitosa</MENSAJE>" +
                "</AUTORIZACION>";

        when(transaccionClient.sendTx(anyString(), anyString(), anyString(), anyString(), any()))
                .thenReturn(xmlExitoso);

        Cuenta cuentaDebitada = Cuenta.builder()
                .id(1L)
                .numeroCuenta("74201234567890")
                .saldo(new BigDecimal("400.00"))
                .estatus(EstatusCuenta.ACTIVA)
                .build();
        when(cuentaService.debitarSaldo("74201234567890", new BigDecimal("100.00"))).thenReturn(cuentaDebitada);

        CompraResponseDto resultado = compraService.procesarCompra(request);

        assertNotNull(resultado);
        assertEquals("EXITOSA", resultado.getEstatus());
        assertEquals(new BigDecimal("400.00"), resultado.getNuevoSaldo());
        verify(cuentaService).debitarSaldo("74201234567890", new BigDecimal("100.00"));
        verify(transaccionRepository).save(argThat(tx -> "EXITOSA".equals(tx.getEstatus())));
    }
}
