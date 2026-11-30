package com.example.backend.repository;

import com.example.backend.entity.Formation;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.List;
import java.util.Optional;

public interface FormationRepository extends JpaRepository<Formation, Integer> {

    // Les formations d'un utilisateur (Spring génère : WHERE user_id = ?)
    List<Formation> findByUserId(Integer userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Formation> findByIdAndUser_Id(Integer id, Integer userId);
}
