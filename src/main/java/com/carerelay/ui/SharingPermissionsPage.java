package com.carerelay.ui;

import com.carerelay.AppContainer;
import com.carerelay.model.PermissionRule;
import com.carerelay.model.Person;
import com.carerelay.model.RecordType;
import com.carerelay.model.Role;
import com.carerelay.util.DatabaseManager;
import com.carerelay.util.PermissionDeniedException;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.text.FontWeight;

import java.util.List;

public class SharingPermissionsPage implements MainShell.CareRelayPage {
    private final AppContainer container;
    private final MainShell shell;
    private final ScrollPane scrollPane = new ScrollPane();
    private final VBox body = new VBox(18);
    private final ComboBox<Person> personSelector = new ComboBox<>();
    private String selectedPersonId;
    private boolean updatingSelector = false;

    public SharingPermissionsPage(AppContainer container, MainShell shell) {
        this.container = container;
        this.shell = shell;
        body.setPadding(new Insets(24, 28, 28, 28));
        body.setStyle("-fx-background-color: " + Theme.IVORY_BG + ";");
        scrollPane.setContent(body);
        scrollPane.setFitToWidth(true);
        Theme.setScrollTransparent(scrollPane);

        personSelector.setPrefWidth(220);
        personSelector.setStyle(Theme.inputStyle());
        personSelector.setOnAction(e -> {
            if (updatingSelector) return;
            Person p = personSelector.getValue();
            if (p != null && !p.id().equals(selectedPersonId)) {
                selectedPersonId = p.id();
                render();
            }
        });
    }

    @Override
    public Node getView() {
        return scrollPane;
    }

    @Override
    public void onShow(String contextRecordId) {
        if (contextRecordId != null && !contextRecordId.isBlank()) {
            selectedPersonId = contextRecordId;
        }
        render();
    }

    private void render() {
        body.getChildren().clear();

        body.getChildren().add(UiComponents.pageHeader(
                "Sharing & permissions",
                "Local role simulation and care-circle permission matrix. All permission updates are audited.",
                null
        ));

        body.getChildren().add(UiComponents.noticeBanner(
                "DEMONSTRATION ONLY: Role simulation is NOT production authentication, identity verification, or security. Permissions are enforced in the local service layer for demo purposes.",
                true
        ));

        // Role Simulator Cards
        body.getChildren().add(UiComponents.sectionTitle("Simulate active local role"));
        HBox roleRow = new HBox(12);
        Role active = container.session.getActiveRole();
        for (Role role : Role.values()) {
            boolean isActive = role == active;
            VBox card = new VBox(6);
            card.setPadding(new Insets(14));
            card.setPrefWidth(210);
            HBox.setHgrow(card, Priority.ALWAYS);
            card.setStyle(isActive ? Theme.selectedCardStyle() : Theme.cardStyle());

            Label rTitle = UiComponents.readableLabel(role.getDisplayName());
            rTitle.setFont(Theme.sans(14, FontWeight.BOLD));
            rTitle.setStyle("-fx-text-fill: " + Theme.PLUM_TEXT + ";");
            Label rDesc = UiComponents.readableLabel(role.getDescription());
            rDesc.setFont(Theme.sans(11.5, FontWeight.NORMAL));
            rDesc.setStyle("-fx-text-fill: " + Theme.TEXT_SECONDARY + ";");
            rDesc.setWrapText(true);
            Region sp = new Region();
            VBox.setVgrow(sp, Priority.ALWAYS);

            Button btn = new Button(isActive ? "Active role" : "Switch to role");
            btn.setMaxWidth(Double.MAX_VALUE);
            if (isActive) {
                Theme.stylePrimaryButton(btn);
                btn.setDisable(true);
                btn.setTooltip(new Tooltip("This is the currently active simulated local role."));
            } else {
                Theme.styleSecondaryButton(btn);
                btn.setOnAction(e -> container.session.switchRole(role));
            }
            card.getChildren().addAll(rTitle, rDesc, sp, btn);
            roleRow.getChildren().add(card);
        }
        body.getChildren().add(roleRow);

        // Permissions Matrix
        List<Person> people = container.personService.listAll().stream()
                .filter(p -> container.authorizationService.canView(p.id(), RecordType.PERMISSIONS)).toList();
        HBox matrixHead = new HBox(12);
        matrixHead.setAlignment(Pos.CENTER_LEFT);
        matrixHead.getChildren().add(UiComponents.sectionTitle("Care-circle permission matrix"));
        Region mSp = new Region();
        HBox.setHgrow(mSp, Priority.ALWAYS);

        if (!people.isEmpty()) {
            updatingSelector = true;
            try {
                personSelector.getItems().setAll(people);
                Person target = people.stream().filter(p -> p.id().equals(selectedPersonId)).findFirst().orElse(people.get(0));
                selectedPersonId = target.id();
                personSelector.setValue(target);
            } finally {
                updatingSelector = false;
            }
            matrixHead.getChildren().add(personSelector);
            body.getChildren().add(matrixHead);
            body.getChildren().add(buildMatrixCard(people.stream().filter(p -> p.id().equals(selectedPersonId)).findFirst().orElse(people.get(0))));
        } else {
            body.getChildren().add(matrixHead);
            body.getChildren().add(UiComponents.emptyState(
                    "No fictional profiles yet",
                    "Load fictional demo data below to inspect and edit per-person care-circle permissions.",
                    null, null
            ));
        }

        // Local Data Management
        body.getChildren().add(buildDataManagementCard());
    }

