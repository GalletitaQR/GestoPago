package com.proyecto.servicios.exception.banco;

public class GestoPagoRechazoException extends ReglaNegocioException {

    private final String upc;
    private final String producto;
    private final String leyenda;

    public GestoPagoRechazoException(String message) {
        super(message);
        this.upc = null;
        this.producto = null;
        this.leyenda = null;
    }

    public GestoPagoRechazoException(String message, String upc, String producto, String leyenda) {
        super(message);
        this.upc = upc;
        this.producto = producto;
        this.leyenda = leyenda;
    }

    public String getUpc() {
        return upc;
    }

    public String getProducto() {
        return producto;
    }

    public String getLeyenda() {
        return leyenda;
    }
}
