package com.carerelay.ui;

import com.carerelay.model.FollowUpStatus;
import com.carerelay.model.HandoffStatus;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;

/**
 * Programmatic design tokens and inline styling helpers for CareRelay.
 * No external CSS files or FXML are used.
 */
public final class Theme {
    // Palette inspired by the attached CareRelay design direction
    public static final String PLUM_DARK = "#2F122A";
    public static final String PLUM_MID = "#482242";
    public static final String PLUM_ACTIVE = "#63385C";
    public static final String PLUM_TEXT = "#33142E";
    public static final String PLUM_MUTED = "#D9C7D6";

    public static final String IVORY_BG = "#FAF6F0";
    public static final String SURFACE = "#FFFFFF";
    public static final String SURFACE_WARM = "#F3EFE8";
    public static final String BORDER = "#E3DBD0";
    public static final String BORDER_STRONG = "#D1C6B8";

    public static final String TEAL_PRIMARY = "#1E4D45";
    public static final String TEAL_HOVER = "#163B35";
    public static final String SAGE_BG = "#E4EFE9";
    public static final String SAGE_TEXT = "#1E4D45";
    public static final String SAGE_BORDER = "#B9D3C7";

    public static final String CORAL_TEXT = "#A23B2B";
    public static final String CORAL_BG = "#FBEAE6";
    public static final String CORAL_BORDER = "#E8B7AD";

    public static final String AMBER_TEXT = "#8A5908";
    public static final String AMBER_BG = "#FDF3DA";
    public static final String AMBER_BORDER = "#E8CFA0";

    public static final String TEXT_PRIMARY = "#241922";
    public static final String TEXT_SECONDARY = "#5C5059";
    public static final String TEXT_MUTED = "#7B6E78";

    public static final String SERIF_FAMILY = "Georgia";
    public static final String SANS_FAMILY = "Segoe UI";

    private Theme() {
    }

    public static Font serif(double size, FontWeight weight) {
        return Font.font(SERIF_FAMILY, weight, size);
    }

    public static Font sans(double size, FontWeight weight) {
        return Font.font(SANS_FAMILY, weight, size);
    }

    public static String cardStyle() {
        return "-fx-background-color: " + SURFACE + ";"
                + "-fx-background-radius: 12;"
                + "-fx-border-color: " + BORDER + ";"
                + "-fx-border-radius: 12;"
                + "-fx-border-width: 1;";
    }

    public static String warmCardStyle() {
        return "-fx-background-color: " + SURFACE_WARM + ";"
                + "-fx-background-radius: 12;"
                + "-fx-border-color: " + BORDER + ";"
                + "-fx-border-radius: 12;"
                + "-fx-border-width: 1;";
    }

    public static String selectedCardStyle() {
        return "-fx-background-color: " + SAGE_BG + ";"
                + "-fx-background-radius: 10;"
                + "-fx-border-color: " + TEAL_PRIMARY + ";"
                + "-fx-border-radius: 10;"
                + "-fx-border-width: 1.5;";
    }

    public static String attentionCardStyle() {
        return "-fx-background-color: " + SURFACE + ";"
                + "-fx-background-radius: 12;"
                + "-fx-border-color: " + CORAL_BORDER + ";"
                + "-fx-border-radius: 12;"
                + "-fx-border-width: 1.5;";
    }

    public static String inputStyle() {
        return "-fx-background-color: " + SURFACE + ";"
                + "-fx-border-color: " + BORDER_STRONG + ";"
                + "-fx-border-radius: 8;"
                + "-fx-background-radius: 8;"
                + "-fx-padding: 7 10 7 10;"
                + "-fx-font-family: '" + SANS_FAMILY + "';"
                + "-fx-font-size: 13;"
                + "-fx-text-fill: " + TEXT_PRIMARY + ";";
    }

    public static void installFocus(Node node) {
        if (node.getProperties().putIfAbsent("care-relay-focus", Boolean.TRUE) != null) return;
        node.focusedProperty().addListener((obs, old, focused) -> node.setEffect(focused
                ? new javafx.scene.effect.DropShadow(5, javafx.scene.paint.Color.web(TEAL_PRIMARY)) : null));
    }

    public static void stylePrimaryButton(Button btn) {
        installFocus(btn);
        btn.setFont(sans(13, FontWeight.SEMI_BOLD));
        String base = "-fx-background-color: " + TEAL_PRIMARY + ";"
                + "-fx-text-fill: white;"
                + "-fx-background-radius: 8;"
                + "-fx-padding: 8 16 8 16;"
                + "-fx-cursor: hand;";
        String hover = "-fx-background-color: " + TEAL_HOVER + ";"
                + "-fx-text-fill: white;"
                + "-fx-background-radius: 8;"
                + "-fx-padding: 8 16 8 16;"
                + "-fx-cursor: hand;";
        btn.setStyle(base);
        btn.setOnMouseEntered(e -> {
            if (!btn.isDisabled()) btn.setStyle(hover);
        });
        btn.setOnMouseExited(e -> btn.setStyle(base));
    }

