package com.proyecto.servicios.controller;

import com.proyecto.servicios.model.GenericResponse;
import com.proyecto.servicios.model.PersonaCacheRequest;
import com.proyecto.servicios.model.PersonaConsultaDTO;
import com.proyecto.servicios.model.PersonaConsultaRequest;
import com.proyecto.servicios.model.RespuestaConsultaPersona;
import com.proyecto.servicios.service.PersonaConsultaService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/personas")
@Validated
@CrossOrigin(origins = "*")
public class PersonaConsultaController {

    @Autowired
    private PersonaConsultaService personaConsultaService;

    @PostMapping(value = "/consultar", produces = MediaType.APPLICATION_JSON_VALUE, consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<RespuestaConsultaPersona> consultarPersona(@Valid @RequestBody PersonaConsultaRequest request) {
        PersonaConsultaDTO datos = personaConsultaService.consultarPorBandera(request);
        String msj = "Consulta exitosa desde " + datos.getFuenteDatos();
        return ResponseEntity.ok(new RespuestaConsultaPersona(200, msj, datos));
    }

    @PostMapping(value = "/cache/limpiar", produces = MediaType.APPLICATION_JSON_VALUE, consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<GenericResponse> limpiarCache(@Valid @RequestBody PersonaCacheRequest request) {
        boolean eliminado = personaConsultaService.limpiarCachePorBandera(request);
        if (eliminado) {
            return ResponseEntity.ok(GenericResponse.exito(
                    "La clave de caché para el ID " + request.getId() + " fue eliminada correctamente de Redis."
            ));
        } else {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(GenericResponse.error(
                    HttpStatus.NOT_FOUND.value(),
                    "No se encontró la clave en Redis o no se pudo eliminar para el ID: " + request.getId()
            ));
        }
    }
}