    private VBox buildMatrixCard(Person person) {
        VBox card = new VBox(12);
        card.setPadding(new Insets(18));
        card.setStyle(Theme.cardStyle());

        Label info = UiComponents.readableLabel("Editing permissions requires the active role to have 'Edit' permission on Sharing Permissions (default: Care Coordinator).");
        info.setFont(Theme.sans(12, FontWeight.NORMAL));
        info.setStyle("-fx-text-fill: " + Theme.TEXT_MUTED + ";");
        card.getChildren().add(info);

        GridPane grid = new GridPane();
        grid.setHgap(18);
        grid.setVgap(10);

        grid.add(headerLbl("Record Type"), 0, 0);
        grid.add(headerLbl("Role"), 1, 0);
        grid.add(headerLbl("View"), 2, 0);
        grid.add(headerLbl("Acknowledge"), 3, 0);
        grid.add(headerLbl("Edit"), 4, 0);
        grid.add(headerLbl("Coordinate"), 5, 0);
        grid.add(headerLbl("Action"), 6, 0);

        List<PermissionRule> rules = container.authorizationService.getRulesForPerson(person.id());
        int rowIdx = 1;
        for (RecordType type : List.of(RecordType.CARE_PLAN, RecordType.MEDICATION_HANDOFF, RecordType.FOLLOW_UP, RecordType.PERSON_PROFILE, RecordType.PERMISSIONS)) {
            for (Role role : Role.values()) {
                PermissionRule rule = rules.stream()
                        .filter(r -> r.recordType() == type && r.role() == role)
                        .findFirst()
                        .orElse(null);
                if (rule == null) continue;

                Label rtLbl = UiComponents.readableLabel(type.getDisplayName());
                rtLbl.setFont(Theme.sans(12, FontWeight.SEMI_BOLD));
                rtLbl.setStyle("-fx-text-fill: " + Theme.TEXT_PRIMARY + ";");

                Label roleLbl = UiComponents.readableLabel(role.getDisplayName());
                roleLbl.setFont(Theme.sans(12, FontWeight.NORMAL));
                roleLbl.setStyle("-fx-text-fill: " + Theme.TEXT_SECONDARY + ";");

                CheckBox viewCb = new CheckBox();
                viewCb.setSelected(rule.canView());
                CheckBox ackCb = new CheckBox();
                ackCb.setSelected(rule.canAcknowledge());
                CheckBox editCb = new CheckBox();
                editCb.setSelected(rule.canEdit());
                CheckBox coordCb = new CheckBox();
                coordCb.setSelected(rule.canCoordinate());

                Button saveBtn = new Button("Save");
                Theme.styleSubtleButton(saveBtn);
                boolean editable = container.authorizationService.can(person.id(), container.session.getActiveRole(), RecordType.PERMISSIONS, com.carerelay.service.AuthorizationService.Action.EDIT);
                saveBtn.setDisable(!editable);
                viewCb.setDisable(!editable); ackCb.setDisable(!editable); editCb.setDisable(!editable); coordCb.setDisable(!editable);
                saveBtn.setOnAction(e -> {
                    try {
                        container.authorizationService.updateRule(
                                person.id(), role, type,
                                viewCb.isSelected(), ackCb.isSelected(),
                                editCb.isSelected(), coordCb.isSelected()
                        );
                        UiComponents.showInfo("Permissions updated",
                                "Saved " + role.getDisplayName() + " permissions for " + type.getDisplayName()
                                        + " and recorded the change in Activity History.");
                    } catch (PermissionDeniedException ex) {
                        UiComponents.showError("Permission denied", ex.getMessage());
                        render();
                    }
                });

                grid.add(rtLbl, 0, rowIdx);
                grid.add(roleLbl, 1, rowIdx);
                grid.add(viewCb, 2, rowIdx);
                grid.add(ackCb, 3, rowIdx);
                grid.add(editCb, 4, rowIdx);
                grid.add(coordCb, 5, rowIdx);
                grid.add(saveBtn, 6, rowIdx);
                rowIdx++;
            }
        }
        ScrollPane matrixScroll = new ScrollPane(grid);
        matrixScroll.setFitToWidth(false);
        matrixScroll.setStyle("-fx-background-color: transparent; -fx-background: transparent; -fx-border-color: transparent;");
        card.getChildren().add(matrixScroll);
        return card;
    }

