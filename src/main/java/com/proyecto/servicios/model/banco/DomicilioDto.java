package com.proyecto.servicios.model.banco;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DomicilioDto {

    @NotBlank(message = "La calle es obligatoria")
    @Size(min = 2, max = 100, message = "La calle debe contener entre 2 y 100 caracteres")
    @Pattern(regexp = "^[a-zA-Z0-9áéíóúÁÉÍÓÚñÑüÜ\\s.,#-]+$", message = "La calle contiene caracteres no permitidos")
    private String calle;

    @NotBlank(message = "El número exterior es obligatorio")
    @Size(min = 1, max = 20, message = "El número exterior debe contener entre 1 y 20 caracteres")
    @Pattern(regexp = "^[a-zA-Z0-9\\s/-]+$", message = "El número exterior solo acepta letras, números, guion o diagonal")
    private String numeroExterior;

    @Size(max = 20, message = "El número interior no puede exceder 20 caracteres")
    @Pattern(regexp = "^[a-zA-Z0-9\\s/-]*$", message = "El número interior solo acepta letras, números, guion o diagonal")
    private String numeroInterior;

    @NotBlank(message = "La colonia es obligatoria")
    @Size(min = 2, max = 2000, message = "La colonia debe contener entre 2 y 2000 caracteres")
    @Pattern(regexp = "^[\\p{L}\\p{M}0-9\\s.,'’()/-]+$", message = "La colonia contiene caracteres no permitidos")
    private String colonia;

    @NotBlank(message = "El municipio es obligatorio")
    @Size(min = 2, max = 100, message = "El municipio debe contener entre 2 y 100 caracteres")
    @Pattern(regexp = "^[\\p{L}\\p{M}0-9\\s.,'’()/-]+$", message = "El municipio solo debe contener letras, números y separadores comunes")
    private String municipio;

    @NotBlank(message = "El estado es obligatorio")
    @Size(min = 2, max = 100, message = "El estado debe contener entre 2 y 100 caracteres")
    @Pattern(regexp = "^[\\p{L}\\p{M}0-9\\s.,'’()/-]+$", message = "El estado contiene caracteres no permitidos")
    private String estado;

    @NotBlank(message = "El código postal es obligatorio")
    @Size(min = 2, max = 12, message = "El código postal debe contener entre 2 y 12 caracteres")
    @Pattern(regexp = "^[A-Za-z0-9][A-Za-z0-9 -]{1,11}$", message = "El código postal contiene caracteres no permitidos")
    private String codigoPostal;

    @NotBlank(message = "El país es obligatorio")
    @Size(min = 2, max = 50, message = "El país debe contener entre 2 y 50 caracteres")
    @Pattern(regexp = "^[\\p{L}\\p{M}0-9][\\p{L}\\p{M}0-9 .,'()&/-]{1,49}$", message = "El país contiene caracteres no permitidos")
    private String pais;
}
