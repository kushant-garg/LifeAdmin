package com.lifeadmin.util;

import javafx.application.Platform;

import java.util.concurrent.Callable;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/**
 * Runs database and other slow work off the JavaFX thread, so the window
 * never freezes. All work goes through ONE worker thread, so database calls
 * never overlap. The result (or error) is handed back on the JavaFX thread.
 */
public final class Background {

    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "lifeadmin-worker");
        t.setDaemon(true);
        return t;
    });

    /** A separate thread for sending email, so a slow mail server never blocks the database worker. */
    public static final ExecutorService MAIL = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "lifeadmin-mail");
        t.setDaemon(true);
        return t;
    });

    /** For slow work that does not touch the database (OCR, loading images), so it never blocks the worker. */
    private static final ExecutorService SLOW = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "lifeadmin-slow");
        t.setDaemon(true);
        return t;
    });

    private Background() {
    }

    /** Like {@link #run}, but on the slow thread. Use only for work that does NOT touch the database. */
    public static <T> void runSlow(Callable<T> work, Consumer<T> onDone, Consumer<Throwable> onError) {
        SLOW.submit(() -> {
            try {
                T result = work.call();
                Platform.runLater(() -> onDone.accept(result));
            } catch (Throwable t) {
                Throwable cause = unwrap(t);
                Platform.runLater(() -> onError.accept(cause));
            }
        });
    }

    /**
     * Runs {@code work} on the worker thread, then {@code onDone} with its
     * result on the JavaFX thread. If it throws, {@code onError} gets the
     * cause on the JavaFX thread instead.
     */
    public static <T> void run(Callable<T> work, Consumer<T> onDone, Consumer<Throwable> onError) {
        WORKER.submit(() -> {
            try {
                T result = work.call();
                Platform.runLater(() -> onDone.accept(result));
            } catch (Throwable t) {
                Throwable cause = unwrap(t);
                Platform.runLater(() -> onError.accept(cause));
            }
        });
    }

    /** Same as {@link #run} for work that returns nothing. */
    public static void run(ThrowingRunnable work, Runnable onDone, Consumer<Throwable> onError) {
        run(() -> {
            work.run();
            return null;
        }, ignored -> onDone.run(), onError);
    }

    /** Peels off the wrapper exceptions that futures and executors add. */
    public static Throwable unwrap(Throwable t) {
        while ((t instanceof CompletionException || t instanceof ExecutionException) && t.getCause() != null) {
            t = t.getCause();
        }
        return t;
    }

    /** A Runnable that may throw. */
    @FunctionalInterface
    public interface ThrowingRunnable {
        void run() throws Exception;
    }
}
