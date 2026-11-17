package com.proyecto.servicios.model.gestopago;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonPropertyOrder({"idProducto", "idServicio", "telefono", "horaLocal", "referencia", "montoPago", "upc", "unidad"})
public class GestoPagoTxRequest {

    @JsonProperty("idProducto")
    private Integer idProducto;

    @JsonProperty("idServicio")
    private Integer idServicio;

    @JsonProperty("telefono")
    private String telefono;

    @JsonProperty("horaLocal")
    private String horaLocal;

    @JsonProperty("referencia")
    private String referencia;

    @JsonProperty("montoPago")
    private BigDecimal montoPago;

    @JsonProperty("upc")
    private String upc;

    @JsonProperty("unidad")
    private String unidad;
}
