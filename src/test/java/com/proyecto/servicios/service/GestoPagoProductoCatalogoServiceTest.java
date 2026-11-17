package com.proyecto.servicios.service;

import com.proyecto.servicios.entity.gestopago.GestoPagoProducto;
import com.proyecto.servicios.mapper.GestoPagoProductoMapper;
import com.proyecto.servicios.model.gestopago.GestoPagoProductDto;
import com.proyecto.servicios.repositorys.gestopago.GestoPagoProductoRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GestoPagoProductoCatalogoServiceTest {

    @Mock
    private GestoPagoProductoRepository productoRepository;

    @Mock
    private GestoPagoProductoMapper productoMapper;

    @InjectMocks
    private GestoPagoProductoCatalogoService catalogoService;

    @Test
    void actualizaPorIdExternoInsertaNuevosYDesactivaLosAusentes() {
        GestoPagoProducto existente = GestoPagoProducto.builder()
                .codigoProducto("14302")
                .activo(false)
                .build();
        GestoPagoProducto desaparecido = GestoPagoProducto.builder()
                .codigoProducto("90000")
                .activo(true)
                .build();
        GestoPagoProducto nuevo = GestoPagoProducto.builder()
                .codigoProducto("14303")
                .activo(true)
                .build();
        GestoPagoProductDto actualizadoDto = productoDto("14302");
        GestoPagoProductDto nuevoDto = productoDto("14303");

        when(productoRepository.findAll()).thenReturn(List.of(existente, desaparecido));
        when(productoMapper.toEntity(nuevoDto)).thenReturn(nuevo);

        catalogoService.reemplazarCatalogo(List.of(actualizadoDto, nuevoDto));

        AtomicReference<List<GestoPagoProducto>> guardadosRef = new AtomicReference<>();
        verify(productoRepository).saveAll(argThat(productos -> {
            List<GestoPagoProducto> guardados = new ArrayList<>();
            productos.forEach(guardados::add);
            guardadosRef.set(guardados);
            return true;
        }));
        List<GestoPagoProducto> guardados = guardadosRef.get();

        assertEquals(3, guardados.size());
        assertTrue(guardados.stream().filter(p -> "14302".equals(p.getCodigoProducto()))
                .findFirst().orElseThrow().getActivo());
        assertTrue(guardados.stream().filter(p -> "14303".equals(p.getCodigoProducto()))
                .findFirst().orElseThrow().getActivo());
        assertFalse(guardados.stream().filter(p -> "90000".equals(p.getCodigoProducto()))
                .findFirst().orElseThrow().getActivo());
        verify(productoMapper).updateEntity(actualizadoDto, existente);
    }

    private GestoPagoProductDto productoDto(String id) {
        GestoPagoProductDto dto = new GestoPagoProductDto();
        dto.setIdProducto(id);
        dto.setIdServicio("2284");
        dto.setTipoFront("1");
        dto.setProducto("Recarga " + id);
        return dto;
    }
}
