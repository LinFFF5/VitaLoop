package com.dietfitness.repository;

import com.dietfitness.entity.DietitianConsultation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DietitianConsultationRepository extends JpaRepository<DietitianConsultation, Long> {
    List<DietitianConsultation> findByUserIdOrderByCreatedAtDesc(Long userId);
    List<DietitianConsultation> findByDietitianIdOrderByCreatedAtDesc(Long dietitianId);
    List<DietitianConsultation> findAllByOrderByCreatedAtDesc();
}
