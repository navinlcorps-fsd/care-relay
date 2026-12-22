package com.carerelay;

import com.carerelay.ui.MainShell;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class CareRelayApp extends Application {
    @Override
    public void start(Stage primaryStage) {
        AppContainer container;
        try { container = new AppContainer(); }
        catch (RuntimeException ex) {
            var alert = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.ERROR);
            alert.setTitle("CareRelay could not open the workspace");
            alert.setHeaderText("Unable to open the local database");
            alert.setContentText("Check that the data folder is writable and the database is valid. Your files have not been reset.\n\n" + com.carerelay.util.DatabaseManager.defaultDbPath());
            alert.showAndWait(); javafx.application.Platform.exit(); return;
        }
        MainShell shell = new MainShell(container);

        Scene scene = new Scene(shell.getRoot(), 1280, 800);
        primaryStage.setTitle("CareRelay — Local Care Coordination (DEMO DATA — FICTIONAL)");
        primaryStage.setMinWidth(1024);
        primaryStage.setMinHeight(680);
        primaryStage.setScene(scene);
        primaryStage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
