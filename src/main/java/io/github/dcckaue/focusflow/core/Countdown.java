package io.github.dcckaue.focusflow.core;

import java.util.function.LongSupplier;

/** Independent, monotonic countdown. A completed interval is reported exactly once. */
public final class Countdown {
    public enum State { READY, RUNNING, PAUSED, FINISHED }
    private final LongSupplier now;
    private State state = State.READY;
    private long remaining, started, total;
    public Countdown(LongSupplier now) { this.now = now; reset(50); }
    public void reset(int minutes) {
        if (minutes < 1 || minutes > 180) throw new IllegalArgumentException("Invalid duration");
        total = remaining = minutes * 60_000_000_000L;
        state = State.READY;
    }
    /** Restore once from a UTC snapshot, then use the local monotonic clock. */
    public void restore(FocusSnapshot snapshot, java.time.Instant nowUtc, long sourceMinusReceiverMillis) {
        reset(snapshot.durationMinutes()); remaining=snapshot.remainingAt(nowUtc,sourceMinusReceiverMillis)*1_000_000L;
        state=snapshot.state()==FocusSnapshot.State.PAUSED?State.PAUSED:State.RUNNING;started=now.getAsLong();
    }
    public State state() { return state; }
    public void start() {
        if (state == State.READY || state == State.PAUSED) { started = now.getAsLong(); state = State.RUNNING; }
    }
    public boolean poll() {
        if (state != State.RUNNING) return false;
        if (remainingNow() == 0) { remaining = 0; state = State.FINISHED; return true; }
        return false;
    }
    public boolean pause() {
        if (state != State.RUNNING) return false;
        remaining = remainingNow();
        if (remaining == 0) { state = State.FINISHED; return true; }
        state = State.PAUSED; return false;
    }
    private long remainingNow() { return state == State.RUNNING ? Math.max(0, remaining - Math.max(0, now.getAsLong() - started)) : remaining; }
    public long remainingMillis() { return (remainingNow()+999_999L)/1_000_000L; }
    public long seconds() { return (remainingNow() + 999_999_999L) / 1_000_000_000L; }
    public double progress() { return 1.0 - (double) remainingNow() / total; }
}
