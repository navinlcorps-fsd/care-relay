package com.carerelay.ui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.SVGPath;
import javafx.scene.text.FontWeight;

import java.util.Optional;

public final class UiComponents {
    private UiComponents() {
    }

    public static StackPane logoMark(double size) {
        StackPane box = new StackPane();
        box.setMinSize(size, size);
        box.setMaxSize(size, size);

        SVGPath shield = new SVGPath();
        shield.setContent("M16 3 L27 8 V16 C27 22.5 22.2 27.4 16 29 C9.8 27.4 5 22.5 5 16 V8 Z");
        shield.setFill(Color.TRANSPARENT);
        shield.setStroke(Color.web("#F2D9CE"));
        shield.setStrokeWidth(2.0);

        SVGPath heart = new SVGPath();
        heart.setContent("M16 22 C16 22 10 18.2 10 14 C10 12.1 11.4 10.8 13.1 10.8 C14.3 10.8 15.4 11.5 16 12.6 C16.6 11.5 17.7 10.8 18.9 10.8 C20.6 10.8 22 12.1 22 14 C22 18.2 16 22 16 22 Z");
        heart.setFill(Color.web("#D98773"));

        box.getChildren().addAll(shield, heart);
        return box;
    }

    public static StackPane avatar(String initials, double size, boolean sage) {
        Circle circle = new Circle(size / 2.0);
        circle.setFill(Color.web(sage ? Theme.SAGE_BG : Theme.CORAL_BG));
        circle.setStroke(Color.web(sage ? Theme.SAGE_BORDER : Theme.CORAL_BORDER));
        circle.setStrokeWidth(1.0);

        Label lbl = new Label(initials);
        lbl.setFont(Theme.sans(size * 0.36, FontWeight.BOLD));
        lbl.setStyle("-fx-text-fill: " + (sage ? Theme.SAGE_TEXT : Theme.CORAL_TEXT) + ";");

        StackPane pane = new StackPane(circle, lbl);
        pane.setMinSize(size, size);
        pane.setMaxSize(size, size);
        return pane;
    }

    public static void activateCard(Node node, Runnable action) {
        node.setFocusTraversable(true);
        node.setAccessibleRole(javafx.scene.AccessibleRole.BUTTON);
        node.setOnMouseClicked(e -> action.run());
        node.setOnKeyPressed(e -> {
            if (e.getCode() == javafx.scene.input.KeyCode.ENTER || e.getCode() == javafx.scene.input.KeyCode.SPACE) {
                action.run(); e.consume();
            }
        });
        Theme.installFocus(node);
    }

    public static void restrictAction(Button button, com.carerelay.AppContainer container, String personId,
                                      com.carerelay.model.RecordType type, com.carerelay.service.AuthorizationService.Action action) {
        var auth = container.authorizationService;
        if (!auth.canView(personId, type) || !auth.can(personId, container.session.getActiveRole(), type, action)) {
            button.setDisable(true);
            button.setTooltip(new javafx.scene.control.Tooltip("The active demo role does not have " + action.name().toLowerCase() + " permission for this record."));
        }
    }

    public static Label readableLabel(String text) {
        Label label = new Label(text);
        label.setWrapText(true);
        label.setMinWidth(0);
        label.setMinHeight(Region.USE_PREF_SIZE);
        return label;
    }

    public static VBox pageHeader(String title, String subtitle, Node rightNode) {
        Label h1 = readableLabel(title);
        h1.setFont(Theme.serif(28, FontWeight.BOLD));
        h1.setStyle("-fx-text-fill: " + Theme.PLUM_TEXT + ";");
        Label sub = readableLabel(subtitle);
        sub.setFont(Theme.sans(13.5, FontWeight.NORMAL));
        sub.setStyle("-fx-text-fill: " + Theme.TEXT_SECONDARY + ";");
        javafx.scene.layout.FlowPane titleRow = new javafx.scene.layout.FlowPane(18, 8);
        titleRow.setAlignment(Pos.CENTER_LEFT);
        titleRow.getChildren().add(h1);
        if (rightNode != null) titleRow.getChildren().add(rightNode);
        return new VBox(5, titleRow, sub);
    }

