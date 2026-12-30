package dev.felnull.mekanismtweaks;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.concurrent.atomic.AtomicInteger;

public final class DiagnosticLog {

    public static final Logger LOGGER = LogManager.getLogger("MekanismTweaksDebug");
    public static final boolean PROFILE = Boolean.getBoolean("mekanismtweaks.profile") || Boolean.getBoolean("mekanismtweaks.profileVeins");
    private static final AtomicInteger DEBUG_LINES = new AtomicInteger();
    private static final AtomicInteger PROFILE_EVENTS = new AtomicInteger();

    private DiagnosticLog() {
    }

    public static void debug(String message, Object... values) {
        if (DEBUG_LINES.getAndIncrement() < 64) LOGGER.debug(message, values);
    }

    public static void profileEvent(String message, Object... values) {
        if (PROFILE && PROFILE_EVENTS.getAndIncrement() < 128) LOGGER.info(message, values);
    }

}
