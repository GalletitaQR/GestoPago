package com.proyecto.servicios.model.gestopago;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Respuesta de generación y envío de PIN de autorización")
public class PinSolicitadoResponseDto {

    @Schema(description = "Correo al que fue enviado el PIN (enmascarado para seguridad)", example = "cl****e@correo.com")
    private String correoDestino;

    @Schema(description = "Tiempo de validez del PIN en segundos", example = "300")
    private Integer expiraEnSegundos;

    @Schema(description = "Mensaje informativo", example = "El código PIN de autorización fue enviado exitosamente a su correo registrado.")
    private String mensaje;
}
