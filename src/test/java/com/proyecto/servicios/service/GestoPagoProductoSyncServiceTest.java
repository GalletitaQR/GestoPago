package com.proyecto.servicios.service;

import com.proyecto.servicios.client.GestoPagoProductClient;
import com.proyecto.servicios.entity.gestopago.GestoPagoProducto;
import com.proyecto.servicios.model.gestopago.GestoPagoProductDto;
import com.proyecto.servicios.model.gestopago.GestoPagoProductListXmlResponse;
import com.proyecto.servicios.repositorys.gestopago.GestoPagoProductoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GestoPagoProductoSyncServiceTest {

    @Mock
    private GestoPagoProductClient productClient;

    @Mock
    private GestoPagoProductoRepository productoRepository;

    @Mock
    private GestoPagoTokenService tokenService;

    @Mock
    private GestoPagoProductoCatalogoService catalogoService;

    @InjectMocks
    private GestoPagoProductoSyncService syncService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(syncService, "apiKey", "test-key");
        when(tokenService.obtenerBearerTokenValido()).thenReturn("valid-token");
    }

    @Test
    void sincronizaCatalogoAunqueTengaMenosProductosYActualizaMetadatos() {
        GestoPagoProducto productoGuardado = GestoPagoProducto.builder()
                .codigoProducto("14302")
                .idServicio(2284)
                .tipoFront(1)
                .activo(true)
                .build();
        when(productoRepository.findByActivoTrue()).thenReturn(List.of(productoGuardado));
        when(catalogoService.reemplazarCatalogo(anyList())).thenReturn(List.of(productoGuardado));
        when(productClient.getProductList("Bearer valid-token", "test-key")).thenReturn(response(product("14302")));

        Map<String, Object> resultado = syncService.sincronizarProductosConRespuesta();

        assertEquals(200, resultado.get("codigo"));
        assertEquals(true, resultado.get("actualizado"));
        assertEquals(1, resultado.get("tamanoActualBD"));
        verify(catalogoService).reemplazarCatalogo(argThat(productos ->
                productos.size() == 1
                        && "14302".equals(productos.get(0).getIdProducto())
                        && "2284".equals(productos.get(0).getIdServicio())
                        && "1".equals(productos.get(0).getTipoFront())));
    }

    @Test
    void catalogoVacioNoSeConsideraExitoNiReemplazaDatos() {
        when(productClient.getProductList(anyString(), anyString())).thenReturn(response());

        Map<String, Object> resultado = syncService.sincronizarProductosConRespuesta();

        assertEquals(502, resultado.get("codigo"));
        assertEquals(false, resultado.get("actualizado"));
        verify(catalogoService, never()).reemplazarCatalogo(anyList());
    }

    @Test
    void codigoProveedorDistintoDe01ConservaCatalogoLocal() {
        GestoPagoProductListXmlResponse response = response(product("14302"));
        response.getMensaje().setCodigo("99");
        response.getMensaje().setTexto("Error del proveedor");
        when(productClient.getProductList(anyString(), anyString())).thenReturn(response);

        Map<String, Object> resultado = syncService.sincronizarProductosConRespuesta();

        assertEquals(502, resultado.get("codigo"));
        assertEquals("99", resultado.get("codigoProveedor"));
        verifyNoInteractions(catalogoService);
    }

    @Test
    void productosDuplicadosNoReemplazanCatalogo() {
        when(productClient.getProductList(anyString(), anyString()))
                .thenReturn(response(product("14302"), product("14302")));

        Map<String, Object> resultado = syncService.sincronizarProductosConRespuesta();

        assertEquals(502, resultado.get("codigo"));
        verify(catalogoService, never()).reemplazarCatalogo(anyList());
    }

    private GestoPagoProductDto product(String id) {
        GestoPagoProductDto dto = new GestoPagoProductDto();
        dto.setIdProducto(id);
        dto.setIdServicio("2284");
        dto.setTipoFront("1");
        dto.setProducto("Recarga " + id);
        dto.setPrecio(new BigDecimal("10.00"));
        return dto;
    }

    private GestoPagoProductListXmlResponse response(GestoPagoProductDto... products) {
        GestoPagoProductListXmlResponse response = new GestoPagoProductListXmlResponse();
        GestoPagoProductListXmlResponse.Mensaje mensaje = new GestoPagoProductListXmlResponse.Mensaje();
        mensaje.setCodigo("01");
        mensaje.setTexto("OK");
        response.setMensaje(mensaje);
        response.setProductos(List.of(products));
        return response;
    }
}
