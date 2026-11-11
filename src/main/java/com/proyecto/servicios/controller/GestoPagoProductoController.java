package com.proyecto.servicios.controller;

import com.proyecto.servicios.service.GestoPagoProductoSyncService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/gestopago")
@CrossOrigin(origins = "*")
public class GestoPagoProductoController {

    private final GestoPagoProductoSyncService productoSyncService;

    public GestoPagoProductoController(GestoPagoProductoSyncService productoSyncService) {
        this.productoSyncService = productoSyncService;
    }

    @GetMapping(value = "/getProductList", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> getProductList() {
        try {
            Map<String, Object> respuesta = productoSyncService.obtenerProductosBdConRespuesta();
            Integer codigo = (Integer) respuesta.getOrDefault("codigo", 200);
            return new ResponseEntity<>(respuesta, HttpStatus.valueOf(codigo));
        } catch (Exception e) {
            Map<String, Object> errorMap = new HashMap<>();
            errorMap.put("codigo", 500);
            errorMap.put("mensaje", "Error inesperado al consultar la lista de productos: " + e.getMessage());
            return new ResponseEntity<>(errorMap, HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @PostMapping(value = "/sync", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> forceSync() {
        try {
            Map<String, Object> resultado = productoSyncService.sincronizarProductosConRespuesta();
            Integer codigo = (Integer) resultado.getOrDefault("codigo", 200);
            return new ResponseEntity<>(resultado, HttpStatus.valueOf(codigo));
        } catch (Exception e) {
            Map<String, Object> errorMap = new HashMap<>();
            errorMap.put("codigo", 500);
            errorMap.put("mensaje", "Error inesperado al ejecutar sincronización: " + e.getMessage());
            return new ResponseEntity<>(errorMap, HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }
}
