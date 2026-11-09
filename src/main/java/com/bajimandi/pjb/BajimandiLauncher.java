package com.bajimandi.pjb;

/**
 * Secondary launcher class for running the application in non-modular environments,
 * fat-jars, or certain IDE launch configurations where JavaFX runtime initialization
 * requires a main class that does not directly extend javafx.application.Application.
 */
public final class BajimandiLauncher {

    private BajimandiLauncher() {
        // Prevent instantiation
    }

    public static void main(String[] args) {
        BajimandiApplication.main(args);
    }
}

