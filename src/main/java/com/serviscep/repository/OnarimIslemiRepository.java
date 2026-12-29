package com.serviscep.repository;

import com.serviscep.entity.OnarimIslemi;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OnarimIslemiRepository extends JpaRepository<OnarimIslemi, Long> {

    List<OnarimIslemi> findAllByServisTalebiIdOrderByIslemTarihiAsc(Long servisTalebiId);
}
