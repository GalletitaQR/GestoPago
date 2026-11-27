package com.proyecto.servicios.model.gestopago;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PinSolicitadoResponseDto {

    private String correoDestino;
    private Integer expiraEnSegundos;
    private String mensaje;
}
