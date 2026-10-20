package com.proyecto.servicios.model.gestopago;

import io.swagger.v3.oas.annotations.media.Schema;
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
@Schema(description = "Solicitud para compra de recarga o pago de servicio mediante GestoPago")
public class CompraServicioRequest {

    @Schema(description = "ID del producto obtenido de GestoPago (getProductList)", example = "123", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "El idProducto es obligatorio.")
    private Integer idProducto;

    @Schema(description = "ID del servicio obtenido de GestoPago (getProductList)", example = "456", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "El idServicio es obligatorio.")
    private Integer idServicio;

    @Schema(description = "Número telefónico asociado al servicio o recarga (10 a 20 caracteres)", example = "5512345678", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "El teléfono es obligatorio.")
    @Size(min = 10, max = 20, message = "El teléfono debe tener entre 10 y 20 caracteres.")
    private String telefono;

    @Schema(description = "Referencia alfanumérica del recibo de servicio a pagar (1 a 100 caracteres)", example = "REF123456", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "La referencia es obligatoria.")
    @Size(min = 1, max = 100, message = "La referencia debe contener entre 1 y 100 caracteres.")
    private String referencia;

    @Schema(description = "Monto específico del pago. Si no se envía, se consultará del precio configurado en el catálogo del producto.", example = "100.00")
    @Positive(message = "El monto debe ser estrictamente mayor a 0.")
    private BigDecimal monto;

    @Schema(description = "Número de cuenta bancaria del usuario. Si se omite, se consulta automáticamente de la sesión activa del usuario autenticado.", example = "74201234567890")
    private String numeroCuenta;

    @Schema(description = "Código PIN de autorización de segundo factor (2FA) recibido por correo electrónico.", example = "729401", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "El PIN de autorización (2FA) es obligatorio para confirmar la operación.")
    private String pin;

    @Schema(description = "Identificador único de operación UPC (máximo 15 caracteres). Opcional, se genera automáticamente si se omite.", example = "UPC789")
    @Size(max = 15, message = "El upc no puede exceder 15 caracteres.")
    private String upc;

    @Schema(description = "Unidad comercial o nombre de la sucursal (máximo 25 caracteres). Opcional, por defecto 'SucursalCentro'.", example = "SucursalCentro")
    @Size(max = 25, message = "La unidad no puede exceder 25 caracteres.")
    private String unidad;
}
