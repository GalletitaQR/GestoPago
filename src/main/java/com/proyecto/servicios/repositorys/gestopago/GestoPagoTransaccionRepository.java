package com.proyecto.servicios.repositorys.gestopago;

import com.proyecto.servicios.entity.gestopago.GestoPagoTransaccion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface GestoPagoTransaccionRepository extends JpaRepository<GestoPagoTransaccion, Long> {

    List<GestoPagoTransaccion> findByNumeroCuentaOrderByFechaCreacionDesc(String numeroCuenta);

    List<GestoPagoTransaccion> findByCorreoUsuarioOrderByFechaCreacionDesc(String correoUsuario);

    Optional<GestoPagoTransaccion> findByUpc(String upc);
}
