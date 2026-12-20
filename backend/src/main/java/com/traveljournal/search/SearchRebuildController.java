package com.traveljournal.search;

import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController @RequestMapping("/api/v1/search")
public class SearchRebuildController {
    private final SearchIndexService search;
    private final SearchOutboxService outbox;
    public SearchRebuildController(SearchIndexService search, SearchOutboxService outbox) { this.search = search; this.outbox = outbox; }
    public record RebuildResult(String status, long failedEvents) {}
    public record RetryResult(long retriedEvents) {}

    @PostMapping("/rebuild")
    public RebuildResult rebuild(Authentication ignored) {
        try { search.rebuildIndexes(); return new RebuildResult("rebuilt", outbox.failedCount()); }
        catch (IOException failure) { throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Could not rebuild search indexes", failure); }
    }
    @PostMapping("/outbox/retry-failed")
    public RetryResult retryFailed(Authentication ignored) { return new RetryResult(outbox.retryFailed()); }
}
