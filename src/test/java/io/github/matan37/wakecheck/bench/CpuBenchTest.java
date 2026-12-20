package io.github.matan37.wakecheck.bench;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CpuBenchTest {

    @Test
    void blockIsDeterministic() {
        assertEquals(CpuBench.block(42), CpuBench.block(42));
        assertTrue(CpuBench.block(42) != CpuBench.block(43));
    }

    @Test
    void scoresArePositiveAndAllThreadsIsNotSlowerThanOne() {
        CpuBench.Score s = CpuBench.run(300);
        assertTrue(s.singleThread() > 0);
        assertTrue(s.allThreads() > s.singleThread() * 0.8, s.toString());
    }
}
