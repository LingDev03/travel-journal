package com.traveljournal.trip;

import com.traveljournal.user.UserRepository;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TripActivityService {
    private final TripActivityLogRepository logs;
    private final UserRepository users;

    public TripActivityService(TripActivityLogRepository logs, UserRepository users) {
        this.logs = logs; this.users = users;
    }

    @Transactional
    public void record(UUID tripId, UUID actorId, String action, String entityType, UUID entityId, Map<String, Object> metadata) {
        logs.save(new TripActivityLog(tripId, actorId, action, entityType, entityId, metadata));
    }

    @Transactional(readOnly = true)
    public List<FeedItem> list(UUID tripId, int limit) {
        return logs.findByTripIdOrderByCreatedAtDescIdDesc(tripId, PageRequest.of(0, Math.max(1, Math.min(limit, 100))))
                .stream().map(log -> new FeedItem(log.getId().toString(), log.getAction(), log.getEntityType(),
                        log.getEntityId() == null ? null : log.getEntityId().toString(), log.getMetadata(),
                        log.getActorId().toString(), users.findById(log.getActorId()).map(u -> u.getDisplayName()).orElse("Unknown"), log.getCreatedAt())).toList();
    }

    public record FeedItem(String id, String action, String entityType, String entityId, Map<String, Object> metadata,
                           String actorId, String actorName, java.time.Instant createdAt) {}
}
