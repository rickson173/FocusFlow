package io.github.dcckaue.focusflow;

/** Standalone test; run with java -ea after compiling FocusTimer and this class. */
public final class FocusTimerTest {
    public static void main(String[] args) {
        long[] n = {0}; FocusTimer t = new FocusTimer(() -> n[0]);
        assert t.seconds() == 3000;
        t.reset(1); t.start(); n[0] += 20_400_000_000L;
        assert t.seconds() == 40; assert !t.pause();
        n[0] += 100_000_000_000L; assert t.seconds() == 40;
        t.start(); n[0] += 39_599_999_999L; assert !t.poll();
        n[0]++; assert t.poll(); assert !t.poll(); assert t.seconds() == 0;
        t.reset(10); assert t.seconds() == 600; t.start(); n[0] += 600_000_000_000L;
        assert t.pause(); assert !t.poll();
        t.reset(50); assert t.state() == FocusTimer.State.READY; assert t.progress() == 0;
        System.out.println("FocusTimer: OK");
    }
}
