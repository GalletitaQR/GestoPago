package com.proyecto.servicios.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.proyecto.servicios.client.GestoPagoTransaccionClient;
import com.proyecto.servicios.config.security.SecurityHelper;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import com.proyecto.servicios.entity.banco.Cliente;
import com.proyecto.servicios.entity.banco.Cuenta;
import com.proyecto.servicios.entity.banco.EstatusCuenta;
import com.proyecto.servicios.entity.banco.Usuario;
import com.proyecto.servicios.entity.gestopago.GestoPagoProducto;
import com.proyecto.servicios.entity.gestopago.GestoPagoTransaccion;
import com.proyecto.servicios.exception.banco.ReglaNegocioException;
import com.proyecto.servicios.exception.banco.GestoPagoRechazoException;
import com.proyecto.servicios.model.gestopago.CompraResponseDto;
import com.proyecto.servicios.model.gestopago.CompraServicioRequest;
import com.proyecto.servicios.repositorys.banco.CuentaRepository;
import com.proyecto.servicios.repositorys.banco.UsuarioRepository;
import com.proyecto.servicios.repositorys.gestopago.GestoPagoProductoRepository;
import com.proyecto.servicios.repositorys.gestopago.GestoPagoTransaccionRepository;
import com.proyecto.servicios.service.banco.CuentaService;
import com.proyecto.servicios.util.AesEncryption;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.util.MultiValueMap;

