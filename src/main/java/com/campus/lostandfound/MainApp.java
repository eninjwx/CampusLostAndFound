package com.campus.lostandfound;

import com.campus.lostandfound.ui.AppSession;
import javafx.application.Application;
import javafx.stage.Stage;

/**
 * Main JavaFX application class for the Campus Lost &amp; Found system.
 */
public class MainApp extends Application {

    @Override
    public void start(Stage stage) {
        AppSession session = AppSession.getInstance();
        session.setPrimaryStage(stage);
        stage.setOnCloseRequest(event -> session.shutdown());
        session.navigateTo("login-view.fxml", "Başkent Üniversitesi Lost & Found — Login", 640, 560);
    }

    public static void main(String[] args) {
        launch(args);
    }
}
