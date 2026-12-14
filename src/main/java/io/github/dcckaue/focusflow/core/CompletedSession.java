package io.github.dcckaue.focusflow.core;

import java.time.Instant;

/** Minimal portable view of a completed focus session; storage remains platform-specific. */
public interface CompletedSession {
    Instant completedAt();
    int minutes();
}
