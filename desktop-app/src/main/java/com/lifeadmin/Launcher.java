package com.lifeadmin;

import javafx.application.Application;

/**
 * Entry point. A plain class (not extending Application) lets the app start
 * from a normal classpath or a single runnable jar without JavaFX module flags.
 */
public final class Launcher {

    private Launcher() {
    }

    public static void main(String[] args) {
        Application.launch(LifeAdminApp.class, args);
    }
}
