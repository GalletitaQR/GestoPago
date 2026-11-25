package com.proyecto.servicios.model.banco;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class TwoFactorVerificationRequest {

    @NotBlank(message = "El identificador del reto es obligatorio")
    @Size(max = 64, message = "El identificador del reto no es válido")
    private String challengeId;

    @NotBlank(message = "El código de verificación es obligatorio")
    @Pattern(regexp = "\\d{6}", message = "El código debe contener seis dígitos")
    private String codigo;
}