import java.math.BigDecimal;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Properties;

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

    @Mock
    private JavaMailSender mailSender;

    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();

    @InjectMocks
    private GestoPagoCompraService compraService;

    private Usuario usuario;
    private Cliente cliente;
    private Cuenta cuenta;
    private CompraServicioRequest request;
    private GestoPagoProducto producto;

    @BeforeEach
    void setUp() {
        when(mailSender.createMimeMessage()).thenAnswer(
                invocation -> new MimeMessage(Session.getInstance(new Properties())));
        ReflectionTestUtils.setField(compraService, "aesKey", "HPo7OLqB4Fkk4E2yGOtwqw8H5fHR9kNx67OR4g4UdlA=");
        ReflectionTestUtils.setField(compraService, "aesIv", "p5ldmBPdd/9pjC0bDC/nSg==");
        ReflectionTestUtils.setField(compraService, "apiKey", "test-api-key");
        ReflectionTestUtils.setField(compraService, "unidadDefault", "083");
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

        producto = GestoPagoProducto.builder()
                .codigoProducto("123")
                .nombre("Recarga de prueba")
                .descripcion("Nota informativa de la recarga.")
                .idServicio(456)
                .tipoFront(2)
                .activo(true)
                .precio(new BigDecimal("100.00"))
                .build();
        lenient().when(productoRepository.findByCodigoProducto("123")).thenReturn(Optional.of(producto));
    }

    @Test
    @DisplayName("Paso a Paso Exitoso: Sesión activa -> Cuenta activa -> Saldo ok -> 2FA validado -> Token ok -> Firma AES -> sendTx.do -> Débito")
    void testProcesarCompraExitosa() throws Exception {
        when(securityHelper.obtenerCorreoAutenticado()).thenReturn("juan.perez@banco.com");
        when(usuarioRepository.findByCorreo("juan.perez@banco.com")).thenReturn(Optional.of(usuario));
        when(cuentaRepository.findByClienteId(1L)).thenReturn(List.of(cuenta));
        doNothing().when(pinService).validarPin("juan.perez@banco.com", "123456");
        when(tokenService.obtenerBearerTokenValido()).thenReturn("mock-bearer-token");

        when(transaccionClient.sendTx(eq("Bearer mock-bearer-token"), eq("test-api-key"), any()))
                .thenReturn(xmlRespuestaExitosa());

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

        ArgumentCaptor<MimeMessage> correo = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(correo.capture());
        assertEquals("juan.perez@banco.com", correo.getValue().getAllRecipients()[0].toString());
        String contenidoCorreo = contenidoCorreo(correo.getValue());
        assertTrue(contenidoCorreo.contains("text/html"));
        assertTrue(contenidoCorreo.contains("Compra exitosa"));
        assertTrue(contenidoCorreo.contains("Tel"));
        assertTrue(contenidoCorreo.contains("5512345678"));
        assertTrue(contenidoCorreo.contains("Monto"));
        assertTrue(contenidoCorreo.contains("100.00"));
        assertTrue(contenidoCorreo.contains("Leyenda para realizar reclamos"));
        assertTrue(contenidoCorreo.contains("Nota informativa de la recarga."));
        assertFalse(contenidoCorreo.contains("PIN: 123456"));
        verify(pinService).validarPin("juan.perez@banco.com", "123456");
        verify(tokenService).obtenerBearerTokenValido();
        verify(transaccionClient).sendTx(anyString(), any(), any());
        verify(cuentaService).debitarSaldo("74201234567890", new BigDecimal("100.00"));
        verify(transaccionRepository).save(any(GestoPagoTransaccion.class));
    }

    @Test
    @DisplayName("Paso 1 - Debe fallar por saldo insuficiente y no consumir GestoPago ni debitar cuenta")
    void testProcesarCompraSaldoInsuficiente() throws Exception {
        cuenta.setSaldo(new BigDecimal("50.00"));

        when(securityHelper.obtenerCorreoAutenticado()).thenReturn("juan.perez@banco.com");
        when(usuarioRepository.findByCorreo("juan.perez@banco.com")).thenReturn(Optional.of(usuario));
        when(cuentaRepository.findByClienteId(1L)).thenReturn(List.of(cuenta));

        ReglaNegocioException ex = assertThrows(ReglaNegocioException.class, () ->
                compraService.procesarCompra(request)
        );

        assertTrue(ex.getMessage().contains("Saldo insuficiente"));
        ArgumentCaptor<MimeMessage> correo = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(correo.capture());
        String contenidoCorreo = contenidoCorreo(correo.getValue());
        assertTrue(contenidoCorreo.contains("text/html"));
        assertTrue(contenidoCorreo.contains("RECHAZADA"));
        assertTrue(contenidoCorreo.contains("Saldo insuficiente"));
        assertTrue(contenidoCorreo.contains("74201234567890"));
        assertTrue(contenidoCorreo.contains("Leyenda para realizar reclamos"));
        assertTrue(contenidoCorreo.contains("Nota informativa de la recarga."));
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
        doNothing().when(pinService).validarPin("juan.perez@banco.com", "123456");
        when(tokenService.obtenerBearerTokenValido()).thenReturn("mock-bearer-token");

        when(transaccionClient.sendTx(anyString(), any(), any()))
                .thenThrow(new RuntimeException("Connection timed out"));

        ReglaNegocioException ex = assertThrows(ReglaNegocioException.class, () ->
                compraService.procesarCompra(request)
        );

        assertTrue(ex.getMessage().contains("No se pudo confirmar el resultado de GestoPago"));
        verify(cuentaService, never()).debitarSaldo(anyString(), any());
        verify(transaccionRepository).save(argThat(tx -> "INDETERMINADA".equals(tx.getEstatus())));
    }

    @Test
    @DisplayName("Paso 4 - Si el carrier no responde (NUM_AUTORIZACION=-1 en XML), NO se debita saldo y se registra como RECHAZADA")
    void testProcesarCompraRechazoCarrierNoDebitaSaldo() {
        when(securityHelper.obtenerCorreoAutenticado()).thenReturn("juan.perez@banco.com");
        when(usuarioRepository.findByCorreo("juan.perez@banco.com")).thenReturn(Optional.of(usuario));
        when(cuentaRepository.findByClienteId(1L)).thenReturn(List.of(cuenta));
        doNothing().when(pinService).validarPin("juan.perez@banco.com", "123456");
        when(tokenService.obtenerBearerTokenValido()).thenReturn("mock-bearer-token");

        String xmlRechazoCarrier = "<?xml version='1.0' encoding='UTF-8'?>" +
                "<AUTORIZACION>" +
                " <NUM_AUTORIZACION>-1</NUM_AUTORIZACION>" +
                " <CODIGO_MENSAJE>03</CODIGO_MENSAJE>" +
                " <MENSAJE>Por el momento el carrier no responde, favor de intentar mas tarde.</MENSAJE>" +
                "</AUTORIZACION>";

        when(transaccionClient.sendTx(anyString(), any(), any()))
                .thenReturn(xmlRechazoCarrier);

        ReglaNegocioException ex = assertThrows(ReglaNegocioException.class, () ->
                compraService.procesarCompra(request)
        );

        assertTrue(ex.getMessage().contains("Por el momento el carrier no responde"));
        verify(cuentaService, never()).debitarSaldo(anyString(), any());
        verify(transaccionRepository).save(argThat(tx -> "INDETERMINADA".equals(tx.getEstatus())));
    }

    @Test
    @DisplayName("El rechazo del proveedor incluye su razón, la leyenda y el UPC")
    void testProcesarCompraRechazadaIncluyeContextoDelProducto() {
        when(securityHelper.obtenerCorreoAutenticado()).thenReturn("juan.perez@banco.com");
        when(usuarioRepository.findByCorreo("juan.perez@banco.com")).thenReturn(Optional.of(usuario));
        when(cuentaRepository.findByClienteId(1L)).thenReturn(List.of(cuenta));
        doNothing().when(pinService).validarPin("juan.perez@banco.com", "123456");
        when(tokenService.obtenerBearerTokenValido()).thenReturn("mock-bearer-token");
        when(transaccionClient.sendTx(anyString(), any(), any())).thenReturn(
                "<RESPONSE><ID_TX>-1</ID_TX><NUM_AUTORIZACION>-1</NUM_AUTORIZACION>"
                        + "<MENSAJE><CODIGO>02</CODIGO><TEXTO>Referencia no válida</TEXTO></MENSAJE></RESPONSE>"
        );

        GestoPagoRechazoException exception = assertThrows(
                GestoPagoRechazoException.class,
                () -> compraService.procesarCompra(request)
        );

        assertEquals("UPC789", exception.getUpc());
        assertEquals("Recarga de prueba", exception.getProducto());
        assertEquals("Nota informativa de la recarga.", exception.getLeyenda());
        assertTrue(exception.getMessage().contains("Referencia no válida"));
        verify(cuentaService, never()).debitarSaldo(anyString(), any());
        verify(transaccionRepository).save(argThat(tx ->
                "RECHAZADA".equals(tx.getEstatus()) && "UPC789".equals(tx.getUpc())
        ));
    }

    @Test
    @DisplayName("Paso 4 - Si GestoPago autoriza exitosamente con XML positivo, SÍ se debita el saldo bancario")
    void testProcesarCompraAutorizacionXmlExitosa() {
        when(securityHelper.obtenerCorreoAutenticado()).thenReturn("juan.perez@banco.com");
        when(usuarioRepository.findByCorreo("juan.perez@banco.com")).thenReturn(Optional.of(usuario));
        when(cuentaRepository.findByClienteId(1L)).thenReturn(List.of(cuenta));
        doNothing().when(pinService).validarPin("juan.perez@banco.com", "123456");
        when(tokenService.obtenerBearerTokenValido()).thenReturn("mock-bearer-token");

        String xmlExitoso = "<?xml version='1.0' encoding='UTF-8'?>" +
                "<AUTORIZACION>" +
                " <ID_TX>TX-837192</ID_TX>" +
                " <NUM_AUTORIZACION>837192</NUM_AUTORIZACION>" +
                " <CODIGO_MENSAJE>01</CODIGO_MENSAJE>" +
                " <MENSAJE>Transaccion Exitosa</MENSAJE>" +
                "</AUTORIZACION>";

        when(transaccionClient.sendTx(anyString(), any(), any()))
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

    @Test
    @DisplayName("Una recarga envía los IDs del catálogo y omite referencia y montoPago")
    void testRecargaEnvioSendTxSinReferenciaNiMontoPago() throws Exception {
        producto.setTipoFront(1);
        producto.setPrecio(new BigDecimal("10.00"));
        request.setReferencia(null);
        request.setMonto(new BigDecimal("10.00"));

        when(securityHelper.obtenerCorreoAutenticado()).thenReturn("juan.perez@banco.com");
        when(usuarioRepository.findByCorreo("juan.perez@banco.com")).thenReturn(Optional.of(usuario));
        when(cuentaRepository.findByClienteId(1L)).thenReturn(List.of(cuenta));
        doNothing().when(pinService).validarPin("juan.perez@banco.com", "123456");
        when(tokenService.obtenerBearerTokenValido()).thenReturn("mock-bearer-token");
        when(transaccionClient.sendTx(anyString(), any(), any())).thenAnswer(invocation -> {
            MultiValueMap<String, String> form = invocation.getArgument(2);
            String json = AesEncryption.decrypt(
                    form.getFirst("signed"),
                    "HPo7OLqB4Fkk4E2yGOtwqw8H5fHR9kNx67OR4g4UdlA=",
                    "p5ldmBPdd/9pjC0bDC/nSg=="
            );
            JsonNode payload = objectMapper.readTree(json);
            assertEquals(123, payload.get("idProducto").asInt());
            assertEquals(456, payload.get("idServicio").asInt());
            assertFalse(payload.has("referencia"));
            assertFalse(payload.has("montoPago"));
            return xmlRespuestaExitosa();
        });
        when(cuentaService.debitarSaldo("74201234567890", new BigDecimal("10.00")))
                .thenReturn(Cuenta.builder()
                        .id(1L)
                        .numeroCuenta("74201234567890")
                        .saldo(new BigDecimal("490.00"))
                        .estatus(EstatusCuenta.ACTIVA)
                        .cliente(cliente)
                        .build());

        CompraResponseDto resultado = compraService.procesarCompra(request);

        assertEquals(new BigDecimal("10.00"), resultado.getMontoDebitado());
        verify(transaccionClient).sendTx(anyString(), any(), any());
    }

    @Test
    @DisplayName("Una recarga rechaza una referencia como RECARGA antes de llamar al proveedor")
    void testRecargaRechazaReferencia() {
        producto.setTipoFront(1);
        producto.setPrecio(new BigDecimal("10.00"));
        request.setMonto(new BigDecimal("10.00"));

        when(securityHelper.obtenerCorreoAutenticado()).thenReturn("juan.perez@banco.com");
        when(usuarioRepository.findByCorreo("juan.perez@banco.com")).thenReturn(Optional.of(usuario));
        when(cuentaRepository.findByClienteId(1L)).thenReturn(List.of(cuenta));

        ReglaNegocioException exception = assertThrows(ReglaNegocioException.class,
                () -> compraService.procesarCompra(request));

        assertTrue(exception.getMessage().contains("no envíes referencia"));
        verifyNoInteractions(pinService, tokenService, transaccionClient);
        verify(cuentaService, never()).debitarSaldo(anyString(), any());
    }

    private String xmlRespuestaExitosa() {
        return "<RESPONSE><ID_TX>TX-9999</ID_TX><NUM_AUTORIZACION>837192</NUM_AUTORIZACION>"
                + "<MENSAJE><CODIGO>01</CODIGO><TEXTO>Transaccion Exitosa</TEXTO></MENSAJE></RESPONSE>";
    }

    private String contenidoCorreo(MimeMessage mensaje) throws Exception {
        ByteArrayOutputStream contenido = new ByteArrayOutputStream();
        mensaje.writeTo(contenido);
        return new String(contenido.toByteArray(), StandardCharsets.UTF_8);
    }
}
