package com.proyecto.servicios.model.gestopago;

import io.swagger.v3.oas.annotations.media.Schema;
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
@Schema(description = "Solicitud para el envío de PIN de autorización (2FA) por correo")
public class SolicitarPinRequest {

    @Schema(description = "Correo del usuario (opcional si la petición incluye token JWT en Authorization)", example = "cliente@correo.com")
    @Email(message = "El formato del correo es inválido.")
    private String correo;

    @Schema(description = "Monto previsto de la compra o pago para información en el cuerpo del correo", example = "100.00")
    private BigDecimal monto;

    @Schema(description = "Concepto o descripción del producto/servicio", example = "Recarga Telefónica")
    private String concepto;
}
