package com.proyecto.servicios.repositorys.banco;

import com.proyecto.servicios.entity.banco.Usuario;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UsuarioRepository extends JpaRepository<Usuario, Long>, JpaSpecificationExecutor<Usuario> {

    @EntityGraph(attributePaths = {"cliente"})
    Optional<Usuario> findByCorreo(String correo);

    @EntityGraph(attributePaths = {"cliente"})
    Optional<Usuario> findById(Long id);

    Optional<Usuario> findByClienteId(Long clienteId);

    boolean existsByCorreo(String correo);

    boolean existsByCorreoAndIdNot(String correo, Long id);
}

