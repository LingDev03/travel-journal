package com.traveljournal.journal;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JournalEntryRepository extends JpaRepository<JournalEntry,UUID> {
    List<JournalEntry> findByTripIdOrderByEntryDateDescCreatedAtDesc(UUID tripId);
    Optional<JournalEntry> findByIdAndTripId(UUID id,UUID tripId);
}
