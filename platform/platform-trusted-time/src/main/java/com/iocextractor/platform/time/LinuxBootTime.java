package com.iocextractor.platform.time;

import com.sun.jna.Function;
import com.sun.jna.Memory;
import com.sun.jna.Native;
import com.sun.jna.NativeLibrary;
import com.sun.jna.Platform;

final class LinuxBootTime {
    private static final int CLOCK_BOOTTIME = 7;
    private static final long NANOS_PER_SECOND = 1_000_000_000L;
    private final Function clockGetTime;

    LinuxBootTime() {
        if (!Platform.isLinux() || Native.LONG_SIZE != Long.BYTES
                || !(Platform.ARCH.equals("x86-64") || Platform.ARCH.equals("aarch64"))) {
            throw new IllegalStateException("Unsupported Linux timespec ABI");
        }
        clockGetTime = NativeLibrary.getInstance(Platform.C_LIBRARY_NAME).getFunction("clock_gettime");
    }

    long readNanos() {
        try (Memory timespec = new Memory(2L * Long.BYTES)) {
            if (clockGetTime.invokeInt(new Object[]{CLOCK_BOOTTIME, timespec}) != 0) {
                throw new IllegalStateException("clock_gettime failed: errno " + Native.getLastError());
            }
            long seconds = timespec.getLong(0);
            long nanos = timespec.getLong(Long.BYTES);
            if (seconds < 0 || nanos < 0 || nanos >= NANOS_PER_SECOND) {
                throw new IllegalStateException("Invalid native timespec");
            }
            return Math.addExact(Math.multiplyExact(seconds, NANOS_PER_SECOND), nanos);
        }
    }
}
