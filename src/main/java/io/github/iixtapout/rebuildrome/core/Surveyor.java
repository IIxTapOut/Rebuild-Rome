package io.github.iixtapout.rebuildrome.core;

import java.util.concurrent.Executor;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * Quiet threads for work that takes long (looking for the sites of the capitals). The game's own worker threads make the
 * land; on a computer with few cores a long search there would keep everybody waiting for the next chunk.
 */
public final class Surveyor {
    private Surveyor() {}

    private static final Executor SURVEYOR = one("Rebuild Rome surveyor"), SCOUT = one("Rebuild Rome scout");

    private static Executor one(String name) {
        var e = new ThreadPoolExecutor(1, 1, 30, TimeUnit.SECONDS, new LinkedBlockingQueue<>(), r -> {
            Thread t = new Thread(r, name);
            t.setDaemon(true);
            t.setPriority(Thread.MIN_PRIORITY);
            return t;
        });
        e.allowCoreThreadTimeOut(true);
        return e;
    }

    /** For work of minutes. */
    public static Executor thread() { return SURVEYOR; }

    /** For work of a second or two that must not wait behind that. */
    public static Executor scout() { return SCOUT; }
}
