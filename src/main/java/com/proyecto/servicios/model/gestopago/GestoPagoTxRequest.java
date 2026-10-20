package com.proyecto.servicios.model.gestopago;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GestoPagoTxRequest {

    @NotNull(message = "idProducto es obligatorio")
    @JsonProperty("idProducto")
    private Integer idProducto;

    @NotNull(message = "idServicio es obligatorio")
    @JsonProperty("idServicio")
    private Integer idServicio;

    @NotBlank(message = "telefono es obligatorio")
    @Size(min = 10, max = 20, message = "telefono debe tener entre 10 y 20 caracteres")
    @JsonProperty("telefono")
    private String telefono;

    @NotBlank(message = "horaLocal es obligatoria")
    @Size(max = 15, message = "horaLocal debe tener formato yyyyMMddHHmmss")
    @JsonProperty("horaLocal")
    private String horaLocal;

    @NotBlank(message = "referencia es obligatoria")
    @Size(min = 1, max = 100, message = "referencia debe tener entre 1 y 100 caracteres")
    @JsonProperty("referencia")
    private String referencia;

    @NotNull(message = "montoPago es obligatorio")
    @Positive(message = "montoPago debe ser mayor a cero")
    @JsonProperty("montoPago")
    private Double montoPago;

    @NotBlank(message = "upc es obligatorio")
    @Size(max = 15, message = "upc no puede exceder 15 caracteres")
    @JsonProperty("upc")
    private String upc;

    @NotBlank(message = "unidad es obligatoria")
    @Size(max = 25, message = "unidad no puede exceder 25 caracteres")
    @JsonProperty("unidad")
    private String unidad;
}