    public static void styleSecondaryButton(Button btn) {
        installFocus(btn);
        btn.setFont(sans(13, FontWeight.SEMI_BOLD));
        String base = "-fx-background-color: " + SURFACE + ";"
                + "-fx-text-fill: " + TEAL_PRIMARY + ";"
                + "-fx-border-color: " + TEAL_PRIMARY + ";"
                + "-fx-border-radius: 8;"
                + "-fx-background-radius: 8;"
                + "-fx-padding: 7 15 7 15;"
                + "-fx-cursor: hand;";
        String hover = "-fx-background-color: " + SAGE_BG + ";"
                + "-fx-text-fill: " + TEAL_PRIMARY + ";"
                + "-fx-border-color: " + TEAL_PRIMARY + ";"
                + "-fx-border-radius: 8;"
                + "-fx-background-radius: 8;"
                + "-fx-padding: 7 15 7 15;"
                + "-fx-cursor: hand;";
        btn.setStyle(base);
        btn.setOnMouseEntered(e -> {
            if (!btn.isDisabled()) btn.setStyle(hover);
        });
        btn.setOnMouseExited(e -> btn.setStyle(base));
    }

    public static void styleDangerButton(Button btn) {
        installFocus(btn);
        btn.setFont(sans(13, FontWeight.SEMI_BOLD));
        String base = "-fx-background-color: " + CORAL_BG + ";"
                + "-fx-text-fill: " + CORAL_TEXT + ";"
                + "-fx-border-color: " + CORAL_BORDER + ";"
                + "-fx-border-radius: 8;"
                + "-fx-background-radius: 8;"
                + "-fx-padding: 7 15 7 15;"
                + "-fx-cursor: hand;";
        btn.setStyle(base);
    }

    public static void styleSubtleButton(Button btn) {
        installFocus(btn);
        btn.setFont(sans(12, FontWeight.MEDIUM));
        btn.setStyle("-fx-background-color: " + SURFACE_WARM + ";"
                + "-fx-text-fill: " + TEXT_PRIMARY + ";"
                + "-fx-border-color: " + BORDER + ";"
                + "-fx-border-radius: 8;"
                + "-fx-background-radius: 8;"
                + "-fx-padding: 6 12 6 12;"
                + "-fx-cursor: hand;");
    }

    public static Label pill(String text, String bg, String fg, String border) {
        Label label = new Label(text);
        label.setFont(sans(11.5, FontWeight.SEMI_BOLD));
        label.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        label.setStyle("-fx-background-color: " + bg + ";"
                + "-fx-text-fill: " + fg + ";"
                + "-fx-border-color: " + border + ";"
                + "-fx-border-radius: 20;"
                + "-fx-background-radius: 20;"
                + "-fx-padding: 3 10 3 10;");
        return label;
    }

    public static Label handoffStatusPill(HandoffStatus status) {
        return switch (status) {
            case RECEIVED -> pill(status.getDisplayName(), SURFACE_WARM, TEXT_SECONDARY, BORDER_STRONG);
            case NEEDS_REVIEW -> pill(status.getDisplayName(), CORAL_BG, CORAL_TEXT, CORAL_BORDER);
            case CLARIFICATION_REQUESTED -> pill(status.getDisplayName(), AMBER_BG, AMBER_TEXT, AMBER_BORDER);
            case ACKNOWLEDGED, SHARED_WITH_HOME -> pill(status.getDisplayName(), SAGE_BG, SAGE_TEXT, SAGE_BORDER);
        };
    }

    public static Label followUpStatusPill(FollowUpStatus status, boolean overdue) {
        if (overdue && !status.isTerminal()) {
            return pill("Overdue · " + status.getDisplayName(), CORAL_BG, CORAL_TEXT, CORAL_BORDER);
        }
        return switch (status) {
            case NEEDS_SCHEDULING -> pill(status.getDisplayName(), CORAL_BG, CORAL_TEXT, CORAL_BORDER);
            case CONTACT_IN_PROGRESS -> pill(status.getDisplayName(), AMBER_BG, AMBER_TEXT, AMBER_BORDER);
            case CONFIRMED, COMPLETED -> pill(status.getDisplayName(), SAGE_BG, SAGE_TEXT, SAGE_BORDER);
            case CANCELLED -> pill(status.getDisplayName(), SURFACE_WARM, TEXT_MUTED, BORDER_STRONG);
        };
    }

    public static void setScrollTransparent(Node scrollPane) {
        scrollPane.setStyle("-fx-background-color: transparent; -fx-background: " + IVORY_BG + "; -fx-border-color: transparent;");
    }
}
