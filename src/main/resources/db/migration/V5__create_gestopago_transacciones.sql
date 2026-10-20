-- Migration V5: Crear tabla de historial de transacciones GestoPago (sendTx)

CREATE TABLE IF NOT EXISTS gestopago_transacciones (
    id                  BIGSERIAL PRIMARY KEY,
    numero_cuenta       VARCHAR(20)     NOT NULL,
    correo_usuario      VARCHAR(100)    NOT NULL,
    id_producto         INTEGER         NOT NULL,
    id_servicio         INTEGER         NOT NULL,
    telefono            VARCHAR(20)     NOT NULL,
    hora_local          VARCHAR(15)     NOT NULL,
    referencia          VARCHAR(100)    NOT NULL,
    monto_pago          NUMERIC(15,2)   NOT NULL,
    upc                 VARCHAR(25)     NOT NULL,
    unidad              VARCHAR(50)     NOT NULL,
    firma_aes           TEXT,
    estatus             VARCHAR(30)     NOT NULL,
    respuesta_gestopago TEXT,
    fecha_creacion      TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_gestopago_tx_cuenta ON gestopago_transacciones(numero_cuenta);
CREATE INDEX IF NOT EXISTS idx_gestopago_tx_correo ON gestopago_transacciones(correo_usuario);
CREATE INDEX IF NOT EXISTS idx_gestopago_tx_upc ON gestopago_transacciones(upc);
