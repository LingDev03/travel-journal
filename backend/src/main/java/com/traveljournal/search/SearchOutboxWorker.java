package com.traveljournal.search;

import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SearchOutboxWorker {
    private static final Logger log = LoggerFactory.getLogger(SearchOutboxWorker.class);
    private final SearchOutboxRepository events;
    private final SearchIndexService search;
    public SearchOutboxWorker(SearchOutboxRepository events, SearchIndexService search) { this.events = events; this.search = search; }

    @Scheduled(fixedDelayString = "${app.search-outbox-poll-ms:1000}")
    @Transactional
    public void processBatch() {
        var batch = events.findDue(Instant.now(), SearchOutboxEvent.MAX_ATTEMPTS, PageRequest.of(0, 50));
        for (var event : batch) {
            try { search.process(event); event.processed(); }
            catch (Exception failure) { event.failed(failure); log.warn("Search outbox event {} failed on attempt {}", event.getId(), event.getAttempts(), failure); }
        }
    }
}
