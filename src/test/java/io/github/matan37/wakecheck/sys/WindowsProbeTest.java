package io.github.matan37.wakecheck.sys;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WindowsProbeTest {

    private static final String PLAN = "plan=Power Scheme GUID: 381b4222-f694-41f0-9685-ff5bb260df2e  (Balanced)";

    @Test
    void parsesPluggedInWithCpuNumbers() {
        SystemState s = WindowsProbe.parse("battery_status=2\r\nbattery_percent=87\r\ncpu_performance=112.5\r\ncpu_base_mhz=2400\r\n" + PLAN);
        assertEquals(Boolean.TRUE, s.onAc());
        assertEquals(87, s.batteryPercent());
        assertEquals(112.5, s.cpuPerformance(), 1e-9);
        assertEquals(2700, s.cpuMhz());
        assertEquals("381b4222-f694-41f0-9685-ff5bb260df2e", s.powerPlanGuid());
        assertEquals("Balanced", s.powerPlanName());
        assertEquals("plugged in 87%", s.powerText());
    }

    @Test
    void dischargingMeansBattery() {
        assertEquals(Boolean.FALSE, WindowsProbe.parse("battery_status=1").onAc());
        assertEquals(Boolean.FALSE, WindowsProbe.parse("battery_status=4").onAc());
    }

    @Test
    void chargingStatesMeanPluggedIn() {
        for (int code : new int[]{2, 3, 6, 7, 8, 9, 11}) {
            assertEquals(Boolean.TRUE, WindowsProbe.parse("battery_status=" + code).onAc(), "code " + code);
        }
    }

    @Test
    void desktopWithoutBatteryIsUnknown() {
        SystemState s = WindowsProbe.parse("battery_status=\r\nbattery_percent=\r\n" + PLAN);
        assertNull(s.onAc());
        assertNull(s.batteryPercent());
        assertEquals("unknown", s.powerText());
        assertEquals("Balanced", s.powerPlanName());
    }

    @Test
    void planNameInOtherLanguageStillWorks() {

        SystemState s = WindowsProbe.parse("plan=GUID schematu zasilania: 8C5E7FDA-E8BF-4A96-9A85-A6E23A8C635C  (Wysoka wydajność)");
        assertEquals("8c5e7fda-e8bf-4a96-9a85-a6e23a8c635c", s.powerPlanGuid());
        assertEquals("Wysoka wydajność", s.powerPlanName());
    }

    @Test
    void garbageGivesUnknownInsteadOfCrashing() {
        SystemState s = WindowsProbe.parse("something went wrong\r\ncpu_performance=n/a");
        assertNull(s.cpuPerformance());
        assertNull(s.cpuMhz());
        assertNull(s.powerPlanGuid());
    }
}
