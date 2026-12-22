package com.carerelay.ui;

import com.carerelay.AppContainer;
import com.carerelay.model.Role;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.text.FontWeight;

import java.util.LinkedHashMap;
import java.util.Map;

public class MainShell {
    public static final String PAGE_OVERVIEW = "OVERVIEW";
    public static final String PAGE_PEOPLE = "PEOPLE";
    public static final String PAGE_CARE_PLANS = "CARE_PLANS";
    public static final String PAGE_HANDOFFS = "HANDOFFS";
    public static final String PAGE_FOLLOW_UPS = "FOLLOW_UPS";
    public static final String PAGE_ACTIVITY = "ACTIVITY";
    public static final String PAGE_PERMISSIONS = "PERMISSIONS";

    private final AppContainer container;
    private final BorderPane root = new BorderPane();
    private final StackPane contentArea = new StackPane();
    private final Map<String, Button> navButtons = new LinkedHashMap<>();
    private final Map<String, CareRelayPage> pages = new LinkedHashMap<>();
    private final Label activeRoleLabel = new Label();
    private final ComboBox<Role> roleSelector = new ComboBox<>();
    private String currentPageKey = PAGE_OVERVIEW;

    public MainShell(AppContainer container) {
        this.container = container;
        root.setStyle("-fx-background-color: " + Theme.IVORY_BG + ";");

        pages.put(PAGE_OVERVIEW, new CareOverviewPage(container, this));
        pages.put(PAGE_PEOPLE, new PeopleCareCirclesPage(container, this));
        pages.put(PAGE_CARE_PLANS, new CarePlanWorkspacePage(container, this));
        pages.put(PAGE_HANDOFFS, new MedicationHandoffsPage(container, this));
        pages.put(PAGE_FOLLOW_UPS, new FollowUpCoordinationPage(container, this));
        pages.put(PAGE_ACTIVITY, new ActivityHistoryPage(container, this));
        pages.put(PAGE_PERMISSIONS, new SharingPermissionsPage(container, this));

        root.setLeft(buildSidebar());

        VBox rightColumn = new VBox();
        rightColumn.getChildren().addAll(buildTopRoleBar(), contentArea);
        VBox.setVgrow(contentArea, Priority.ALWAYS);
        root.setCenter(rightColumn);

        container.session.addChangeListener(() -> {
            updateRoleIndicator();
            refreshCurrentPage();
        });
        updateRoleIndicator();
        navigateTo(PAGE_OVERVIEW, null);
    }

    public BorderPane getRoot() {
        return root;
    }

    public void navigateTo(String pageKey, String contextRecordId) {
        CareRelayPage page = pages.get(pageKey);
        if (page == null) {
            return;
        }
        currentPageKey = pageKey;
        updateNavSelection(pageKey);
        try {
            page.onShow(contextRecordId);
            contentArea.getChildren().setAll(page.getView());
        } catch (com.carerelay.util.PermissionDeniedException ex) {
            contentArea.getChildren().setAll(UiComponents.emptyState("Access restricted", ex.getMessage(), null, null));
        }
    }

    public void refreshCurrentPage() {
        CareRelayPage page = pages.get(currentPageKey);
        if (page != null) {
            navigateTo(currentPageKey, null);
        }
    }

    private VBox buildSidebar() {
        VBox rail = new VBox(6);
        rail.setPrefWidth(228);
        rail.setMinWidth(210);
        rail.setMaxWidth(240);
        rail.setPadding(new Insets(22, 14, 18, 14));
        rail.setStyle("-fx-background-color: " + Theme.PLUM_DARK + ";");

        HBox brand = new HBox(10);
        brand.setAlignment(Pos.CENTER_LEFT);
        brand.setPadding(new Insets(0, 6, 18, 6));

        VBox brandText = new VBox(1);
        Label title = new Label("CareRelay");
        title.setFont(Theme.serif(21, FontWeight.BOLD));
        title.setStyle("-fx-text-fill: #FAF4F0;");
        Label tagline = new Label("CARE COORDINATION");
        tagline.setFont(Theme.sans(9.5, FontWeight.SEMI_BOLD));
        tagline.setStyle("-fx-text-fill: " + Theme.PLUM_MUTED + ";");
        brandText.getChildren().addAll(title, tagline);
        brand.getChildren().addAll(UiComponents.logoMark(34), brandText);

        rail.getChildren().add(brand);

        addNavButton(rail, PAGE_OVERVIEW, "Overview");
        addNavButton(rail, PAGE_PEOPLE, "People & Circles");
        addNavButton(rail, PAGE_CARE_PLANS, "Care Plans");
        addNavButton(rail, PAGE_HANDOFFS, "Medication Handoffs");
        addNavButton(rail, PAGE_FOLLOW_UPS, "Follow-ups");
        addNavButton(rail, PAGE_ACTIVITY, "Activity History");
        addNavButton(rail, PAGE_PERMISSIONS, "Sharing & Permissions");

        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);

