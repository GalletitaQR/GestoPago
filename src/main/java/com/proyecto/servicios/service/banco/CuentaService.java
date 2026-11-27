package com.proyecto.servicios.service.banco;

import com.proyecto.servicios.entity.banco.Cliente;
import com.proyecto.servicios.entity.banco.Cuenta;
import com.proyecto.servicios.entity.banco.EstatusCuenta;
import com.proyecto.servicios.exception.banco.CuentaNoEncontradaException;
import com.proyecto.servicios.exception.banco.ReglaNegocioException;
import com.proyecto.servicios.model.banco.CuentaResponseDto;
import com.proyecto.servicios.repositorys.banco.CuentaRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Random;
import java.util.stream.Collectors;

@Service
@Slf4j
public class CuentaService {

    @Autowired
    private CuentaRepository cuentaRepository;

    private static final String PREFIX_CUENTA = "7420";
    private final Random random = new Random();

    /**
     * Crea automáticamente una cuenta bancaria única asociada al cliente.
     */
    @Transactional
    public Cuenta crearCuentaParaCliente(Cliente cliente) {
        log.info("Generando cuenta bancaria única para el cliente ID: {}", cliente.getId());

        String numeroCuenta = generarNumeroCuentaUnico();
        BigDecimal saldoInicial = BigDecimal.ZERO;

        if (saldoInicial.compareTo(BigDecimal.ZERO) < 0) {
            throw new ReglaNegocioException("El saldo inicial no puede ser negativo.");
        }

        Cuenta cuenta = Cuenta.builder()
                .cliente(cliente)
                .numeroCuenta(numeroCuenta)
                .saldo(saldoInicial)
                .estatus(EstatusCuenta.ACTIVA)
                .build();

        Cuenta guardada = cuentaRepository.save(cuenta);
        log.info("Cuenta bancaria creada exitosamente. Número de Cuenta: {}", guardada.getNumeroCuenta());
        return guardada;
    }

    @Transactional(readOnly = true)
    public CuentaResponseDto obtenerCuentaPorNumero(String numeroCuenta) {
        Cuenta cuenta = cuentaRepository.findByNumeroCuenta(numeroCuenta)
                .orElseThrow(() -> new CuentaNoEncontradaException("Cuenta no encontrada con número: " + numeroCuenta));
        return mapToResponseDto(cuenta);
    }

    @Transactional(readOnly = true)
    public BigDecimal obtenerSaldo(String numeroCuenta) {
        Cuenta cuenta = cuentaRepository.findByNumeroCuenta(numeroCuenta)
                .orElseThrow(() -> new CuentaNoEncontradaException("Cuenta no encontrada con número: " + numeroCuenta));
        return cuenta.getSaldo();
    }

    @Transactional(readOnly = true)
    public List<CuentaResponseDto> obtenerCuentasActivas() {
        return cuentaRepository.findByEstatus(EstatusCuenta.ACTIVA).stream()
                .map(this::mapToResponseDto)
                .collect(Collectors.toList());
    }

    @Transactional
    public void desactivarCuentasDeCliente(Long clienteId) {
        List<Cuenta> cuentas = cuentaRepository.findByClienteId(clienteId);
        for (Cuenta cuenta : cuentas) {
            cuenta.setEstatus(EstatusCuenta.INACTIVA);
            cuentaRepository.save(cuenta);
        }
        log.info("Cuentas del cliente ID {} desactivadas.", clienteId);
    }

    private String generarNumeroCuentaUnico() {
        String numeroCuenta;
        do {
            long randomDigits = 1000000000L + (long) (random.nextDouble() * 9000000000L);
            numeroCuenta = PREFIX_CUENTA + randomDigits;
        } while (cuentaRepository.existsByNumeroCuenta(numeroCuenta));
        return numeroCuenta;
    }

    public CuentaResponseDto mapToResponseDto(Cuenta cuenta) {
        String nombreCliente = cuenta.getCliente() != null
                ? (cuenta.getCliente().getNombre() + " " + cuenta.getCliente().getApellidoPaterno())
                : "N/A";

        return CuentaResponseDto.builder()
                .id(cuenta.getId())
                .clienteId(cuenta.getCliente() != null ? cuenta.getCliente().getId() : null)
                .nombreCliente(nombreCliente)
                .numeroCuenta(cuenta.getNumeroCuenta())
                .saldo(cuenta.getSaldo())
                .estatus(cuenta.getEstatus())
                .fechaCreacion(cuenta.getFechaCreacion())
                .fechaActualizacion(cuenta.getFechaActualizacion())
                .build();
    }

    @Transactional(readOnly = true)
    public Object consultarPorBandera(com.proyecto.servicios.model.banco.CuentaConsultaRequest request) {
        log.info("Consultando cuenta bancaria por bandera: {}", request.getBandera());
        switch (request.getBandera()) {
            case 1:
                if (request.getNumeroCuenta() == null || request.getNumeroCuenta().isBlank()) {
                    throw new ReglaNegocioException("El número de cuenta es obligatorio para la bandera 1.");
                }
                return obtenerCuentaPorNumero(request.getNumeroCuenta().trim());
            case 2:
                if (request.getNumeroCuenta() == null || request.getNumeroCuenta().isBlank()) {
                    throw new ReglaNegocioException("El número de cuenta es obligatorio para la bandera 2.");
                }
                BigDecimal saldo = obtenerSaldo(request.getNumeroCuenta().trim());
                java.util.Map<String, Object> map = new java.util.HashMap<>();
                map.put("numeroCuenta", request.getNumeroCuenta().trim());
                map.put("saldo", saldo);
                return map;
            case 3:
                return obtenerCuentasActivas();
            default:
                throw new ReglaNegocioException("Bandera de consulta de cuenta inválida: " + request.getBandera());
        }
    }

    @Transactional(readOnly = true)
    public List<Cuenta> obtenerCuentasPorClienteId(Long clienteId) {
        return cuentaRepository.findByClienteId(clienteId);
    }

    /**
     * Valida el estado activo y fondos suficientes, y debita el monto de la cuenta bancaria.
     */
    @Transactional
    public Cuenta debitarSaldo(String numeroCuenta, BigDecimal monto) {
        if (monto == null || monto.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ReglaNegocioException("El monto a debitar debe ser mayor a cero.");
        }
        Cuenta cuenta = cuentaRepository.findByNumeroCuenta(numeroCuenta)
                .orElseThrow(() -> new CuentaNoEncontradaException("Cuenta no encontrada con número: " + numeroCuenta));

        if (cuenta.getEstatus() != EstatusCuenta.ACTIVA) {
            throw new ReglaNegocioException("La cuenta bancaria " + numeroCuenta + " no se encuentra activa. Estado actual: " + cuenta.getEstatus());
        }

        if (cuenta.getSaldo().compareTo(monto) < 0) {
            throw new ReglaNegocioException("Saldo insuficiente en la cuenta " + numeroCuenta + ". Saldo disponible: $" + cuenta.getSaldo() + ", monto requerido: $" + monto);
        }

        cuenta.setSaldo(cuenta.getSaldo().subtract(monto));
        Cuenta actualizada = cuentaRepository.save(cuenta);
        log.info("Débito exitoso en cuenta {}. Monto: ${}, Nuevo saldo: ${}", numeroCuenta, monto, actualizada.getSaldo());
        return actualizada;
    }
}
