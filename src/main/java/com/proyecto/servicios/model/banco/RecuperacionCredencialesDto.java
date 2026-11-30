package com.proyecto.servicios.model.banco;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

public class RecuperacionCredencialesDto {

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SolicitarPasswordRequest {
        @NotBlank(message = "El correo electrónico es obligatorio.")
        @Email(message = "El formato de correo no es válido.")
        private String correo;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ConfirmarPasswordRequest {
        @NotBlank(message = "El correo electrónico es obligatorio.")
        @Email(message = "El formato de correo no es válido.")
        private String correo;

        @NotBlank(message = "El código PIN de recuperación es obligatorio.")
        @Pattern(regexp = "^\\d{6}$", message = "El código PIN debe ser de 6 dígitos numéricos.")
        private String codigo;

        @NotBlank(message = "La nueva contraseña es obligatoria.")
        @Size(min = 8, max = 64, message = "La contraseña debe tener entre 8 y 64 caracteres.")
        @Pattern(
                regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[@$!%*?&!#%&'()*+,-./:;<=>?@\\[\\]^_`{|}~])[A-Za-z\\d@$!%*?&!#%&'()*+,-./:;<=>?@\\[\\]^_`{|}~]{8,64}$",
                message = "La contraseña debe contener entre 8 y 64 caracteres, al menos una mayúscula, una minúscula, un número y un carácter especial."
        )
        private String nuevaPassword;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SolicitarRecuperar2faRequest {
        @NotBlank(message = "El correo electrónico es obligatorio.")
        @Email(message = "El formato de correo no es válido.")
        private String correo;

        @NotBlank(message = "La contraseña es obligatoria para verificar identidad.")
        private String password;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ConfirmarRecuperar2faRequest {
        @NotBlank(message = "El correo electrónico es obligatorio.")
        @Email(message = "El formato de correo no es válido.")
        private String correo;

        @NotBlank(message = "El código PIN de recuperación es obligatorio.")
        @Pattern(regexp = "^\\d{6}$", message = "El código PIN debe ser de 6 dígitos numéricos.")
        private String codigo;
    }
}
