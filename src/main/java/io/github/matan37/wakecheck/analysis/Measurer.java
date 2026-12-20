package io.github.matan37.wakecheck.analysis;

import io.github.matan37.wakecheck.bench.CpuBench;
import io.github.matan37.wakecheck.sys.SystemProbe;

import java.util.concurrent.atomic.AtomicBoolean;

public final class Measurer {

    private final SystemProbe probe;
    private final long millisPerPart;

    public Measurer(SystemProbe probe, long millisPerPart) {
        this.probe = probe;
        this.millisPerPart = millisPerPart;
    }

    public Measurement measure() {
        CpuBench.Score score = CpuBench.run(millisPerPart);

        AtomicBoolean busy = new AtomicBoolean(true);
        Thread load = Thread.ofPlatform().daemon().start(() -> {
            long x = 1;
            while (busy.get()) for (int i = 0; i < 100_000; i++) x = (x ^ (x << 13)) * 31 + i;
            if (x == 42) System.out.print("");  // keeps the loop from being optimized away
        });
        try {
            return new Measurement(System.currentTimeMillis(), score, probe.full());
        } finally {
            busy.set(false);
            try {
                load.join();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }
}
