package io.github.matan37.wakecheck.watch;

import io.github.matan37.wakecheck.analysis.Diagnoser;
import io.github.matan37.wakecheck.analysis.Diagnosis;
import io.github.matan37.wakecheck.analysis.Measurement;
import io.github.matan37.wakecheck.analysis.Measurer;
import io.github.matan37.wakecheck.io.Store;
import io.github.matan37.wakecheck.sys.SystemProbe;
import io.github.matan37.wakecheck.sys.SystemState;

import java.io.IOException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.function.Consumer;

public final class Watcher {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.systemDefault());

    private final SystemProbe probe;
    private final Measurer measurer;
    private final Store store;
    private final Consumer<String> out;

    /** How often the loop wakes up, and how long to wait after a wake-up before measuring. */
    private final long tickMs, settleMs, betweenChecksMs;
    private final int checksAfterWake;

    public Watcher(SystemProbe probe, Measurer measurer, Store store, Consumer<String> out,
                   long tickMs, long settleMs, long betweenChecksMs, int checksAfterWake) {
        this.probe = probe;
        this.measurer = measurer;
        this.store = store;
        this.out = out;
        this.tickMs = tickMs;
        this.settleMs = settleMs;
        this.betweenChecksMs = betweenChecksMs;
        this.checksAfterWake = checksAfterWake;
    }

    public void run(long maxRuntimeMs) throws InterruptedException, IOException {
        long stopAt = System.currentTimeMillis() + maxRuntimeMs;
        SystemState lastPower = probe.power();
        long lastPowerRead = System.currentTimeMillis();

        while (System.currentTimeMillis() < stopAt) {
            long before = System.currentTimeMillis();
            Thread.sleep(tickMs);
            long slept = WakeDetector.sleptMillis(tickMs, System.currentTimeMillis() - before);

            if (slept > 0) {
                onWake(slept, lastPower);
                lastPower = probe.power();
                lastPowerRead = System.currentTimeMillis();
            } else if (System.currentTimeMillis() - lastPowerRead >= 60_000) {
                lastPower = probe.power(); // remember the state we'll go to sleep in
                lastPowerRead = System.currentTimeMillis();
            }
        }
    }

    private void onWake(long sleptMs, SystemState beforeSleep) throws InterruptedException, IOException {
        double minutes = sleptMs / 60_000.0;
        String asleep = sleptMs < 120_000 ? (sleptMs / 1000) + " s" : String.format("%.0f min", minutes);
        out.accept(String.format("%n[%s] Woke up after %s asleep (went to sleep: %s). Letting Windows settle...",
                TIME.format(Instant.now()), asleep, beforeSleep.powerText()));
        Thread.sleep(settleMs);

        Diagnosis first = null, last = null;
        Boolean lastOnAc = null;
        for (int i = 0; i < checksAfterWake; i++) {
            if (i > 0) Thread.sleep(betweenChecksMs);
            Measurement m = measurer.measure();
            Measurement baseline = store.baselineFor(m.state().onAc()).orElseThrow();
            Diagnosis d = Diagnoser.diagnose(baseline, m, beforeSleep);
            store.log("wake", minutes, m, d, beforeSleep);
            long secondsAfterWake = (settleMs + i * betweenChecksMs) / 1000;
            out.accept(String.format("  +%3d s: speed %3.0f%% of normal (%s)%s", secondsAfterWake, d.speedRatio() * 100,
                    d.level(), m.state().cpuMhz() != null ? ", CPU ~" + m.state().cpuMhz() + " MHz under load" : ""));
            lastOnAc = m.state().onAc();
            if (first == null) first = d;
            last = d;
        }

        if (first.level() == Diagnosis.Level.OK) {
            out.accept("  -> Came back at its normal speed" + (lastOnAc == null ? "" : lastOnAc ? " for plugged in" : " on battery") + ".");
        } else if (last.level() == Diagnosis.Level.OK) {
            out.accept("  -> Slow right after waking, but recovered on its own.");
        } else {
            out.accept(String.format("  -> STILL SLOW %d s after waking. Findings:", (settleMs + (checksAfterWake - 1) * betweenChecksMs) / 1000));
            last.reasons().forEach(r -> out.accept("     * " + r));
        }
    }
}