    public static Label sectionTitle(String text) {
        Label lbl = readableLabel(text);
        lbl.setFont(Theme.serif(19, FontWeight.BOLD));
        lbl.setStyle("-fx-text-fill: " + Theme.PLUM_TEXT + ";");
        return lbl;
    }

    public static HBox noticeBanner(String text, boolean coral) {
        Label lbl = readableLabel(text);
        lbl.setFont(Theme.sans(12.5, FontWeight.MEDIUM));
        lbl.setWrapText(true);
        lbl.setStyle("-fx-text-fill: " + (coral ? Theme.CORAL_TEXT : Theme.SAGE_TEXT) + ";");

        HBox bar = new HBox(8, lbl);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setPadding(new Insets(9, 14, 9, 14));
        bar.setStyle("-fx-background-color: " + (coral ? Theme.CORAL_BG : Theme.SAGE_BG) + ";"
                + "-fx-border-color: " + (coral ? Theme.CORAL_BORDER : Theme.SAGE_BORDER) + ";"
                + "-fx-border-radius: 9;"
                + "-fx-background-radius: 9;");
        return bar;
    }

    public static VBox emptyState(String title, String description, String actionLabel, Runnable action) {
        VBox box = new VBox(10);
        box.setAlignment(Pos.CENTER);
        box.setPadding(new Insets(36, 28, 36, 28));
        box.setStyle(Theme.cardStyle());

        Label t = readableLabel(title);
        t.setFont(Theme.serif(19, FontWeight.BOLD));
        t.setStyle("-fx-text-fill: " + Theme.PLUM_TEXT + ";");

        Label d = readableLabel(description);
        d.setFont(Theme.sans(13, FontWeight.NORMAL));
        d.setStyle("-fx-text-fill: " + Theme.TEXT_SECONDARY + ";");
        d.setWrapText(true);
        d.setMaxWidth(520);
        d.setAlignment(Pos.CENTER);

        t.setWrapText(true);
        t.setAlignment(Pos.CENTER);
        box.getChildren().addAll(t, d);
        if (actionLabel != null && action != null) {
            Button btn = new Button(actionLabel);
            Theme.stylePrimaryButton(btn);
            btn.setOnAction(e -> action.run());
            box.getChildren().add(btn);
        }
        return box;
    }

    public static Label fieldLabel(String text) {
        Label lbl = readableLabel(text);
        lbl.setFont(Theme.sans(12, FontWeight.SEMI_BOLD));
        lbl.setStyle("-fx-text-fill: " + Theme.TEXT_SECONDARY + ";");
        return lbl;
    }

    public static void showError(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(title);
        alert.setHeaderText(title);
        alert.setContentText(message);
        readableDialogContent(alert, message);
        alert.getDialogPane().setMinWidth(440);
        alert.showAndWait();
    }

    public static void showInfo(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(title);
        alert.setHeaderText(title);
        alert.setContentText(message);
        readableDialogContent(alert, message);
        alert.getDialogPane().setMinWidth(420);
        alert.showAndWait();
    }

    public static boolean confirm(String title, String header, String message) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle(title);
        alert.setHeaderText(header);
        alert.setContentText(message);
        readableDialogContent(alert, message);
        alert.getDialogPane().setMinWidth(440);
        Optional<ButtonType> result = alert.showAndWait();
        return result.isPresent() && result.get() == ButtonType.OK;
    }

    private static void readableDialogContent(Alert alert, String message) {
        var content = new javafx.scene.control.TextArea(message);
        content.setEditable(false);
        content.setWrapText(true);
        content.setPrefColumnCount(60);
        content.setPrefRowCount(Math.min(8, Math.max(3, message.length() / 65 + 2)));
        alert.getDialogPane().setContent(content);
        alert.setResizable(true);
    }

    public static Label demoBadge() {
        return Theme.pill("DEMO DATA — FICTIONAL RECORDS ONLY", Theme.SAGE_BG, Theme.SAGE_TEXT, Theme.SAGE_BORDER);
    }
}
