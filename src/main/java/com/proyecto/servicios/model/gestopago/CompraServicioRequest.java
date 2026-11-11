package com.proyecto.servicios.model.gestopago;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompraServicioRequest {

    @NotNull(message = "El idProducto es obligatorio.")
    private Integer idProducto;

    @NotNull(message = "El idServicio es obligatorio.")
    private Integer idServicio;

    @NotBlank(message = "El teléfono es obligatorio.")
    @Size(min = 10, max = 20, message = "El teléfono debe tener entre 10 y 20 caracteres.")
    private String telefono;

    @NotBlank(message = "La referencia es obligatoria.")
    @Size(min = 1, max = 100, message = "La referencia debe contener entre 1 y 100 caracteres.")
    private String referencia;

    @Positive(message = "El monto debe ser estrictamente mayor a 0.")
    private BigDecimal monto;

    private String numeroCuenta;

    @NotBlank(message = "El PIN de autorización (2FA) es obligatorio para confirmar la operación.")
    private String pin;

    @Size(max = 15, message = "El upc no puede exceder 15 caracteres.")
    private String upc;

    @Size(max = 25, message = "La unidad no puede exceder 25 caracteres.")
    private String unidad;
}
