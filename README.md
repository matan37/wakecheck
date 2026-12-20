# WakeCheck

**Does your laptop come back slow after sleep?** WakeCheck measures it, and tells you why.

A common complaint on Reddit and on HP, ASUS, Lenovo, Framework, Intel and Microsoft forums goes like this: *"After waking
from sleep the laptop is sluggish until I restart it."* Often the CPU is stuck at a fraction of its normal speed
(0.4–0.8 GHz), sometimes only when the laptop went to sleep plugged in and woke up on battery (or the other way around).
Most threads end without an answer, because nobody can tell whether it's the CPU, a background program, or just a feeling.

WakeCheck turns that feeling into numbers:

1. **`baseline`**: right after a fresh restart, it measures how fast your PC normally is.
2. **`watch`**: it waits in the background. After **every** wake-up from sleep it measures again (30, 60 and 90 s after
   waking), compares the result with the baseline, and explains the difference.

```
[2026-12-20 22:09:00] Woke up after 43 min asleep (went to sleep: plugged in 80%). Letting Windows settle...
  + 30 s: speed  48% of normal (MUCH_SLOWER), CPU ~720 MHz under load
  + 60 s: speed  49% of normal (MUCH_SLOWER), CPU ~720 MHz under load
  + 90 s: speed  49% of normal (MUCH_SLOWER), CPU ~720 MHz under load
  -> STILL SLOW 90 s after waking. Findings:
     * The CPU is held in a low-power state: under load it runs at 30% of its normal speed (~0.7 GHz) (after a fresh boot: 105%).
     * The power source changed while the PC was asleep (plugged in -> battery). This is a known trigger ...
```
*(Example output from a simulated run.)*

## Run it

Needs Java 21. Download `wakecheck.jar` from [Releases](../../releases), then:

```
java -jar wakecheck.jar baseline     # right after a restart, plugged in, heavy programs closed
java -jar wakecheck.jar baseline     # once more unplugged: "normal" on battery is often very different
java -jar wakecheck.jar watch        # leave this window open (minimized is fine), use sleep as usual
java -jar wakecheck.jar check        # one-off: how fast is the PC right now compared to normal?
```

Every check is logged to `%USERPROFILE%\.wakecheck\log.csv`, so after a few days you can see which wake-ups were slow
and what they had in common.

## A real result: it was the battery mode, not sleep

First test on an ASUS laptop (Windows 11, Armoury Crate). After waking up on battery it was at **31 %** of its normal
speed, CPU at ~0.5 GHz under load. That looked exactly like the "stuck after sleep" bug, so two control checks
followed, without sleeping in between:

| | Speed vs. normal | CPU under load | Windows power plan |
|---|---|---|---|
| On battery | 31 % | ~0.6 GHz | Silent |
| Plugged in again, 30 s later | 107 % | ~4.2 GHz | Balanced |

So on this laptop sleep was innocent: as soon as it runs on battery, Armoury Crate switches to its *Silent* plan and
cuts the CPU by about 70 %. This is why WakeCheck now keeps a separate baseline for battery and for plugged in, and
only calls the CPU "stuck" when it compares like with like.

With both baselines measured, the known trigger was tested: sleep while plugged in, unplug during sleep, wake up on
battery.

```
[2026-12-20 21:21:13] Woke up after 7 min asleep (went to sleep: plugged in 100%). Letting Windows settle...
  + 30 s: speed  99% of normal (OK), CPU ~358 MHz under load
  + 60 s: speed  87% of normal (OK), CPU ~420 MHz under load
  + 90 s: speed  97% of normal (OK), CPU ~420 MHz under load
```

Result: no sleep bug on this ASUS. It woke up at its usual battery speed.
**Does yours?** HP, Framework and some Lenovo owners report the CPU getting stuck after exactly this sequence.
Run the same test and open an issue with the output.

## How it works

| Part | What it does |
|---|---|
| **Speed** (`bench/CpuBench`) | A small fixed workload, run for 2 s on one core and 2 s on all cores. Score = work done per second. Comparing to the baseline cancels out how fast the PC is in general. |
| **Wake detection** (`watch/WakeDetector`) | A loop sleeps 5 s at a time and checks the clock. While the PC is asleep the program is frozen but the clock keeps running, so a gap much longer than 5 s means the PC slept. No admin rights or Windows APIs needed. |
| **Power before sleep** (`watch/Watcher`) | Every minute it remembers whether the PC is plugged in, so after waking it knows what changed while asleep. |
| **CPU speed** (`sys/WindowsProbe`) | Reads `% Processor Performance` and the nominal frequency from Windows performance counters *while one core is busy* (an idle CPU always slows down, so idle readings mean nothing). Battery state from `Win32_Battery`, power plan from `powercfg`. Works with any Windows language. |
| **Two baselines** (`io/Store`) | "Normal" is stored separately for plugged in and on battery, and every measurement is compared with the matching one. |
| **Diagnosis** (`analysis/Diagnoser`) | Slower than 85 % of normal = slower, under 60 % = much slower. If the CPU runs under 50 % of its nominal speed under load, it's held in a low-power state. If the power source changed during sleep, that's the known firmware trigger. If the CPU speed is normal but the PC is still slow, something else is using the CPU. |

## Status

Version 0.1: Windows only for CPU speed and power readings (on other systems only the speed test runs).
**Try it and open an issue with your laptop model and `log.csv`**: the more models, the clearer the pattern.

## Build

```
mvn package
java -jar target/wakecheck-0.1.0.jar
```

MIT licensed.
