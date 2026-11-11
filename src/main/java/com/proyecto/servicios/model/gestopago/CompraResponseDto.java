package com.proyecto.servicios.model.gestopago;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompraResponseDto {

    private String numeroCuenta;
    private BigDecimal saldoAnterior;
    private BigDecimal montoDebitado;
    private BigDecimal nuevoSaldo;
    private String upc;
    private String horaLocal;
    private String firmaAes;
    private String estatus;
    private Object respuestaGestoPago;
}
