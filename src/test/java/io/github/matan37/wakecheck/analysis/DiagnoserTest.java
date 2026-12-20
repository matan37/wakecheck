package io.github.matan37.wakecheck.analysis;

import io.github.matan37.wakecheck.bench.CpuBench;
import io.github.matan37.wakecheck.sys.SystemState;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DiagnoserTest {

    private static final String BALANCED = "381b4222-f694-41f0-9685-ff5bb260df2e";

    private static Measurement m(double single, double all, Boolean ac, Double perf, String plan) {
        return new Measurement(0, new CpuBench.Score(single, all), new SystemState(ac, 90, perf, 2400, plan, "Plan " + plan));
    }

    private static final Measurement BASE = m(2000, 8000, true, 105.0, BALANCED);

    private static boolean mentions(Diagnosis d, String text) {
        return d.reasons().stream().anyMatch(r -> r.contains(text));
    }

    @Test
    void sameSpeedIsOkWithNoFindings() {
        Diagnosis d = Diagnoser.diagnose(BASE, m(1960, 7900, true, 103.0, BALANCED), null);
        assertEquals(Diagnosis.Level.OK, d.level());
        assertTrue(d.reasons().isEmpty(), d.reasons().toString());
    }

    @Test
    void ratioUsesTheWorseOfSingleAndMulti() {
        Diagnosis d = Diagnoser.diagnose(BASE, m(2000, 4000, true, 100.0, BALANCED), null);
        assertEquals(0.5, d.speedRatio(), 1e-9);
        assertEquals(Diagnosis.Level.MUCH_SLOWER, d.level());
    }

    @Test
    void stuckCpuAfterPowerChangeIsTheKnownBug() {
        Measurement batteryBase = m(1800, 7000, false, 95.0, BALANCED);
        Diagnosis d = Diagnoser.diagnose(batteryBase, m(700, 2800, false, 18.0, BALANCED), m(0, 0, true, null, BALANCED).state());
        assertEquals(Diagnosis.Level.MUCH_SLOWER, d.level());
        assertTrue(mentions(d, "low-power state"));
        assertTrue(mentions(d, "plugged in -> battery"));
        assertFalse(mentions(d, "something else"));
    }

    @Test
    void slowButNormalCpuSpeedPointsToOtherPrograms() {
        Diagnosis d = Diagnoser.diagnose(BASE, m(1500, 5000, true, 104.0, BALANCED), null);
        assertEquals(Diagnosis.Level.SLOWER, d.level());
        assertTrue(mentions(d, "something else"));
        assertFalse(mentions(d, "low-power state"));
    }

    @Test
    void batteryVersusPluggedInBaselineIsNotCalledStuck() {
        // what really happened on an ASUS laptop: on battery Armoury Crate switches to "Silent" and the CPU drops to ~0.6 GHz
        Diagnosis d = Diagnoser.diagnose(BASE, m(685, 7147, false, 38.0, "silent-plan"), null);
        assertEquals(Diagnosis.Level.MUCH_SLOWER, d.level());
        assertFalse(mentions(d, "low-power state"));
        assertFalse(mentions(d, "something else"));
        assertTrue(mentions(d, "on battery now"));
        assertTrue(mentions(d, "Plan silent-plan"));
        assertTrue(mentions(d, "while unplugged"));
    }

    @Test
    void batteryAgainstBatteryBaselineIsOk() {
        Measurement batteryBase = m(690, 7100, false, 38.0, "silent-plan");
        Diagnosis d = Diagnoser.diagnose(batteryBase, m(685, 7147, false, 38.0, "silent-plan"), null);
        assertEquals(Diagnosis.Level.OK, d.level());
        assertTrue(d.reasons().isEmpty(), d.reasons().toString());
    }

    @Test
    void powerPlanChangeIsReported() {
        Diagnosis d = Diagnoser.diagnose(BASE, m(2000, 8000, true, 100.0, "a1841308-3541-4fab-bc81-f71556f20b4a"), null);
        assertTrue(mentions(d, "power plan changed"));
    }

    @Test
    void lowCpuSpeedInBaselineIsNotCalledStuck() {
        Measurement lowBase = m(2000, 8000, true, 40.0, BALANCED);
        Diagnosis d = Diagnoser.diagnose(lowBase, m(1500, 6000, true, 38.0, BALANCED), null);
        assertFalse(mentions(d, "low-power state"));
    }

    @Test
    void unknownCpuSpeedIsSaidHonestly() {
        Diagnosis d = Diagnoser.diagnose(BASE, m(1000, 4000, null, null, null), null);
        assertTrue(mentions(d, "didn't report"));
    }
}
