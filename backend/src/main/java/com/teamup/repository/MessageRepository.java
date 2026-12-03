package com.teamup.repository;

import com.teamup.model.Message;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MessageRepository extends JpaRepository<Message, Long> {
    List<Message> findByMatchIdOrderBySentAtAsc(Long matchId);
}