        VBox footer = new VBox(4);
        footer.setPadding(new Insets(12, 8, 2, 8));
        footer.setStyle("-fx-border-color: rgba(255,255,255,0.12); -fx-border-width: 1 0 0 0;");
        Label demoTag = new Label("DEMO DATA · FICTIONAL");
        demoTag.setFont(Theme.sans(10.5, FontWeight.BOLD));
        demoTag.setStyle("-fx-text-fill: #E6C5BC;");
        Label localTag = new Label("Local SQLite · Offline only");
        localTag.setFont(Theme.sans(11, FontWeight.NORMAL));
        localTag.setStyle("-fx-text-fill: " + Theme.PLUM_MUTED + ";");
        footer.getChildren().addAll(demoTag, localTag);

        rail.getChildren().addAll(spacer, footer);
        return rail;
    }

    private void addNavButton(VBox rail, String key, String label) {
        Button btn = new Button(label);
        Theme.installFocus(btn);
        btn.setMaxWidth(Double.MAX_VALUE);
        btn.setAlignment(Pos.CENTER_LEFT);
        btn.setFont(Theme.sans(13.5, FontWeight.MEDIUM));
        btn.setOnAction(e -> navigateTo(key, null));
        navButtons.put(key, btn);
        rail.getChildren().add(btn);
    }

    private void updateNavSelection(String activeKey) {
        for (Map.Entry<String, Button> entry : navButtons.entrySet()) {
            boolean active = entry.getKey().equals(activeKey);
            Button btn = entry.getValue();
            if (active) {
                btn.setStyle("-fx-background-color: " + Theme.PLUM_ACTIVE + ";"
                        + "-fx-text-fill: #FFFFFF;"
                        + "-fx-background-radius: 9;"
                        + "-fx-padding: 10 14 10 14;"
                        + "-fx-cursor: hand;");
                btn.setFont(Theme.sans(13.5, FontWeight.SEMI_BOLD));
            } else {
                btn.setStyle("-fx-background-color: transparent;"
                        + "-fx-text-fill: #EDE3EB;"
                        + "-fx-background-radius: 9;"
                        + "-fx-padding: 10 14 10 14;"
                        + "-fx-cursor: hand;");
                btn.setFont(Theme.sans(13.5, FontWeight.NORMAL));
            }
        }
    }

    private HBox buildTopRoleBar() {
        HBox bar = new HBox(12);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setPadding(new Insets(9, 24, 9, 24));
        bar.setStyle("-fx-background-color: " + Theme.SURFACE + ";"
                + "-fx-border-color: " + Theme.BORDER + ";"
                + "-fx-border-width: 0 0 1 0;");

        Label simHint = new Label("Demo role · not authentication");
        simHint.setFont(Theme.sans(11.5, FontWeight.MEDIUM));
        simHint.setStyle("-fx-text-fill: " + Theme.TEXT_MUTED + ";");

        roleSelector.getItems().setAll(Role.values());
        roleSelector.setValue(container.session.getActiveRole());
        roleSelector.setStyle("-fx-background-color: " + Theme.SURFACE_WARM + ";"
                + "-fx-border-color: " + Theme.BORDER_STRONG + ";"
                + "-fx-border-radius: 7;"
                + "-fx-background-radius: 7;"
                + "-fx-font-family: '" + Theme.SANS_FAMILY + "';"
                + "-fx-font-size: 12;");
        roleSelector.setOnAction(e -> {
            Role selected = roleSelector.getValue();
            if (selected != null && selected != container.session.getActiveRole()) {
                container.session.switchRole(selected);
            }
        });

        activeRoleLabel.setFont(Theme.sans(12, FontWeight.SEMI_BOLD));
        activeRoleLabel.setStyle("-fx-text-fill: " + Theme.PLUM_TEXT + ";");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        roleSelector.setMinWidth(155);
        bar.getChildren().addAll(simHint, roleSelector, spacer, UiComponents.demoBadge());
        return bar;
    }

    private void updateRoleIndicator() {
        Role active = container.session.getActiveRole();
        if (roleSelector.getValue() != active) {
            roleSelector.setValue(active);
        }
        activeRoleLabel.setText("Active: " + active.getDisplayName());
    }

    public interface CareRelayPage {
        Node getView();
        void onShow(String contextRecordId);
    }
}
