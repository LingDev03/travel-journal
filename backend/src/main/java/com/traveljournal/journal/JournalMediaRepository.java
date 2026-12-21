package com.traveljournal.journal;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JournalMediaRepository extends JpaRepository<JournalMedia,UUID> {
    List<JournalMedia> findByJournalEntryIdOrderBySortOrderAsc(UUID entryId);
    List<JournalMedia> findByJournalEntryIdInOrderBySortOrderAsc(List<UUID> entryIds);
    List<JournalMedia> findByMediaId(UUID mediaId);
    boolean existsByJournalEntryIdAndMediaId(UUID entryId,UUID mediaId);
    void deleteByJournalEntryIdAndMediaId(UUID entryId,UUID mediaId);
}
