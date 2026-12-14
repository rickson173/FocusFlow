package io.github.dcckaue.focusflow;

import java.util.function.LongSupplier;

/** Virtual monotonic clock, used only for countdown timing. */
final class DebugClock {
    private final LongSupplier source;
    private long anchor, value;
    private int rate = 1;
    DebugClock(LongSupplier source) { this.source = source; anchor = source.getAsLong(); }
    long now() { return value + Math.max(0, source.getAsLong() - anchor) * rate; }
    int rate() { return rate; }
    void setRate(int next) {
        if (next < 1 || next > 120) throw new IllegalArgumentException("Invalid rate");
        long t = source.getAsLong(); value += Math.max(0, t-anchor)*rate; anchor=t; rate=next;
    }
    void advance(long seconds) { if (seconds < 0) throw new IllegalArgumentException(); value += seconds*1_000_000_000L; }
}
