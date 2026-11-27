package com.proyecto.servicios.service.Impl;

import com.proyecto.servicios.client.GestoPagoAuthClient;
import com.proyecto.servicios.entity.gestopago.GestoPagoToken;
import com.proyecto.servicios.mapper.GestoPagoTokenMapper;
import com.proyecto.servicios.model.gestopago.GestoPagoAuthResponse;
import com.proyecto.servicios.repositorys.gestopago.GestoPagoTokenRepository;
import com.proyecto.servicios.service.GestoPagoTokenService;
import feign.FeignException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Optional;

@Service
@Slf4j
public class GestoPagoTokenServiceImpl implements GestoPagoTokenService {

    private final GestoPagoAuthClient gestoPagoAuthClient;
    private final GestoPagoTokenRepository tokenRepository;
    private final GestoPagoTokenMapper tokenMapper;

    @Value("${gestopago.auth.id-distribuidor}")
    private Integer idDistribuidor;

    @Value("${gestopago.auth.codigo-dispositivo}")
    private String codigoDispositivo;

    @Value("${gestopago.auth.password}")
    private String password;

    @Value("${gestopago.auth.api-key:}")
    private String apiKey;

    public GestoPagoTokenServiceImpl(GestoPagoAuthClient gestoPagoAuthClient,
                                     GestoPagoTokenRepository tokenRepository,
                                     GestoPagoTokenMapper tokenMapper) {
        this.gestoPagoAuthClient = gestoPagoAuthClient;
        this.tokenRepository = tokenRepository;
        this.tokenMapper = tokenMapper;
    }

    @Override
    @Scheduled(fixedRateString = "${gestopago.auth.refresh-rate-ms:82800000}", initialDelay = 82800000)
    public void renovarToken() {
        if (idDistribuidor == null || idDistribuidor <= 0
                || codigoDispositivo == null || codigoDispositivo.isBlank()
                || password == null || password.isBlank()) {
            throw new IllegalStateException("Falta configurar la autenticación de GestoPago en las variables de entorno.");
        }

        MultiValueMap<String, String> formParams = new LinkedMultiValueMap<>();
        formParams.add("idDistribuidor", String.valueOf(idDistribuidor));
        formParams.add("codigoDispositivo", codigoDispositivo);
        formParams.add("password", password);

        GestoPagoAuthResponse response;
        try {
            response = gestoPagoAuthClient.authenticate(
                    apiKey == null || apiKey.isBlank() ? null : apiKey.trim(),
                    formParams);
        } catch (FeignException e) {
            log.error("Error HTTP al autenticar con GestoPago: status={}", e.status());
            throw e;
        }

        if (response == null || response.getToken() == null || response.getToken().isBlank()) {
            throw new IllegalStateException("La respuesta de autenticación de GestoPago no contiene un token.");
        }

        GestoPagoToken tokenEntity = tokenRepository
                .findByIdDistribuidorAndCodigoDispositivo(idDistribuidor, codigoDispositivo)
                .map(existing -> {
                    tokenMapper.updateEntity(response, existing);
                    existing.setActivo(true);
                    return existing;
                })
                .orElseGet(() -> {
                    GestoPagoToken nuevo = tokenMapper.toEntity(response);
                    nuevo.setIdDistribuidor(idDistribuidor);
                    nuevo.setCodigoDispositivo(codigoDispositivo);
                    nuevo.setActivo(true);
                    return nuevo;
                });

        tokenRepository.save(tokenEntity);
        log.info("Token GestoPago renovado correctamente");
    }

    @Override
    public Optional<GestoPagoToken> obtenerTokenActivo(Integer idDistribuidor, String codigoDispositivo) {
        return tokenRepository.findByIdDistribuidorAndCodigoDispositivo(idDistribuidor, codigoDispositivo);
    }

    @Override
    public String obtenerBearerTokenValido() {
        Optional<GestoPagoToken> tokenOpt = obtenerTokenActivo(idDistribuidor, codigoDispositivo);
        if (tokenOpt.isEmpty() || tokenOpt.get().getToken() == null
                || Boolean.FALSE.equals(tokenOpt.get().getActivo()) || tokenExpirado(tokenOpt.get())) {
            log.info("Token GestoPago ausente o inactivo. Solicitando renovación inmediata...");
            renovarToken();
            tokenOpt = obtenerTokenActivo(idDistribuidor, codigoDispositivo);
        }
        return tokenOpt.map(GestoPagoToken::getToken)
                .orElseThrow(() -> new com.proyecto.servicios.exception.banco.ReglaNegocioException(
                        "No se pudo obtener un token de autenticación válido para los servicios de GestoPago."));
    }

    private boolean tokenExpirado(GestoPagoToken token) {
        return token.getExpiresIn() != null
                && token.getFechaActualizacion() != null
                && !token.getFechaActualizacion().plusSeconds(token.getExpiresIn()).isAfter(LocalDateTime.now().plusSeconds(30));
    }
}
