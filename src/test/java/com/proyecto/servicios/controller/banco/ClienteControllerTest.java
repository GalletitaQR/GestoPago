package com.proyecto.servicios.controller.banco;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.proyecto.servicios.config.GlobalExceptionHandler;
import com.proyecto.servicios.service.banco.ClienteService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Map;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class ClienteControllerTest {

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Mock
    private ClienteService clienteService;

    @InjectMocks
    private ClienteController clienteController;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(clienteController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void validarDisponibilidadCorreo_ReturnsTrueWhenEmailIsFree() throws Exception {
        when(clienteService.correoDisponible("nuevo@example.com")).thenReturn(true);

        mockMvc.perform(post("/clientes/validar-correo")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of("correo", "nuevo@example.com"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.datos").value(true));

        verify(clienteService).correoDisponible("nuevo@example.com");
    }

    @Test
    void validarDisponibilidadCorreo_ReturnsFalseWhenEmailIsTaken() throws Exception {
        when(clienteService.correoDisponible("usado@example.com")).thenReturn(false);

        mockMvc.perform(post("/clientes/validar-correo")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of("correo", "usado@example.com"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.datos").value(false))
                .andExpect(jsonPath("$.mensaje").value("El correo ya está registrado."));
    }

    @Test
    void validarDisponibilidadCorreo_ReturnsBadRequestForInvalidEmail() throws Exception {
        mockMvc.perform(post("/clientes/validar-correo")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of("correo", "correo-invalido"))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void validarDisponibilidadCurp_ReturnsTrueWhenCurpIsFree() throws Exception {
        when(clienteService.curpDisponible("GODE561231HDFRRN09")).thenReturn(true);

        mockMvc.perform(post("/clientes/validar-curp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of("curp", "GODE561231HDFRRN09"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.datos").value(true));
    }

    @Test
    void validarDisponibilidadCurp_ReturnsFalseWhenCurpIsTaken() throws Exception {
        when(clienteService.curpDisponible("GODE561231HDFRRN09")).thenReturn(false);

        mockMvc.perform(post("/clientes/validar-curp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of("curp", "GODE561231HDFRRN09"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.datos").value(false))
                .andExpect(jsonPath("$.mensaje").value("La CURP ya está registrada."));
    }

    @Test
    void validarDisponibilidadCurp_ReturnsBadRequestForInvalidCurp() throws Exception {
        mockMvc.perform(post("/clientes/validar-curp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of("curp", "curp-invalida"))))
                .andExpect(status().isBadRequest());
    }
}
