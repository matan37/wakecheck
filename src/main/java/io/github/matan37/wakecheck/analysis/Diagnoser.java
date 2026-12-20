package io.github.matan37.wakecheck.analysis;

import io.github.matan37.wakecheck.sys.SystemState;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public final class Diagnoser {
    public static final double SLOWER = 0.85;

    public static final double MUCH_SLOWER = 0.60;

    public static final double STUCK_CPU_PERFORMANCE = 50;

    private Diagnoser() {
    }

    public static Diagnosis diagnose(Measurement baseline, Measurement now, SystemState beforeSleep) {
        double ratio = Math.min(now.score().singleThread() / baseline.score().singleThread(),
                now.score().allThreads() / baseline.score().allThreads());
        Diagnosis.Level level = ratio < MUCH_SLOWER ? Diagnosis.Level.MUCH_SLOWER
                : ratio < SLOWER ? Diagnosis.Level.SLOWER : Diagnosis.Level.OK;

        List<String> reasons = new ArrayList<>();
        SystemState b = baseline.state(), n = now.state();

        boolean powerMismatch = b.onAc() != null && n.onAc() != null && !b.onAc().equals(n.onAc());

        boolean stuck = !powerMismatch && n.cpuPerformance() != null && n.cpuPerformance() < STUCK_CPU_PERFORMANCE
                && (b.cpuPerformance() == null || b.cpuPerformance() >= STUCK_CPU_PERFORMANCE);
        if (stuck) {
            reasons.add(f("The CPU is held in a low-power state: under load it runs at %.0f%% of its normal speed%s "
                            + "(after a fresh boot: %s).", n.cpuPerformance(),
                    n.cpuMhz() != null ? f(" (~%.1f GHz)", n.cpuMhz() / 1000.0) : "",
                    b.cpuPerformance() != null ? f("%.0f%%", b.cpuPerformance()) : "unknown"));
        }

        boolean powerChangedWhileAsleep = beforeSleep != null && beforeSleep.onAc() != null && n.onAc() != null
                && !beforeSleep.onAc().equals(n.onAc());
        if (powerChangedWhileAsleep) {
            reasons.add(f("The power source changed while the PC was asleep (%s -> %s). This is a known trigger for "
                            + "the CPU getting stuck at a low speed on several HP, ASUS and Framework laptops. Workarounds "
                            + "people report: plug the charger in and out once, or hibernate and resume. Lasting fix: "
                            + "BIOS/chipset updates from the laptop maker.",
                    beforeSleep.onAc() ? "plugged in" : "battery", n.onAc() ? "plugged in" : "battery"));
        }

        if (powerMismatch && level != Diagnosis.Level.OK) {
            boolean planChanged = b.powerPlanGuid() != null && n.powerPlanGuid() != null
                    && !Objects.equals(b.powerPlanGuid(), n.powerPlanGuid());
            reasons.add(f("You're %s now, but the only baseline was measured %s. Many laptops slow down a lot on battery "
                            + "on purpose%s, so this can't tell a sleep problem apart from normal battery saving. "
                            + "Run 'baseline' once while %s to fix that.",
                    n.onAc() ? "plugged in" : "on battery", b.onAc() ? "plugged in" : "on battery",
                    planChanged ? f(" (the power plan switched to \"%s\")", name(n)) : "",
                    n.onAc() ? "plugged in" : "unplugged"));
        } else if (b.powerPlanGuid() != null && n.powerPlanGuid() != null && !Objects.equals(b.powerPlanGuid(), n.powerPlanGuid())) {
            reasons.add(f("The Windows power plan changed: \"%s\" -> \"%s\".", name(b), name(n)));
        }

        if (level != Diagnosis.Level.OK && !stuck && !powerMismatch && n.cpuPerformance() != null) {
            reasons.add("CPU speed itself looks normal, so something else is eating the CPU (a background program "
                    + "catching up after sleep, an update, an antivirus scan). Task Manager or FanHunter can show which.");
        }
        if (level != Diagnosis.Level.OK && n.cpuPerformance() == null) {
            reasons.add("Windows didn't report the CPU speed, so the cause can't be narrowed down further.");
        }
        return new Diagnosis(ratio, level, reasons);
    }

    private static String name(SystemState s) {
        return s.powerPlanName() != null ? s.powerPlanName() : s.powerPlanGuid();
    }

    private static String f(String format, Object... args) {
        return String.format(Locale.ROOT, format, args);
    }
}
