package io.github.matan37.wakecheck.analysis;

import io.github.matan37.wakecheck.bench.CpuBench;
import io.github.matan37.wakecheck.sys.SystemState;

public record Measurement(long epochMillis, CpuBench.Score score, SystemState state) {
}
