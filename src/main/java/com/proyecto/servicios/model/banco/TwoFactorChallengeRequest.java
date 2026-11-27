package com.proyecto.servicios.model.banco;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class TwoFactorChallengeRequest {

    @NotBlank(message = "El identificador del reto es obligatorio")
    @Size(max = 64, message = "El identificador del reto no es válido")
    private String challengeId;
}