    private VBox buildDataManagementCard() {
        VBox card = new VBox(10);
        card.setPadding(new Insets(18));
        card.setStyle(Theme.warmCardStyle());

        card.getChildren().add(UiComponents.sectionTitle("Local data & demo records"));
        Label dbLoc = UiComponents.readableLabel("Local SQLite database path: " + container.db.getDbPath().toAbsolutePath());
        dbLoc.setFont(Theme.sans(12, FontWeight.MEDIUM));
        dbLoc.setStyle("-fx-text-fill: " + Theme.TEXT_SECONDARY + ";");

        HBox buttons = new HBox(10);
        Button loadBtn = new Button("Load Fictional Demo Data");
        Theme.stylePrimaryButton(loadBtn);
        loadBtn.setDisable(container.demoDataService.hasDemoData() || !container.authorizationService.isWorkspaceCoordinator());
        if (loadBtn.isDisabled()) {
            loadBtn.setTooltip(new Tooltip("Demo data is already loaded. Clear demo data first if you want to reload it."));
        }
        loadBtn.setOnAction(e -> {
            container.demoDataService.loadDemoData();
            UiComponents.showInfo("Demo data loaded", "Loaded completely fictional CareRelay demonstration records.");
            render();
        });

        Button clearBtn = new Button("Clear fictional profiles");
        clearBtn.setDisable(!container.authorizationService.isWorkspaceCoordinator());
        clearBtn.setTooltip(new Tooltip("Coordinator only. Removes demo profiles and dependent records; preserves audit history and non-demo profiles."));
        Theme.styleDangerButton(clearBtn);
        clearBtn.setOnAction(e -> {
            if (UiComponents.confirm(
                    "Confirm Clear Demo Data",
                    "Delete fictional demo profiles?",
                    "This removes demo profiles and their care plans, handoffs, follow-ups, and permissions. Non-demo profiles and all prior audit entries are preserved."
            )) {
                container.demoDataService.clearAllDemoDataConfirmed();
                selectedPersonId = null;
                UiComponents.showInfo("Data cleared", "Fictional profiles were removed. Prior audit history and non-demo profiles were preserved.");
                render();
            }
        });

        buttons.getChildren().addAll(loadBtn, clearBtn);
        card.getChildren().addAll(dbLoc, buttons);
        return card;
    }

    private Label headerLbl(String text) {
        Label l = UiComponents.readableLabel(text);
        l.setFont(Theme.sans(12, FontWeight.BOLD));
        l.setStyle("-fx-text-fill: " + Theme.PLUM_TEXT + ";");
        return l;
    }
}
