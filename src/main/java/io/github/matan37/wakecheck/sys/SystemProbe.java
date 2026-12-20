package io.github.matan37.wakecheck.sys;

public interface SystemProbe {


    SystemState power();


    SystemState full();

    SystemProbe NONE = new SystemProbe() {
        public SystemState power() {
            return SystemState.UNKNOWN;
        }

        public SystemState full() {
            return SystemState.UNKNOWN;
        }
    };

    static SystemProbe forThisOs() {
        return System.getProperty("os.name").toLowerCase().contains("win") ? new WindowsProbe() : NONE;
    }
}
