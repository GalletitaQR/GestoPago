package com.proyecto.servicios.model.banco;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LoginResponseDto {

    private String token;
    @Builder.Default
    private String tipoToken = "Bearer";
    private String correo;
    private Long usuarioId;
    private Long clienteId;
    private long expiracionMs;
    @Builder.Default
    private boolean requiere2fa = false;
    @Builder.Default
    private boolean configuracion2faRequerida = false;
    @Builder.Default
    private boolean requiereConfirmacionSesion = false;
    private String challengeId;
    private String provisioningUri;
}
