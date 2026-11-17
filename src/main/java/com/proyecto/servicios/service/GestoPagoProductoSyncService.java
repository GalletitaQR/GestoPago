package com.proyecto.servicios.service;

import com.proyecto.servicios.client.GestoPagoProductClient;
import com.proyecto.servicios.entity.gestopago.GestoPagoProducto;
import com.proyecto.servicios.exception.banco.ReglaNegocioException;
import com.proyecto.servicios.model.gestopago.GestoPagoProductDto;
import com.proyecto.servicios.model.gestopago.GestoPagoProductListXmlResponse;
import com.proyecto.servicios.repositorys.gestopago.GestoPagoProductoRepository;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

@Service
@Slf4j
@RequiredArgsConstructor
public class GestoPagoProductoSyncService {

    private final GestoPagoProductClient gestoPagoProductClient;
    private final GestoPagoProductoRepository productoRepository;
    private final GestoPagoTokenService tokenService;
    private final GestoPagoProductoCatalogoService catalogoService;
    private final AtomicBoolean sincronizacionEnCurso = new AtomicBoolean();

    @Value("${gestopago.auth.api-key:}")
    private String apiKey;

    @Scheduled(
            fixedRateString = "${gestopago.productos.refresh-rate-ms:86400000}",
            initialDelayString = "${gestopago.productos.initial-delay-ms:86400000}"
    )
    public void sincronizarProductosProgramado() {
        Map<String, Object> resultado = sincronizarProductosConRespuesta();
        if (!Boolean.TRUE.equals(resultado.get("actualizado"))) {
            log.warn("No se actualizó el catálogo GestoPago: {}", resultado.get("mensaje"));
        }
    }

    public Map<String, Object> sincronizarProductosConRespuesta() {
        if (!sincronizacionEnCurso.compareAndSet(false, true)) {
            return respuestaError(409, "Ya hay una sincronización de productos GestoPago en curso.");
        }

        try {
            String bearerToken = tokenService.obtenerBearerTokenValido();
            GestoPagoProductListXmlResponse response = gestoPagoProductClient.getProductList(
                    "Bearer " + bearerToken,
                    apiKey == null || apiKey.isBlank() ? null : apiKey.trim()
            );

            if (response == null || response.getMensaje() == null) {
                return respuestaError(502, "GestoPago devolvió una respuesta de catálogo incompleta.");
            }

            String codigoProveedor = response.getMensaje().getCodigo();
            String mensajeProveedor = response.getMensaje().getTexto();
            if (!"01".equals(codigoProveedor)) {
                Map<String, Object> resultado = respuestaError(
                        502,
                        mensajeProveedor == null || mensajeProveedor.isBlank()
                                ? "GestoPago rechazó la consulta del catálogo."
                                : mensajeProveedor
                );
                resultado.put("codigoProveedor", codigoProveedor);
                return resultado;
            }

            List<GestoPagoProductDto> nuevosProductos = response.getProductos();
            validarCatalogo(nuevosProductos);

            int tamanoActual = productoRepository.findByActivoTrue().size();
            List<GestoPagoProducto> productosGuardados = catalogoService.reemplazarCatalogo(nuevosProductos);

            Map<String, Object> resultado = new HashMap<>();
            resultado.put("codigo", 200);
            resultado.put("actualizado", true);
            resultado.put("mensaje", "Catálogo GestoPago sincronizado correctamente.");
            resultado.put("tamanoActualBD", tamanoActual);
            resultado.put("tamanoNuevo", nuevosProductos.size());
            resultado.put("data", productosGuardados.stream().filter(p -> Boolean.TRUE.equals(p.getActivo())).toList());
            return resultado;
        } catch (FeignException e) {
            log.error("Error HTTP al consultar el catálogo GestoPago: status={}", e.status());
            return respuestaError(502, "No se pudo consultar el catálogo GestoPago (HTTP " + e.status() + ").");
        } catch (IllegalArgumentException | ReglaNegocioException e) {
            return respuestaError(502, e.getMessage());
        } finally {
            sincronizacionEnCurso.set(false);
        }
    }

    public Map<String, Object> obtenerProductosBdConRespuesta() {
        List<GestoPagoProducto> productos = productoRepository.findByActivoTrue();
        Map<String, Object> respuesta = new HashMap<>();
        respuesta.put("codigo", 200);
        respuesta.put("mensaje", productos.isEmpty()
                ? "No hay productos activos. Ejecuta POST /api/gestopago/sync para sincronizar el catálogo."
                : "Productos obtenidos desde PostgreSQL.");
        respuesta.put("origen", "POSTGRESQL");
        respuesta.put("total", productos.size());
        respuesta.put("data", productos);
        return respuesta;
    }

    public List<GestoPagoProducto> obtenerProductosBd() {
        return productoRepository.findByActivoTrue();
    }

    public void sincronizarProductos() {
        sincronizarProductosConRespuesta();
    }

    private void validarCatalogo(List<GestoPagoProductDto> productos) {
        if (productos == null || productos.isEmpty()) {
            throw new IllegalArgumentException("GestoPago devolvió un catálogo vacío; se conservó el catálogo local.");
        }

        Set<String> idsProducto = new HashSet<>();
        for (GestoPagoProductDto producto : productos) {
            if (producto == null
                    || !esEnteroPositivo(producto.getIdProducto())
                    || !esEnteroPositivo(producto.getIdServicio())
                    || !esEnteroPositivo(producto.getTipoFront())
                    || producto.getProducto() == null
                    || producto.getProducto().isBlank()) {
                throw new IllegalArgumentException("GestoPago devolvió un producto incompleto; se conservó el catálogo local.");
            }
            if (producto.getIdCatTipoServicio() != null
                    && !producto.getIdCatTipoServicio().isBlank()
                    && !esEnteroPositivo(producto.getIdCatTipoServicio())) {
                throw new IllegalArgumentException("GestoPago devolvió metadatos de servicio no válidos; se conservó el catálogo local.");
            }
            if (producto.getPrecio() != null && producto.getPrecio().signum() < 0) {
                throw new IllegalArgumentException("GestoPago devolvió un precio no válido; se conservó el catálogo local.");
            }
            if (!idsProducto.add(producto.getIdProducto())) {
                throw new IllegalArgumentException("GestoPago devolvió productos duplicados; se conservó el catálogo local.");
            }
        }
    }

    private boolean esEnteroPositivo(String valor) {
        if (valor == null || valor.isBlank()) {
            return false;
        }
        try {
            return Integer.parseInt(valor) > 0;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private Map<String, Object> respuestaError(int codigo, String mensaje) {
        Map<String, Object> respuesta = new HashMap<>();
        respuesta.put("codigo", codigo);
        respuesta.put("actualizado", false);
        respuesta.put("mensaje", mensaje);
        return respuesta;
    }
}
