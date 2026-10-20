package com.proyecto.servicios.entity.gestopago;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "gestopago_transacciones", indexes = {
        @Index(name = "idx_gestopago_tx_cuenta", columnList = "numero_cuenta"),
        @Index(name = "idx_gestopago_tx_correo", columnList = "correo_usuario"),
        @Index(name = "idx_gestopago_tx_upc", columnList = "upc")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GestoPagoTransaccion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "numero_cuenta", nullable = false, length = 20)
    private String numeroCuenta;

    @Column(name = "correo_usuario", nullable = false, length = 100)
    private String correoUsuario;

    @Column(name = "id_producto", nullable = false)
    private Integer idProducto;

    @Column(name = "id_servicio", nullable = false)
    private Integer idServicio;

    @Column(name = "telefono", nullable = false, length = 20)
    private String telefono;

    @Column(name = "hora_local", nullable = false, length = 15)
    private String horaLocal;

    @Column(name = "referencia", nullable = false, length = 100)
    private String referencia;

    @Column(name = "monto_pago", nullable = false, precision = 15, scale = 2)
    private BigDecimal montoPago;

    @Column(name = "upc", nullable = false, length = 25)
    private String upc;

    @Column(name = "unidad", nullable = false, length = 50)
    private String unidad;

    @Column(name = "firma_aes", columnDefinition = "TEXT")
    private String firmaAes;

    @Column(name = "estatus", nullable = false, length = 30)
    private String estatus;

    @Column(name = "respuesta_gestopago", columnDefinition = "TEXT")
    private String respuestaGestopago;

    @Column(name = "fecha_creacion", nullable = false, updatable = false)
    private LocalDateTime fechaCreacion;

    @PrePersist
    protected void onCreate() {
        this.fechaCreacion = LocalDateTime.now();
        if (this.estatus == null) {
            this.estatus = "PENDIENTE";
        }
    }
}
