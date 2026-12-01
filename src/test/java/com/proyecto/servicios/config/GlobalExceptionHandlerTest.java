package com.proyecto.servicios.config;

import com.proyecto.servicios.exception.banco.GestoPagoRechazoException;
import com.proyecto.servicios.model.GenericDataResponse;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GlobalExceptionHandlerTest {

    @Test
    void rejectedPaymentResponseIncludesReasonProductNoteAndUpc() {
        var exception = new GestoPagoRechazoException(
                "Referencia no válida",
                "UPC123",
                "Recarga de prueba",
                "Consulta la vigencia antes de comprar."
        );

        ResponseEntity<GenericDataResponse<Map<String, String>>> response =
                new GlobalExceptionHandler().manejarRechazoGestoPago(exception);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals("Referencia no válida", response.getBody().getMensaje());
        assertEquals(
                Map.of(
                        "razonRechazo", "Referencia no válida",
                        "upc", "UPC123",
                        "producto", "Recarga de prueba",
                        "leyenda", "Consulta la vigencia antes de comprar."
                ),
                response.getBody().getDatos()
        );
    }
}
