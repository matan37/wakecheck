package io.github.matan37.wakecheck.analysis;

import java.util.List;

public record Diagnosis(double speedRatio, Level level, List<String> reasons) {

    public enum Level { OK, SLOWER, MUCH_SLOWER }
}
