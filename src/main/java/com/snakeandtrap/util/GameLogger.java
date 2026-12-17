package com.snakeandtrap.util;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Thread-safe logger for Server, Client, and Game Engine events.
 */
public final class GameLogger {

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("HH:mm:ss.SSS");
    private static volatile boolean debugEnabled = false;

    private GameLogger() {}

    public static void setDebugEnabled(boolean enabled) {
        debugEnabled = enabled;
    }

    public static void info(String component, String message) {
        log("INFO ", component, message, null);
    }

    public static void warn(String component, String message) {
        log("WARN ", component, message, null);
    }

    public static void error(String component, String message, Throwable throwable) {
        log("ERROR", component, message, throwable);
    }

    public static void error(String component, String message) {
        log("ERROR", component, message, null);
    }

    public static void debug(String component, String message) {
        if (debugEnabled) {
            log("DEBUG", component, message, null);
        }
    }

    private static synchronized void log(String level, String component, String message, Throwable throwable) {
        String ts = LocalDateTime.now().format(FORMATTER);
        String line = String.format("[%s] [%s] [%s] %s", ts, level, component, message);
        if ("ERROR".equals(level)) {
            System.err.println(line);
            if (throwable != null) {
                throwable.printStackTrace(System.err);
            }
        } else {
            System.out.println(line);
        }
    }
}
