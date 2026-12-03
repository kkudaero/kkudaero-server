package com.kkudaero.server.domain.seller.repository;

import java.time.Instant;
import java.util.Optional;

import com.kkudaero.server.domain.seller.entity.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update RefreshToken e set e.usedAt = :usedAt where e.id = :id and e.usedAt is null")
    int markUsed(@Param("id") Long id, @Param("usedAt") Instant usedAt);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from RefreshToken e where e.tokenHash = :tokenHash")
    void deleteByTokenHash(@Param("tokenHash") String tokenHash);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from RefreshToken e where e.sellerId = :sellerId and e.expiresAt <= :now")
    void deleteExpiredBySellerId(@Param("sellerId") Long sellerId, @Param("now") Instant now);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from RefreshToken e where e.expiresAt <= :now")
    int deleteExpired(@Param("now") Instant now);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from RefreshToken e where e.sellerId = :sellerId")
    void deleteAllBySellerId(@Param("sellerId") Long sellerId);
}
