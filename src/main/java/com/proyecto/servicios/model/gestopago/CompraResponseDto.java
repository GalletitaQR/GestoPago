package com.proyecto.servicios.model.gestopago;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Detalle del resultado de la compra y pago de servicio")
public class CompraResponseDto {

    @Schema(description = "Número de cuenta bancaria debitada", example = "74201234567890")
    private String numeroCuenta;

    @Schema(description = "Saldo anterior antes de aplicar el débito", example = "500.00")
    private BigDecimal saldoAnterior;

    @Schema(description = "Monto debitado por el pago del servicio", example = "100.00")
    private BigDecimal montoDebitado;

    @Schema(description = "Nuevo saldo disponible en la cuenta bancaria", example = "400.00")
    private BigDecimal nuevoSaldo;

    @Schema(description = "Identificador único de operación UPC", example = "UPC789")
    private String upc;

    @Schema(description = "Timestamp de la operación en formato yyyyMMddHHmmss", example = "20261019183600")
    private String horaLocal;

    @Schema(description = "Firma o cifrado AES generado para la transacción", example = "xY9+3kd0...==")
    private String firmaAes;

    @Schema(description = "Estatus de la transacción", example = "EXITOSA")
    private String estatus;

    @Schema(description = "Respuesta o folio devuelto por la plataforma GestoPago")
    private Object respuestaGestoPago;
}
