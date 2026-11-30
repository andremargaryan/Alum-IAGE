package com.example.backend.repository;

import com.example.backend.entity.SessionRenouvelable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface SessionRenouvelableRepository extends JpaRepository<SessionRenouvelable, String> {

    @Modifying
    @Query("delete from SessionRenouvelable session where session.empreinte = :empreinte")
    void revoquer(String empreinte);
}
