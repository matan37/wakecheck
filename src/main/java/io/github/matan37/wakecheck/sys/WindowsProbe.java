package io.github.matan37.wakecheck.sys;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class WindowsProbe implements SystemProbe {

    private static final String POWER_SCRIPT = """
            $o = @()
            $b = Get-CimInstance Win32_Battery | Select-Object -First 1
            $o += "battery_status=" + $b.BatteryStatus
            $o += "battery_percent=" + $b.EstimatedChargeRemaining
            $o += "plan=" + (powercfg /getactivescheme)
            """;


    private static final String CPU_SCRIPT = """
            $f = "Name='_Total'"
            $null = Get-CimInstance Win32_PerfFormattedData_Counters_ProcessorInformation -Filter $f
            Start-Sleep -Milliseconds 1000
            $p = Get-CimInstance Win32_PerfFormattedData_Counters_ProcessorInformation -Filter $f
            $o += "cpu_performance=" + $p.PercentProcessorPerformance
            $o += "cpu_base_mhz=" + $p.ProcessorFrequency
            """;


    private static final String OUTPUT = """
            [Console]::OutputEncoding = [System.Text.Encoding]::UTF8
            $o -join "`n"
            """;


    static final Set<Integer> AC_CODES = Set.of(2, 3, 6, 7, 8, 9, 11);

    static final Set<Integer> BATTERY_CODES = Set.of(1, 4, 5);

    private static final Pattern GUID = Pattern.compile("([0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12})");
    private static final Pattern NAME_IN_PARENS = Pattern.compile("\\(([^)]*)\\)\\s*$");

    @Override
    public SystemState power() {
        return parse(run(POWER_SCRIPT + OUTPUT));
    }

    @Override
    public SystemState full() {
        return parse(run(POWER_SCRIPT + CPU_SCRIPT + OUTPUT));
    }


    public static SystemState parse(String output) {
        Map<String, String> kv = new HashMap<>();
        for (String line : output.split("\\R")) {
            int eq = line.indexOf('=');
            if (eq > 0) kv.put(line.substring(0, eq).trim(), line.substring(eq + 1).trim());
        }
        Integer status = toInt(kv.get("battery_status"));
        Boolean onAc = status == null ? null : AC_CODES.contains(status) ? Boolean.TRUE
                : BATTERY_CODES.contains(status) ? Boolean.FALSE : null;

        String plan = kv.getOrDefault("plan", "");
        Matcher g = GUID.matcher(plan);
        Matcher n = NAME_IN_PARENS.matcher(plan);
        return new SystemState(onAc, toInt(kv.get("battery_percent")),
                toDouble(kv.get("cpu_performance")), toInt(kv.get("cpu_base_mhz")),
                g.find() ? g.group(1).toLowerCase() : null, n.find() ? n.group(1).trim() : null);
    }

    private static String run(String script) {
        String encoded = Base64.getEncoder().encodeToString(script.getBytes(StandardCharsets.UTF_16LE));
        try {
            Process p = new ProcessBuilder(List.of("powershell", "-NoProfile", "-NonInteractive", "-EncodedCommand", encoded))
                    .redirectErrorStream(true).start();
            String out;
            try (InputStream in = p.getInputStream()) {
                out = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            }
            p.waitFor();
            return out;
        } catch (IOException e) {
            return "";
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return "";
        }
    }

    private static Integer toInt(String s) {
        try {
            return s == null || s.isBlank() ? null : (int) Math.round(Double.parseDouble(s.replace(',', '.')));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static Double toDouble(String s) {
        try {
            return s == null || s.isBlank() ? null : Double.parseDouble(s.replace(',', '.'));
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
