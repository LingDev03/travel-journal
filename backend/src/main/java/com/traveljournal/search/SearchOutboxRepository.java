package com.traveljournal.search;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SearchOutboxRepository extends JpaRepository<SearchOutboxEvent, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from SearchOutboxEvent e where e.processedAt is null and e.attempts < :maxAttempts and e.nextAttemptAt <= :now order by e.createdAt")
    List<SearchOutboxEvent> findDue(@Param("now") Instant now, @Param("maxAttempts") int maxAttempts,
                                    org.springframework.data.domain.Pageable pageable);
    @Query("select count(e) from SearchOutboxEvent e where e.processedAt is null and e.attempts >= :maxAttempts")
    long countFailed(@Param("maxAttempts") int maxAttempts);
    @Query("select e from SearchOutboxEvent e where e.processedAt is null and e.attempts >= :maxAttempts")
    List<SearchOutboxEvent> findFailed(@Param("maxAttempts") int maxAttempts);
}
