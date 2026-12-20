package com.traveljournal.search;

import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SearchOutboxService {
    private final SearchOutboxRepository events;
    public SearchOutboxService(SearchOutboxRepository events) { this.events = events; }
    @Transactional public void enqueue(String type, UUID id, String operation) { events.save(new SearchOutboxEvent(type, id, operation)); }
    @Transactional public long retryFailed() {
        var failed = events.findFailed(SearchOutboxEvent.MAX_ATTEMPTS);
        failed.forEach(SearchOutboxEvent::retry);
        return failed.size();
    }
    @Transactional(readOnly = true) public long failedCount() { return events.countFailed(SearchOutboxEvent.MAX_ATTEMPTS); }
}
