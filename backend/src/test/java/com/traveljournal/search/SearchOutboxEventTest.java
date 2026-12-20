package com.traveljournal.search;

import static org.assertj.core.api.Assertions.assertThat;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SearchOutboxEventTest {
    @Test
    void failureTracksAttemptsAndManualRetryMakesEventDueAgain() {
        SearchOutboxEvent event = new SearchOutboxEvent("activity", UUID.randomUUID(), "UPSERT");

        event.failed(new IllegalStateException("Elasticsearch unavailable"));

        assertThat(event.getAttempts()).isEqualTo(1);
        assertThat(event.getLastError()).contains("Elasticsearch unavailable");
        assertThat(event.getNextAttemptAt()).isAfter(event.getCreatedAt());

        event.retry();

        assertThat(event.getAttempts()).isZero();
        assertThat(event.getLastError()).isNull();
        assertThat(event.getNextAttemptAt()).isBeforeOrEqualTo(java.time.Instant.now());
    }

    @Test
    void processedEventRecordsCompletionAndClearsError() {
        SearchOutboxEvent event = new SearchOutboxEvent("journal", UUID.randomUUID(), "DELETE");
        event.failed(new IllegalStateException("temporary"));

        event.processed();

        assertThat(event.getProcessedAt()).isNotNull();
        assertThat(event.getLastError()).isNull();
    }
}
