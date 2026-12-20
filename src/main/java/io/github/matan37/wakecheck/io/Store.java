package io.github.matan37.wakecheck.io;

import io.github.matan37.wakecheck.analysis.Diagnosis;
import io.github.matan37.wakecheck.analysis.Measurement;
import io.github.matan37.wakecheck.bench.CpuBench;
import io.github.matan37.wakecheck.sys.SystemState;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Locale;
import java.util.Optional;
import java.util.Properties;

public final class Store {
    private final Path dir;

    public Store(Path dir) {
        this.dir = dir;
    }

    public static Store inHomeFolder() {
        return new Store(Path.of(System.getProperty("user.home"), ".wakecheck"));
    }

    public Path dir() {
        return dir;
    }

    public Path logFile() {
        return dir.resolve("log.csv");
    }

    public void saveBaseline(Measurement m) throws IOException {
        Files.createDirectories(dir);
        Properties p = new Properties();
        p.setProperty("time", Long.toString(m.epochMillis()));
        p.setProperty("single", Double.toString(m.score().singleThread()));
        p.setProperty("all", Double.toString(m.score().allThreads()));
        put(p, "onAc", m.state().onAc());
        put(p, "batteryPercent", m.state().batteryPercent());
        put(p, "cpuPerformance", m.state().cpuPerformance());
        put(p, "cpuBaseMhz", m.state().cpuBaseMhz());
        put(p, "planGuid", m.state().powerPlanGuid());
        put(p, "planName", m.state().powerPlanName());
        try (Writer w = Files.newBufferedWriter(fileFor(m.state().onAc()), StandardCharsets.UTF_8)) {
            p.store(w, "WakeCheck baseline - measured after a fresh boot");
        }
    }

    private Path fileFor(Boolean onAc) {
        return dir.resolve(Boolean.FALSE.equals(onAc) ? "baseline-battery.properties" : "baseline-plugged.properties");
    }

    public Optional<Measurement> loadBaseline(Boolean onAc) throws IOException {
        Optional<Measurement> m = read(fileFor(onAc));
        return m.isEmpty() && !Boolean.FALSE.equals(onAc) ? read(dir.resolve("baseline.properties")) : m;
    }

    public Optional<Measurement> baselineFor(Boolean onAc) throws IOException {
        Optional<Measurement> same = loadBaseline(onAc);
        if (same.isPresent()) return same;
        return loadBaseline(Boolean.FALSE.equals(onAc) ? Boolean.TRUE : Boolean.FALSE);
    }

    private Optional<Measurement> read(Path file) throws IOException {
        if (!Files.exists(file)) return Optional.empty();
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            p.load(r);
        }
        SystemState s = new SystemState(
                p.containsKey("onAc") ? Boolean.valueOf(p.getProperty("onAc")) : null,
                p.containsKey("batteryPercent") ? Integer.valueOf(p.getProperty("batteryPercent")) : null,
                p.containsKey("cpuPerformance") ? Double.valueOf(p.getProperty("cpuPerformance")) : null,
                p.containsKey("cpuBaseMhz") ? Integer.valueOf(p.getProperty("cpuBaseMhz")) : null,
                p.getProperty("planGuid"), p.getProperty("planName"));
        return Optional.of(new Measurement(Long.parseLong(p.getProperty("time")),
                new CpuBench.Score(Double.parseDouble(p.getProperty("single")), Double.parseDouble(p.getProperty("all"))), s));
    }

    public void log(String event, double sleptMinutes, Measurement m, Diagnosis d, SystemState beforeSleep) throws IOException {
        Files.createDirectories(dir);
        Path file = logFile();
        boolean header = !Files.exists(file);
        String row = String.join(",",
                Long.toString(m.epochMillis()), event, f(sleptMinutes),
                f(m.score().singleThread()), f(m.score().allThreads()),
                d == null ? "" : f(d.speedRatio()), d == null ? "" : d.level().name(),
                str(m.state().cpuPerformance()), str(m.state().cpuMhz()),
                str(beforeSleep == null ? null : beforeSleep.onAc()), str(m.state().onAc()),
                str(m.state().powerPlanGuid()));
        try (Writer w = Files.newBufferedWriter(file, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND)) {
            if (header) w.write("epoch_millis,event,slept_min,single,all,speed_ratio,level,cpu_perf_pct,cpu_mhz,"
                    + "ac_before_sleep,ac_now,power_plan\n");
            w.write(row + "\n");
        }
    }

    private static void put(Properties p, String key, Object value) {
        if (value != null) p.setProperty(key, value.toString());
    }

    private static String str(Object o) {
        return o == null ? "" : o.toString();
    }

    private static String f(double d) {
        return String.format(Locale.ROOT, "%.3f", d);
    }
}
