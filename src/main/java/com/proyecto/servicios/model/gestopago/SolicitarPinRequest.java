package com.proyecto.servicios.model.gestopago;

import jakarta.validation.constraints.Email;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SolicitarPinRequest {

    @Email(message = "El formato del correo es inválido.")
    private String correo;

    private BigDecimal monto;

    private String concepto;
}
