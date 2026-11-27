package com.rpa.infojobs.repository;

import com.rpa.infojobs.model.Vaga;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface VagaRepository extends JpaRepository<Vaga, UUID>, JpaSpecificationExecutor<Vaga> {

    boolean existsByUser_IdAndUrl(UUID userId, String url);

    Optional<Vaga> findByUser_IdAndUrl(UUID userId, String url);

    long countByUser_Id(UUID userId);

    long countByUser_IdAndCandidaturaRealizadaTrue(UUID userId);
}
