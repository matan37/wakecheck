package io.github.matan37.wakecheck.bench;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

public final class CpuBench {


    public record Score(double singleThread, double allThreads) {
    }

    private static final int BLOCK = 200_000;

    private CpuBench() {
    }

    public static Score run(long millisPerPart) {
        warmUp();
        double single = measure(1, millisPerPart);
        double all = measure(Runtime.getRuntime().availableProcessors(), millisPerPart);
        return new Score(single, all);
    }


    private static void warmUp() {
        measure(1, 300);
    }


    public static double measure(int threads, long millis) {
        AtomicLong blocks = new AtomicLong();
        long end = System.nanoTime() + millis * 1_000_000;
        List<Thread> workers = new ArrayList<>();
        for (int t = 0; t < threads; t++) {
            int seed = t + 1;
            workers.add(Thread.ofPlatform().daemon().start(() -> {
                long x = seed, done = 0;
                while (System.nanoTime() < end) {
                    x = block(x);
                    done++;
                }
                blocks.addAndGet(done);
                if (x == 42) System.out.print("");
            }));
        }
        for (Thread w : workers) {
            try {
                w.join();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        return blocks.get() / (millis / 1000.0);
    }


    static long block(long x) {
        for (int i = 0; i < BLOCK; i++) {
            x ^= x << 13;
            x ^= x >>> 7;
            x ^= x << 17;
            x *= 0x9E3779B97F4A7C15L;
        }
        return x;
    }
}
