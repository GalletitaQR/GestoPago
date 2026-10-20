package com.proyecto.servicios.client;

import com.proyecto.servicios.model.gestopago.GestoPagoTxRequest;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

@FeignClient(name = "gestoPagoTransaccion", url = "${gestopago.auth.url}")
public interface GestoPagoTransaccionClient {

    @PostMapping(
            value = "/sistema/service/sendTx.do",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.ALL_VALUE
    )
    String sendTx(
            @RequestHeader("Authorization") String bearerToken,
            @RequestHeader(value = "Content-Type", defaultValue = "application/json") String contentType,
            @RequestHeader(value = "X-Signature", required = false) String signature,
            @RequestHeader(value = "X-API-Key", required = false) String apiKey,
            @RequestBody GestoPagoTxRequest request
    );
}
