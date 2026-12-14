package io.github.dcckaue.focusflow;

import io.github.dcckaue.focusflow.core.Countdown;
import java.util.function.LongSupplier;

/** Desktop adapter. The portable core owns the countdown state machine. */
final class FocusTimer {
    enum State { READY, RUNNING, PAUSED, FINISHED }
    private final Countdown core;
    FocusTimer(LongSupplier now) { core = new Countdown(now); }
    void reset(int minutes) { core.reset(minutes); }
    void restore(io.github.dcckaue.focusflow.core.FocusSnapshot snapshot, java.time.Instant now, long offset) { core.restore(snapshot,now,offset); }
    State state() { return State.valueOf(core.state().name()); }
    void start() { core.start(); }
    boolean poll() { return core.poll(); }
    boolean pause() { return core.pause(); }
    long remainingMillis() { return core.remainingMillis(); }
    long seconds() { return core.seconds(); }
    double progress() { return core.progress(); }
}
