package com.campus.lostandfound;

import javafx.application.Application;

/**
 * Entry point wrapper for running the non-modular JavaFX application directly
 * from IntelliJ IDEA without extra VM module-path flags.
 */
public class Launcher {

    public static void main(String[] args) {
        Application.launch(MainApp.class, args);
    }
}
