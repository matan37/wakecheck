package io.github.matan37.wakecheck.io;

import io.github.matan37.wakecheck.analysis.Diagnoser;
import io.github.matan37.wakecheck.analysis.Measurement;
import io.github.matan37.wakecheck.bench.CpuBench;
import io.github.matan37.wakecheck.sys.SystemState;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class StoreTest {

    @Test
    void baselineRoundTrip() throws Exception {
        Store store = new Store(Files.createTempDirectory("wakecheck"));
        assertTrue(store.loadBaseline(true).isEmpty());
        Measurement m = new Measurement(1234, new CpuBench.Score(2074.5, 8127.25),
                new SystemState(true, 91, 104.5, 2400, "381b4222-f694-41f0-9685-ff5bb260df2e", "Zrównoważony"));
        store.saveBaseline(m);
        assertEquals(m, store.loadBaseline(true).orElseThrow());
    }

    @Test
    void pluggedInAndBatteryBaselinesAreKeptApart() throws Exception {
        Store store = new Store(Files.createTempDirectory("wakecheck"));
        Measurement plugged = new Measurement(1, new CpuBench.Score(2400, 22000), new SystemState(true, 92, 155.0, 2688, "a", "Dengeli"));
        Measurement battery = new Measurement(2, new CpuBench.Score(685, 7147), new SystemState(false, 93, 38.0, 1558, "b", "Silent"));

        store.saveBaseline(plugged);
        // no battery baseline yet: fall back to the plugged-in one
        assertEquals(plugged, store.baselineFor(false).orElseThrow());

        store.saveBaseline(battery);
        assertEquals(battery, store.baselineFor(false).orElseThrow());
        assertEquals(plugged, store.baselineFor(true).orElseThrow());
        assertEquals(plugged, store.baselineFor(null).orElseThrow());
    }

    @Test
    void oldSingleBaselineFileStillWorks() throws Exception {
        Path dir = Files.createTempDirectory("wakecheck");
        Files.writeString(dir.resolve("baseline.properties"), "time=5\nsingle=2000.0\nall=8000.0\nonAc=true\n");
        Measurement m = new Store(dir).baselineFor(false).orElseThrow();
        assertEquals(2000.0, m.score().singleThread(), 1e-9);
    }

    @Test
    void baselineWithUnknownsRoundTrip() throws Exception {
        Store store = new Store(Files.createTempDirectory("wakecheck"));
        Measurement m = new Measurement(1, new CpuBench.Score(1, 2), SystemState.UNKNOWN);
        store.saveBaseline(m);
        assertEquals(m, store.loadBaseline(null).orElseThrow());
    }

    @Test
    void logWritesHeaderOnce() throws Exception {
        Path dir = Files.createTempDirectory("wakecheck");
        Store store = new Store(dir);
        Measurement base = new Measurement(1, new CpuBench.Score(100, 400), SystemState.UNKNOWN);
        Measurement now = new Measurement(2, new CpuBench.Score(50, 200), SystemState.UNKNOWN);
        store.log("baseline", 0, base, null, null);
        store.log("wake", 42.5, now, Diagnoser.diagnose(base, now, null), SystemState.UNKNOWN);
        List<String> lines = Files.readAllLines(store.logFile());
        assertEquals(3, lines.size());
        assertTrue(lines.get(0).startsWith("epoch_millis,event"));
        assertTrue(lines.get(2).startsWith("2,wake,42.500,50.000,200.000,0.500,MUCH_SLOWER"), lines.get(2));
        assertEquals(lines.get(0).split(",", -1).length, lines.get(2).split(",", -1).length);
    }
}
