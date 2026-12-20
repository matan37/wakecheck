package io.github.matan37.wakecheck.watch;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WakeDetectorTest {

    @Test
    void normalTickIsNotSleep() {
        assertEquals(0, WakeDetector.sleptMillis(5000, 5003));
    }

    @Test
    void busySystemDelayIsNotSleep() {
        assertEquals(0, WakeDetector.sleptMillis(5000, 5000 + 20_000));
    }

    @Test
    void longGapIsSleep() {
        assertEquals(3_600_000, WakeDetector.sleptMillis(5000, 5000 + 3_600_000));
    }

    @Test
    void clockGoingBackIsNotSleep() {
        assertEquals(0, WakeDetector.sleptMillis(5000, -60_000));
    }
}
