package com.proyecto.servicios.controller.banco;

import com.proyecto.servicios.model.GenericDataResponse;
import com.proyecto.servicios.model.banco.CuentaConsultaRequest;
import com.proyecto.servicios.service.banco.CuentaService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/cuentas")
@Validated
@CrossOrigin(origins = "*")
public class CuentaController {

    @Autowired
    private CuentaService cuentaService;

    @PostMapping(value = "/consultar", produces = MediaType.APPLICATION_JSON_VALUE, consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<GenericDataResponse<Object>> consultarCuenta(@Valid @RequestBody CuentaConsultaRequest request) {
        Object datos = cuentaService.consultarPorBandera(request);
        return ResponseEntity.ok(GenericDataResponse.exito("Consulta de cuenta realizada exitosamente.", datos));
    }
}
