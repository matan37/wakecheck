package io.github.matan37.wakecheck.sys;

public record SystemState(Boolean onAc, Integer batteryPercent, Double cpuPerformance, Integer cpuBaseMhz,
                          String powerPlanGuid, String powerPlanName) {

    public static final SystemState UNKNOWN = new SystemState(null, null, null, null, null, null);


    public Integer cpuMhz() {
        if (cpuPerformance == null || cpuBaseMhz == null) return null;
        return (int) Math.round(cpuBaseMhz * cpuPerformance / 100.0);
    }

    public String powerText() {
        if (onAc == null) return "unknown";
        return (onAc ? "plugged in" : "battery") + (batteryPercent != null ? " " + batteryPercent + "%" : "");
    }
}
