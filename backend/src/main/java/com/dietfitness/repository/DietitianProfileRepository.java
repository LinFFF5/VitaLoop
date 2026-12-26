package com.dietfitness.repository;

import com.dietfitness.entity.DietitianProfile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DietitianProfileRepository extends JpaRepository<DietitianProfile, Long> {
    Optional<DietitianProfile> findByUserId(Long userId);
    List<DietitianProfile> findByAuditStatusOrderByIdAsc(String auditStatus);
}
