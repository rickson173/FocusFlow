package io.github.dcckaue.focusflow.core;

import java.time.Instant;
import java.util.UUID;
import java.util.Objects;

/** Transport-neutral immutable event. Sequence is local to its originating device. */
public record SyncEvent(UUID eventId, UUID deviceId, long sequence, Instant occurredAt,
        String entityType, String entityId, String action, long baseVersion, long version,
        UUID parentEventId, String beforeJson, String afterJson, String origin, UUID batchId) {
    public SyncEvent {
        Objects.requireNonNull(eventId); Objects.requireNonNull(deviceId); Objects.requireNonNull(occurredAt);
        Objects.requireNonNull(entityType); Objects.requireNonNull(entityId); Objects.requireNonNull(action); Objects.requireNonNull(origin);
        if(sequence<1 || baseVersion<0 || version!=baseVersion+1 || (baseVersion==0)!=(parentEventId==null)) throw new IllegalArgumentException("Invalid event version");
    }
}
