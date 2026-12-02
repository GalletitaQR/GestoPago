package com.proyecto.servicios.controller.banco;

import com.proyecto.servicios.model.GenericDataResponse;
import com.proyecto.servicios.model.GenericResponse;
import com.proyecto.servicios.model.banco.*;
import com.proyecto.servicios.service.banco.ClienteService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/clientes")
@Validated
public class ClienteController {

    @Autowired
    private ClienteService clienteService;

    @PostMapping(produces = MediaType.APPLICATION_JSON_VALUE, consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<GenericDataResponse<ClienteResponseDto>> registrarCliente(@Valid @RequestBody ClienteRequestDto request) {
        ClienteResponseDto cliente = clienteService.registrarCliente(request);
        return new ResponseEntity<>(
                GenericDataResponse.exito("Cliente registrado exitosamente.", cliente),
                HttpStatus.CREATED
        );
    }

    @PostMapping(value = "/validar-correo", produces = MediaType.APPLICATION_JSON_VALUE, consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<GenericDataResponse<Boolean>> validarDisponibilidadCorreo(
            @Valid @RequestBody CorreoDisponibleRequest request) {
        boolean disponible = clienteService.correoDisponible(request.getCorreo());
        String mensaje = disponible
                ? "El correo está disponible."
                : "El correo ya está registrado.";
        return ResponseEntity.ok(GenericDataResponse.exito(mensaje, disponible));
    }

    @PostMapping(value = "/validar-curp", produces = MediaType.APPLICATION_JSON_VALUE, consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<GenericDataResponse<Boolean>> validarDisponibilidadCurp(
            @Valid @RequestBody CurpDisponibleRequest request) {
        boolean disponible = clienteService.curpDisponible(request.getCurp());
        String mensaje = disponible
                ? "La CURP está disponible."
                : "La CURP ya está registrada.";
        return ResponseEntity.ok(GenericDataResponse.exito(mensaje, disponible));
    }

    @PostMapping(value = "/consultar", produces = MediaType.APPLICATION_JSON_VALUE, consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<GenericDataResponse<Object>> consultarCliente(@Valid @RequestBody ClienteConsultaRequest request) {
        Object resultado = clienteService.consultarPorBandera(request);
        return ResponseEntity.ok(GenericDataResponse.exito("Consulta de cliente realizada exitosamente.", resultado));
    }

    @PutMapping(value = "/actualizar", produces = MediaType.APPLICATION_JSON_VALUE, consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<GenericDataResponse<ClienteResponseDto>> actualizarCliente(@Valid @RequestBody ClienteActualizaRequest request) {
        ClienteResponseDto cliente = clienteService.actualizarPorBandera(request);
        return ResponseEntity.ok(GenericDataResponse.exito("Cliente actualizado exitosamente.", cliente));
    }

    @PutMapping(value = "/eliminar", produces = MediaType.APPLICATION_JSON_VALUE, consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<GenericResponse> eliminarCliente(@Valid @RequestBody ClienteEliminaRequest request) {
        clienteService.eliminarPorBandera(request);
        return ResponseEntity.ok(GenericResponse.exito("Cliente ID " + request.getId() + " desactivado exitosamente (baja lógica)."));
    }
}
