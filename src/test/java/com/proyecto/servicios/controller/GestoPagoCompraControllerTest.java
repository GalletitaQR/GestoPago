package com.proyecto.servicios.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.proyecto.servicios.config.security.JwtService;
import com.proyecto.servicios.config.security.SecurityHelper;
import com.proyecto.servicios.model.gestopago.CompraResponseDto;
import com.proyecto.servicios.model.gestopago.CompraServicioRequest;
import com.proyecto.servicios.model.gestopago.PinSolicitadoResponseDto;
import com.proyecto.servicios.model.gestopago.SolicitarPinRequest;
import com.proyecto.servicios.repositorys.banco.UsuarioRepository;
import com.proyecto.servicios.service.GestoPagoCompraService;
import com.proyecto.servicios.service.PinAutorizacionService;
import com.proyecto.servicios.service.banco.ActiveSessionService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(GestoPagoCompraController.class)
@AutoConfigureMockMvc(addFilters = false)
@DisplayName("Pruebas del Controlador - GestoPagoCompraController")
class GestoPagoCompraControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private GestoPagoCompraService compraService;

    @MockBean
    private PinAutorizacionService pinService;

    @MockBean
    private SecurityHelper securityHelper;

    @MockBean
    private JwtService jwtService;

    @MockBean
    private UsuarioRepository usuarioRepository;

    @MockBean
    private com.proyecto.servicios.repositorys.banco.CuentaRepository cuentaRepository;

    @MockBean
    private ActiveSessionService activeSessionService;

    @Test
    @DisplayName("POST /api/gestopago/compra/solicitar-pin - Debe generar y enviar PIN exitosamente")
    void testSolicitarPinExitoso() throws Exception {
        SolicitarPinRequest request = SolicitarPinRequest.builder()
                .correo("cliente@banco.com")
                .monto(new BigDecimal("100.00"))
                .concepto("Recarga")
                .build();

        PinSolicitadoResponseDto responseDto = PinSolicitadoResponseDto.builder()
                .correoDestino("cl****e@banco.com")
                .expiraEnSegundos(300)
                .mensaje("Código PIN enviado exitosamente")
                .build();

        when(pinService.generarYEnviarPin(any(), any(), any())).thenReturn(responseDto);

        mockMvc.perform(post("/api/gestopago/compra/solicitar-pin")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.codigo").value(200))
                .andExpect(jsonPath("$.datos.correoDestino").value("cl****e@banco.com"))
                .andExpect(jsonPath("$.datos.expiraEnSegundos").value(300));
    }

    @Test
    @DisplayName("POST /api/gestopago/compra/ejecutar - Debe ejecutar la compra y responder 200 con CompraResponseDto")
    void testEjecutarCompraExitosa() throws Exception {
        CompraServicioRequest request = CompraServicioRequest.builder()
                .idProducto(123)
                .idServicio(456)
                .telefono("5512345678")
                .referencia("REF123456")
                .monto(new BigDecimal("100.00"))
                .pin("654321")
                .numeroCuenta("74201234567890")
                .build();

        CompraResponseDto responseDto = CompraResponseDto.builder()
                .numeroCuenta("74201234567890")
                .saldoAnterior(new BigDecimal("500.00"))
                .montoDebitado(new BigDecimal("100.00"))
                .nuevoSaldo(new BigDecimal("400.00"))
                .upc("UPC789")
                .horaLocal("20261019183600")
                .firmaAes("AES_ENCRYPTED_SIGNATURE==")
                .estatus("EXITOSA")
                .build();

        when(compraService.procesarCompra(any(CompraServicioRequest.class))).thenReturn(responseDto);

        mockMvc.perform(post("/api/gestopago/compra/ejecutar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.codigo").value(200))
                .andExpect(jsonPath("$.datos.numeroCuenta").value("74201234567890"))
                .andExpect(jsonPath("$.datos.montoDebitado").value(100.00))
                .andExpect(jsonPath("$.datos.nuevoSaldo").value(400.00))
                .andExpect(jsonPath("$.datos.estatus").value("EXITOSA"));
    }

    @Test
    @DisplayName("POST /api/gestopago/compra/ejecutar - Debe retornar 400 si faltan campos obligatorios como el PIN")
    void testEjecutarCompraSinPinRetorna400() throws Exception {
        CompraServicioRequest request = CompraServicioRequest.builder()
                .idProducto(123)
                .idServicio(456)
                .telefono("5512345678")
                .referencia("REF123456")
                .monto(new BigDecimal("100.00"))
                .pin(null)
                .build();

        mockMvc.perform(post("/api/gestopago/compra/ejecutar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }
}
