package com.proyecto.servicios.controller.banco;

import com.proyecto.servicios.model.GenericDataResponse;
import com.proyecto.servicios.model.GenericResponse;
import com.proyecto.servicios.model.banco.*;
import com.proyecto.servicios.service.banco.UsuarioService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/usuarios")
@Validated
@CrossOrigin(origins = "*")
public class UsuarioController {

    @Autowired
    private UsuarioService usuarioService;

    @PostMapping(produces = MediaType.APPLICATION_JSON_VALUE, consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<GenericDataResponse<UsuarioResponseDto>> registrarUsuario(@Valid @RequestBody UsuarioCrearRequest request) {
        UsuarioResponseDto usuario = usuarioService.crearUsuario(request);
        return new ResponseEntity<>(
                GenericDataResponse.creado("Usuario registrado exitosamente.", usuario),
                HttpStatus.CREATED
        );
    }

    @PostMapping(value = "/consultar", produces = MediaType.APPLICATION_JSON_VALUE, consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<GenericDataResponse<Object>> consultarUsuario(@Valid @RequestBody UsuarioConsultaRequest request) {
        Object datos = usuarioService.consultarPorBandera(request);
        return ResponseEntity.ok(GenericDataResponse.exito("Consulta de usuario(s) realizada exitosamente.", datos));
    }

    @PutMapping(value = "/actualizar", produces = MediaType.APPLICATION_JSON_VALUE, consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<GenericDataResponse<UsuarioResponseDto>> actualizarUsuario(@Valid @RequestBody UsuarioActualizaRequest request) {
        UsuarioResponseDto actualizado = usuarioService.actualizarPorBandera(request);
        return ResponseEntity.ok(GenericDataResponse.exito("Usuario actualizado exitosamente.", actualizado));
    }

    @PutMapping(value = "/eliminar", produces = MediaType.APPLICATION_JSON_VALUE, consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<GenericResponse> eliminarUsuario(@Valid @RequestBody UsuarioEliminaRequest request) {
        usuarioService.eliminarUsuario(request);
        return ResponseEntity.ok(GenericResponse.exito("Usuario con ID " + request.getId() + " desactivado exitosamente (baja lógica)."));
    }
}
