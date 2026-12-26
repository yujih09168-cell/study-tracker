package com.yujih09168.studia.widget;

import java.util.Locale;

/** Immutable wire format. No subject names, notes, study log, or executable input. */
final class Snapshot {
    static final long HOUR = 3600000L;
    private static final long MAX_DURATION = 366L * 24 * HOUR;
    final String mode;
    final long stamp, value, rest;

    private Snapshot(String mode, long stamp, long value, long rest) {
        this.mode = mode;
        this.stamp = stamp;
        this.value = value;
        this.rest = rest;
    }

    static Snapshot parse(String value) {
        if (value == null || value.length() > 70) return null;
        String[] f = value.split("/", -1);
        if (f.length != 4 || !f[1].matches("[0-9]{13}") ||
            !f[2].matches("[0-9]{1,11}") || !f[3].matches("[0-9]{1,7}")) return null;
        long ms = Long.parseLong(f[2]), pause = Long.parseLong(f[3]);
        if (ms > MAX_DURATION || pause > HOUR) return null;
        switch (f[0]) {
            case "idle": if (ms != 0 || pause != 0) return null; break;
            case "up": case "paused": if (pause != 0) return null; break;
            case "work": case "held": if (ms > 3*HOUR || pause < 60000) return null; break;
            case "rest": if (ms > HOUR || pause != 0) return null; break;
            default: return null;
        }
        return new Snapshot(f[0], Long.parseLong(f[1]), ms, pause);
    }

    /** Project the current phase even if the browser is asleep or time crossed a day. */
    Display at(long now) {
        long passed = Math.max(0, now - stamp);
        switch (mode) {
            case "up": return new Display("計測中", value + passed, 1);
            case "paused": return new Display("一時停止", value, 0);
            case "held": return new Display("集中・停止", value, 0);
            case "work":
                if (passed < value) return new Display("集中", value - passed, -1);
                if (passed < value + rest) return new Display("休憩", value + rest - passed, -1);
                return new Display("休憩終了", 0, 0);
            case "rest": return passed < value ? new Display("休憩", value - passed, -1)
                                              : new Display("休憩終了", 0, 0);
            default: return new Display("待機中", 0, 0);
        }
    }

    static final class Display {
        final String label;
        final long ms;
        final int direction;
        Display(String label, long ms, int direction) { this.label=label; this.ms=ms; this.direction=direction; }
        String formatted() {
            long seconds=ms/1000;
            return seconds >= 3600
                ? String.format(Locale.ROOT, "%d:%02d:%02d", seconds/3600, seconds/60%60, seconds%60)
                : String.format(Locale.ROOT, "%02d:%02d", seconds/60, seconds%60);
        }
    }
}
