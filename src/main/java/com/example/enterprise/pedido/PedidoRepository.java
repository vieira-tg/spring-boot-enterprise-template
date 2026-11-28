package com.example.enterprise.pedido;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PedidoRepository extends JpaRepository<Pedido, Long> {

    @Override
    @EntityGraph(attributePaths = "cliente")
    Page<Pedido> findAll(Pageable pageable);

    @EntityGraph(attributePaths = "cliente")
    Page<Pedido> findByStatus(StatusPedido status, Pageable pageable);

    @EntityGraph(attributePaths = "cliente")
    Page<Pedido> findByClienteId(Long clienteId, Pageable pageable);

    @EntityGraph(attributePaths = "cliente")
    Page<Pedido> findByStatusAndClienteId(StatusPedido status, Long clienteId, Pageable pageable);

    @Override
    @EntityGraph(attributePaths = "cliente")
    Optional<Pedido> findById(Long id);
}
