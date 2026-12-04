package com.oist.cardauth.common;

import lombok.extern.slf4j.Slf4j;

import java.util.function.Supplier;

@Slf4j
public final class StageTimer {

    private StageTimer() {
    }

    public static <T> T time(String stage, Supplier<T> action) {
        long start = System.nanoTime();
        try {
            return action.get();
        } finally {
            log.info("stage={} took={}ms", stage, (System.nanoTime() - start) / 1_000_000);
        }
    }

    public static void run(String stage, Runnable action) {
        time(stage, () -> {
            action.run();
            return null;
        });
    }
}
