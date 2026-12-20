package io.github.matan37.wakecheck;

import io.github.matan37.wakecheck.analysis.Diagnoser;
import io.github.matan37.wakecheck.analysis.Diagnosis;
import io.github.matan37.wakecheck.analysis.Measurement;
import io.github.matan37.wakecheck.analysis.Measurer;
import io.github.matan37.wakecheck.bench.CpuBench;
import io.github.matan37.wakecheck.io.Store;
import io.github.matan37.wakecheck.sys.SystemProbe;
import io.github.matan37.wakecheck.watch.Watcher;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

public final class WakeCheck {
    private static final long MS_PER_PART = 2000;

    public static void main(String[] args) throws Exception {
        String cmd = args.length > 0 ? args[0] : "help";
        SystemProbe probe = SystemProbe.forThisOs();
        Measurer measurer = new Measurer(probe, MS_PER_PART);
        Store store = Store.inHomeFolder();

        switch (cmd) {
            case "baseline" -> baseline(measurer, store);
            case "check" -> check(measurer, store);
            case "watch" -> watch(probe, measurer, store, args.length > 1 ? Double.parseDouble(args[1]) : 24 * 7);
            default -> usage();
        }
    }

    private static void baseline(Measurer measurer, Store store) throws Exception {
        System.out.println("Measuring normal speed 3 times (about 20 s). Close heavy programs and don't touch the PC...");
        List<Measurement> runs = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            Measurement m = measurer.measure();
            runs.add(m);
            System.out.printf("  run %d: single-thread %.0f, all threads %.0f, %s%n", i + 1,
                    m.score().singleThread(), m.score().allThreads(), describe(m));
        }

        runs.sort(Comparator.comparingDouble(m -> m.score().singleThread()));
        Measurement median = runs.get(1);
        store.saveBaseline(median);
        store.log("baseline", 0, median, null, null);
        boolean battery = Boolean.FALSE.equals(median.state().onAc());
        System.out.println("\nSaved as the normal speed " + (battery ? "on battery." : "when plugged in."));
        if (store.loadBaseline(!battery).isEmpty()) {
            System.out.println("Laptops are often much slower on battery on purpose. To compare like with like, also run");
            System.out.println("'baseline' once " + (battery ? "plugged in" : "unplugged (a fresh restart is best)") + ".");
        }
        System.out.println("Then run 'watch' and use sleep mode as usual.");
    }

    private static void check(Measurer measurer, Store store) throws Exception {
        Measurement now = measurer.measure();
        Optional<Measurement> baseline = store.baselineFor(now.state().onAc());
        System.out.printf("Now: single-thread %.0f, all threads %.0f, %s%n",
                now.score().singleThread(), now.score().allThreads(), describe(now));
        if (baseline.isEmpty()) {
            System.out.println("\nNo baseline yet. Restart the PC, then run: java -jar wakecheck.jar baseline");
            return;
        }
        Diagnosis d = Diagnoser.diagnose(baseline.get(), now, null);
        store.log("check", 0, now, d, null);
        System.out.printf("%nSpeed: %.0f%% of normal -> %s%n", d.speedRatio() * 100, d.level());
        d.reasons().forEach(r -> System.out.println("  * " + r));
    }

    private static void watch(SystemProbe probe, Measurer measurer, Store store, double hours) throws Exception {
        if (store.baselineFor(Boolean.TRUE).isEmpty()) {
            System.out.println("No baseline yet. Restart the PC, then run: java -jar wakecheck.jar baseline");
            return;
        }
        System.out.println("Watching for wake-ups from sleep. Leave this window open (it can be minimized).");
        System.out.println("Each wake-up is checked 30, 60 and 90 s after waking. Log: " + store.logFile());
        new Watcher(probe, measurer, store, System.out::println,
                5_000, 30_000, 30_000, 3).run((long) (hours * 3_600_000));
    }

    private static String describe(Measurement m) {
        var s = m.state();
        StringBuilder sb = new StringBuilder("power: " + s.powerText());
        if (s.cpuPerformance() != null) sb.append(String.format(", CPU under load: %.0f%% of nominal", s.cpuPerformance()));
        if (s.cpuMhz() != null) sb.append(" (~").append(s.cpuMhz()).append(" MHz)");
        if (s.powerPlanName() != null) sb.append(", plan: ").append(s.powerPlanName());
        return sb.toString();
    }

    private static void usage() {
        System.out.println("""
                WakeCheck - does your laptop come back slow after sleep?

                  baseline        measure normal speed (right after a fresh restart; once plugged in, once on battery)
                  check           measure now and compare with the baseline
                  watch [hours]   check automatically after every wake-up (default: one week)
                """);
    }
}
