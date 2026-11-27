package com.proyecto.servicios.service;

import com.proyecto.servicios.entity.gestopago.GestoPagoProducto;
import com.proyecto.servicios.mapper.GestoPagoProductoMapper;
import com.proyecto.servicios.model.gestopago.GestoPagoProductDto;
import com.proyecto.servicios.repositorys.gestopago.GestoPagoProductoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class GestoPagoProductoCatalogoService {

    private final GestoPagoProductoRepository productoRepository;
    private final GestoPagoProductoMapper productoMapper;

    @Transactional
    public List<GestoPagoProducto> reemplazarCatalogo(List<GestoPagoProductDto> productosNuevos) {
        List<GestoPagoProducto> productosExistentes = productoRepository.findAll();
        Map<String, GestoPagoProducto> existentesPorCodigo = new HashMap<>();
        for (GestoPagoProducto existente : productosExistentes) {
            existentesPorCodigo.put(existente.getCodigoProducto(), existente);
        }

        Set<String> codigosRecibidos = new HashSet<>();
        for (GestoPagoProductDto dto : productosNuevos) {
            String codigo = dto.getCodigoProducto();
            codigosRecibidos.add(codigo);
            GestoPagoProducto producto = existentesPorCodigo.get(codigo);
            if (producto == null) {
                producto = productoMapper.toEntity(dto);
            } else {
                productoMapper.updateEntity(dto, producto);
                producto.setActivo(true);
            }
            existentesPorCodigo.put(codigo, producto);
        }

        for (GestoPagoProducto producto : existentesPorCodigo.values()) {
            producto.setActivo(codigosRecibidos.contains(producto.getCodigoProducto()));
        }
        return productoRepository.saveAll(existentesPorCodigo.values());
    }
}
