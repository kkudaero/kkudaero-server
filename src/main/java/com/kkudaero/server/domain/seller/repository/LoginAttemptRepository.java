package com.kkudaero.server.domain.seller.repository;

import java.util.Optional;

import com.kkudaero.server.domain.seller.entity.LoginAttempt;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LoginAttemptRepository extends JpaRepository<LoginAttempt, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<LoginAttempt> findByEmailHash(String emailHash);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from LoginAttempt e where e.emailHash = :emailHash")
    void deleteByEmailHash(@Param("emailHash") String emailHash);
}
