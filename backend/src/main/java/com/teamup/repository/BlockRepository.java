package com.teamup.repository;

import com.teamup.model.Block;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface BlockRepository extends JpaRepository<Block, Long> {
    Optional<Block> findByBlockerIdAndBlockedId(Long blockerId, Long blockedId);
    List<Block> findByBlockerId(Long blockerId);

    @Query("SELECT CASE WHEN COUNT(b) > 0 THEN true ELSE false END FROM Block b " +
           "WHERE (b.blockerId = :u1 AND b.blockedId = :u2) OR (b.blockerId = :u2 AND b.blockedId = :u1)")
    boolean isBlockedEitherWay(@Param("u1") Long u1, @Param("u2") Long u2);

    @Query("SELECT b.blockedId FROM Block b WHERE b.blockerId = :userId " +
           "UNION SELECT b.blockerId FROM Block b WHERE b.blockedId = :userId")
    List<Long> findAllBlockedPeerIds(@Param("userId") Long userId);
}
