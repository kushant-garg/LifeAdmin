package com.lifeadmin.util;

import com.github.sarxos.webcam.Webcam;
import javafx.application.Platform;

import java.awt.Dimension;
import java.awt.image.BufferedImage;
import java.util.function.Consumer;

/**
 * Reads QR codes from the webcam on its own background thread (webcam-capture
 * + ZXing). Every frame is shown as a preview; when a QR is found its text is
 * passed on. All callbacks arrive on the JavaFX thread.
 */
public class CameraScanner {

    private volatile boolean running;
    private Thread thread;

    /**
     * @param onFrame each camera frame, for the live preview
     * @param onCode  the text of a QR code found in a frame
     * @param onError a message for the user if the camera can't be used
     */
    public synchronized void start(Consumer<BufferedImage> onFrame, Consumer<String> onCode, Consumer<String> onError) {
        if (running) {
            return;
        }
        running = true;
        thread = new Thread(() -> loop(onFrame, onCode, onError), "lifeadmin-camera");
        thread.setDaemon(true);
        thread.start();
    }

    public synchronized void stop() {
        running = false;
    }

    public boolean isRunning() {
        return running;
    }

    private void loop(Consumer<BufferedImage> onFrame, Consumer<String> onCode, Consumer<String> onError) {
        Webcam cam = null;
        try {
            cam = Webcam.getDefault(5000);
            if (cam == null) {
                fail(onError, "No camera was found. Use \"Load QR image\" or type the code instead.");
                return;
            }
            Dimension[] sizes = cam.getViewSizes();
            if (sizes.length > 0) {
                cam.setViewSize(sizes[sizes.length - 1]); // largest supported, usually 640x480
            }
            cam.open();
            while (running) {
                BufferedImage frame = cam.getImage();
                if (frame == null) {
                    Thread.sleep(50);
                    continue;
                }
                Platform.runLater(() -> onFrame.accept(frame));
                QrCodes.decode(frame).ifPresent(code -> Platform.runLater(() -> onCode.accept(code)));
                Thread.sleep(120); // about 8 frames a second is plenty for scanning
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (Throwable t) {
            // The webcam library uses native code; on some PCs it can't start at all.
            fail(onError, "The camera couldn't start (" + t.getClass().getSimpleName()
                    + "). Use \"Load QR image\" or type the code instead.");
        } finally {
            running = false;
            if (cam != null) {
                try {
                    cam.close();
                } catch (Throwable ignored) {
                    // closing a broken camera can fail too; nothing more to do
                }
            }
        }
    }

    private void fail(Consumer<String> onError, String message) {
        running = false;
        Platform.runLater(() -> onError.accept(message));
    }
}
