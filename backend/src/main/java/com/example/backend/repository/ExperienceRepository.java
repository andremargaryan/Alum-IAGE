package com.example.backend.repository;

import com.example.backend.entity.Experience;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.List;
import java.util.Optional;

public interface ExperienceRepository extends JpaRepository<Experience, Integer> {

    // Les expériences d'un utilisateur (Spring génère : WHERE user_id = ?)
    List<Experience> findByUserId(Integer userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Experience> findByIdAndUser_Id(Integer id, Integer userId);
}
