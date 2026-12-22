package com.carerelay.ui;

import com.carerelay.AppContainer;
import com.carerelay.model.CareCircleMember;
import com.carerelay.model.PermissionRule;
import com.carerelay.model.Person;
import com.carerelay.model.RecordType;
import com.carerelay.model.Role;
import com.carerelay.util.PermissionDeniedException;
import com.carerelay.util.ValidationException;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.text.FontWeight;

import java.util.List;
import java.util.Optional;

public class PeopleCareCirclesPage implements MainShell.CareRelayPage {
    private final AppContainer container;
    private final MainShell shell;
    private final VBox root = new VBox(16);
    private final TextField searchField = new TextField();
    private final VBox directoryList = new VBox(8);
    private final VBox profilePane = new VBox(16);
    private String selectedPersonId;

    public PeopleCareCirclesPage(AppContainer container, MainShell shell) {
        this.container = container;
        this.shell = shell;
        root.setPadding(new Insets(24, 28, 24, 28));
        root.setStyle("-fx-background-color: " + Theme.IVORY_BG + ";");

        Button addPersonBtn = new Button("+ Add Fictional Person");
        Theme.stylePrimaryButton(addPersonBtn);
        addPersonBtn.setTooltip(new javafx.scene.control.Tooltip("Creating profiles requires the Care Coordinator demo role."));
        container.session.addChangeListener(() -> addPersonBtn.setDisable(!container.authorizationService.isWorkspaceCoordinator()));
        addPersonBtn.setDisable(!container.authorizationService.isWorkspaceCoordinator());
        addPersonBtn.setOnAction(e -> showAddPersonDialog());

        root.getChildren().add(UiComponents.pageHeader(
                "People & care circles",
                "Browse fictional profiles, neutral coordination preferences, and care-circle roles.",
                addPersonBtn
        ));

        HBox split = new HBox(18);
        VBox.setVgrow(split, Priority.ALWAYS);

        // Left Directory Panel
        VBox dirPanel = new VBox(10);
        dirPanel.setMinWidth(275);
        dirPanel.setPrefWidth(295);
        dirPanel.setMaxWidth(320);
        dirPanel.setPadding(new Insets(16));
        dirPanel.setStyle(Theme.cardStyle());

        Label dirTitle = UiComponents.sectionTitle("Directory");
        searchField.setPromptText("Search fictional people...");
        searchField.setStyle(Theme.inputStyle());
        searchField.textProperty().addListener((obs, oldV, newV) -> reloadDirectory());

        ScrollPane dirScroll = new ScrollPane(directoryList);
        dirScroll.setFitToWidth(true);
        dirScroll.setStyle("-fx-background-color: transparent; -fx-background: transparent; -fx-border-color: transparent;");
        VBox.setVgrow(dirScroll, Priority.ALWAYS);
        dirPanel.getChildren().addAll(dirTitle, searchField, dirScroll);

        // Right Profile Panel
        ScrollPane profileScroll = new ScrollPane(profilePane);
        profileScroll.setFitToWidth(true);
        Theme.setScrollTransparent(profileScroll);
        HBox.setHgrow(profileScroll, Priority.ALWAYS);

        split.getChildren().addAll(dirPanel, profileScroll);
        root.getChildren().add(split);
    }

    @Override
    public Node getView() {
        return root;
    }

    @Override
    public void onShow(String contextRecordId) {
        if (contextRecordId != null && !contextRecordId.isBlank()) {
            selectedPersonId = contextRecordId;
        }
        reloadDirectory();
        renderProfile();
    }

    private void reloadDirectory() {
        directoryList.getChildren().clear();
        List<Person> people = container.personService.search(searchField.getText());
        if (people.isEmpty()) {
            selectedPersonId = null;
            profilePane.getChildren().clear();
            Label none = UiComponents.readableLabel("No matching people.");
            none.setFont(Theme.sans(12.5, FontWeight.NORMAL));
            none.setStyle("-fx-text-fill: " + Theme.TEXT_MUTED + ";");
            directoryList.getChildren().add(none);
            return;
        }
        if (selectedPersonId == null || people.stream().noneMatch(p -> p.id().equals(selectedPersonId))) {
            selectedPersonId = people.get(0).id();
        }
        for (int i = 0; i < people.size(); i++) {
            Person p = people.get(i);
            boolean selected = p.id().equals(selectedPersonId);
            HBox item = new HBox(11);
            item.setAlignment(Pos.CENTER_LEFT);
            item.setPadding(new Insets(10, 12, 10, 12));
            item.setStyle(selected ? Theme.selectedCardStyle()
                    : "-fx-background-color: transparent; -fx-background-radius: 10; -fx-border-color: " + Theme.BORDER + "; -fx-border-radius: 10; -fx-cursor: hand;");
            UiComponents.activateCard(item, () -> {
                selectedPersonId = p.id();
                reloadDirectory();
                renderProfile();
            });

            VBox info = new VBox(2);
            Label name = UiComponents.readableLabel(p.fullName());
            name.setFont(Theme.sans(13.5, FontWeight.SEMI_BOLD));
            name.setStyle("-fx-text-fill: " + Theme.TEXT_PRIMARY + ";");
            Label tag = UiComponents.readableLabel(p.relationshipTag());
            tag.setFont(Theme.sans(11.5, FontWeight.NORMAL));
            tag.setStyle("-fx-text-fill: " + Theme.TEXT_SECONDARY + ";");
            info.getChildren().addAll(name, tag);

            item.getChildren().addAll(UiComponents.avatar(p.initials(), 36, i % 2 == 0), info);
            directoryList.getChildren().add(item);
        }
    }

    private void renderProfile() {
        profilePane.getChildren().clear();
        if (selectedPersonId == null) {
            profilePane.getChildren().add(UiComponents.emptyState(
                    "No person selected",
                    "Load fictional demo data on Overview or add a fictional person to inspect care-circle roles and permissions.",
                    "Load Demo Data",
                    () -> {
                        if (!container.authorizationService.isWorkspaceCoordinator()) {
                            UiComponents.showError("Coordinator required", "Switch to Care Coordinator to load fictional demo data.");
                            return;
                        }
                        container.demoDataService.loadDemoData();
                        onShow(null);
                    }
            ));
            return;
        }
        Optional<Person> opt = container.personService.findById(selectedPersonId);
        if (opt.isEmpty()) {
            return;
        }
        Person person = opt.get();
        List<CareCircleMember> circle = container.personService.listCircle(person.id());

        profilePane.getChildren().add(UiComponents.noticeBanner(
                "Fictional demo profile — neutral coordination context only. No diagnoses, treatment advice, or real patient data.",
                true
        ));

        // Header Card
        VBox headerCard = new VBox(14);
        headerCard.setPadding(new Insets(20));
        headerCard.setStyle(Theme.cardStyle());

        FlowPane topRow = new FlowPane(14, 10);
        topRow.setAlignment(Pos.CENTER_LEFT);
        VBox titleBox = new VBox(2);
        Label nameLbl = UiComponents.readableLabel(person.fullName());
        nameLbl.setFont(Theme.serif(24, FontWeight.BOLD));
        nameLbl.setStyle("-fx-text-fill: " + Theme.PLUM_TEXT + ";");
        Label meta = UiComponents.readableLabel(person.relationshipTag() + " · " + person.primaryClinicRef());
        meta.setFont(Theme.sans(12.5, FontWeight.NORMAL));
        meta.setStyle("-fx-text-fill: " + Theme.TEXT_SECONDARY + ";");
        titleBox.getChildren().addAll(nameLbl, meta);

        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);

        Button permsBtn = new Button("Sharing permissions");
        Theme.styleSecondaryButton(permsBtn);
        permsBtn.setOnAction(e -> shell.navigateTo(MainShell.PAGE_PERMISSIONS, person.id()));

        topRow.getChildren().addAll(UiComponents.avatar(person.initials(), 52, true), titleBox, sp, permsBtn);

        // Quick navigation strip to other pages for this person
        FlowPane quickLinks = new FlowPane(8, 8);
        Button toPlan = new Button("Care plan");
        Theme.styleSubtleButton(toPlan);
        toPlan.setOnAction(e -> shell.navigateTo(MainShell.PAGE_CARE_PLANS, person.id()));
        Button toHandoffs = new Button("Medication handoffs");
        Theme.styleSubtleButton(toHandoffs);
        toHandoffs.setOnAction(e -> shell.navigateTo(MainShell.PAGE_HANDOFFS, null));
        Button toFollowUps = new Button("Follow-ups");
        Theme.styleSubtleButton(toFollowUps);
        toFollowUps.setOnAction(e -> shell.navigateTo(MainShell.PAGE_FOLLOW_UPS, null));
        Button toHistory = new Button("Activity history");
        Theme.styleSubtleButton(toHistory);
        toHistory.setOnAction(e -> shell.navigateTo(MainShell.PAGE_ACTIVITY, person.id()));
        quickLinks.getChildren().addAll(toPlan, toHandoffs, toFollowUps, toHistory);

        // Care circle members bar (wraps cleanly on smaller laptop widths)
        FlowPane circleRow = new FlowPane(10, 8);
        circleRow.setAlignment(Pos.CENTER_LEFT);
        for (int i = 0; i < circle.size(); i++) {
            CareCircleMember m = circle.get(i);
            HBox chip = new HBox(8);
            chip.setAlignment(Pos.CENTER_LEFT);
            chip.setPadding(new Insets(6, 10, 6, 6));
            chip.setStyle("-fx-background-color: " + Theme.SURFACE_WARM + "; -fx-background-radius: 20;");
            VBox mt = new VBox(0);
            Label mn = UiComponents.readableLabel(m.memberName());
            mn.setFont(Theme.sans(12, FontWeight.SEMI_BOLD));
            mn.setStyle("-fx-text-fill: " + Theme.TEXT_PRIMARY + ";");
            Label mr = UiComponents.readableLabel(m.role().getDisplayName());
            mr.setFont(Theme.sans(10.5, FontWeight.NORMAL));
            mr.setStyle("-fx-text-fill: " + Theme.TEXT_MUTED + ";");
            mt.getChildren().addAll(mn, mr);
            chip.getChildren().addAll(UiComponents.avatar(m.initials(), 28, i % 2 == 0), mt);
            circleRow.getChildren().add(chip);
        }
        Button addMemberBtn = new Button("+ Member");
        Theme.styleSubtleButton(addMemberBtn);
        addMemberBtn.setOnAction(e -> showAddMemberDialog(person));
        circleRow.getChildren().add(addMemberBtn);

        headerCard.getChildren().addAll(topRow, circleRow, quickLinks);
        profilePane.getChildren().add(headerCard);

        // Two-column detail: Care context & Responsibilities
        VBox cols = new VBox(16);

        VBox contextCard = new VBox(12);
        contextCard.setPadding(new Insets(18));
        contextCard.setStyle(Theme.cardStyle());
        HBox.setHgrow(contextCard, Priority.ALWAYS);

        HBox ch = new HBox();
        ch.setAlignment(Pos.CENTER_LEFT);
        Label ct = UiComponents.sectionTitle("Coordination context");
        Region csp = new Region();
        HBox.setHgrow(csp, Priority.ALWAYS);
        Button editCtxBtn = new Button("Edit");
        Theme.styleSubtleButton(editCtxBtn);
        editCtxBtn.setOnAction(e -> showEditContextDialog(person));
        ch.getChildren().addAll(ct, csp, editCtxBtn);

        contextCard.getChildren().addAll(
                ch,
                contextRow("Preferred contact method", person.preferredContactMethod()),
                contextRow("Preferred language", person.preferredLanguage()),
                contextRow("Home contact window", person.homeContactWindow()),
                contextRow("Accessibility / logistics note", person.accessibilityNote().isEmpty() ? "None noted" : person.accessibilityNote()),
                contextRow("Next demo appointment", person.nextAppointmentLabel().isEmpty() ? "Not scheduled" : person.nextAppointmentLabel())
        );

        VBox respCard = new VBox(12);
        respCard.setPadding(new Insets(18));
        respCard.setStyle(Theme.cardStyle());
        respCard.setPrefWidth(320);
        respCard.getChildren().add(UiComponents.sectionTitle("Record access summary"));

        List<PermissionRule> rules = container.authorizationService.canView(person.id(), RecordType.PERMISSIONS)
                ? container.authorizationService.getRulesForPerson(person.id()) : List.of();
        if (rules.isEmpty()) respCard.getChildren().add(UiComponents.readableLabel("Sharing permissions are restricted for this demo role."));
        for (RecordType rt : List.of(RecordType.CARE_PLAN, RecordType.MEDICATION_HANDOFF, RecordType.FOLLOW_UP)) {
            VBox group = new VBox(4);
            group.setPadding(new Insets(9, 12, 9, 12));
            group.setStyle(Theme.warmCardStyle());
            Label gTitle = UiComponents.readableLabel(rt.getDisplayName());
            gTitle.setFont(Theme.sans(12.5, FontWeight.BOLD));
            gTitle.setStyle("-fx-text-fill: " + Theme.PLUM_TEXT + ";");
            StringBuilder viewRoles = new StringBuilder("View: ");
            StringBuilder ackRoles = new StringBuilder("Ack/Coord: ");
            for (PermissionRule r : rules) {
                if (r.recordType() != rt) continue;
                if (r.canView()) viewRoles.append(r.role().getDisplayName()).append(", ");
                if (r.canAcknowledge() || r.canCoordinate()) ackRoles.append(r.role().getDisplayName()).append(", ");
            }
            Label vl = UiComponents.readableLabel(trimComma(viewRoles.toString()));
            vl.setFont(Theme.sans(11.5, FontWeight.NORMAL));
            vl.setStyle("-fx-text-fill: " + Theme.TEXT_SECONDARY + ";");
            vl.setWrapText(true);
            Label al = UiComponents.readableLabel(trimComma(ackRoles.toString()));
            al.setFont(Theme.sans(11.5, FontWeight.NORMAL));
            al.setStyle("-fx-text-fill: " + Theme.SAGE_TEXT + ";");
            al.setWrapText(true);
            group.getChildren().addAll(gTitle, vl, al);
            respCard.getChildren().add(group);
        }

        cols.getChildren().addAll(contextCard, respCard);
        profilePane.getChildren().add(cols);
    }

    private String trimComma(String s) {
        return s.endsWith(", ") ? s.substring(0, s.length() - 2) : s;
    }

    private VBox contextRow(String label, String value) {
        VBox row = new VBox(2);
        row.setPadding(new Insets(8, 10, 8, 10));
        row.setStyle("-fx-background-color: " + Theme.SURFACE_WARM + "; -fx-background-radius: 8;");
        Label l = UiComponents.fieldLabel(label);
        Label v = UiComponents.readableLabel(value);
        v.setFont(Theme.sans(13, FontWeight.MEDIUM));
        v.setStyle("-fx-text-fill: " + Theme.TEXT_PRIMARY + ";");
        v.setWrapText(true);
        row.getChildren().addAll(l, v);
        return row;
    }

    private void showAddPersonDialog() {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Add Fictional Person");
        dialog.setHeaderText("Add a fictional demo profile (no real patient data)");
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(16));

        TextField name = new TextField();
        TextField tag = new TextField("Care recipient · Demo");
        TextField contact = new TextField("Phone call");
        TextField lang = new TextField("English");
        TextField window = new TextField("Weekdays, 9:00 AM - 5:00 PM");
        TextField clinic = new TextField("Fictional Demo Clinic");
        TextArea note = new TextArea();
        note.setPrefRowCount(2);

        grid.addRow(0, UiComponents.fieldLabel("Full name *"), name);
        grid.addRow(1, UiComponents.fieldLabel("Label"), tag);
        grid.addRow(2, UiComponents.fieldLabel("Preferred contact *"), contact);
        grid.addRow(3, UiComponents.fieldLabel("Preferred language *"), lang);
        grid.addRow(4, UiComponents.fieldLabel("Contact window"), window);
        grid.addRow(5, UiComponents.fieldLabel("Clinic reference"), clinic);
        grid.addRow(6, UiComponents.fieldLabel("Logistics note"), note);

        dialog.getDialogPane().setContent(grid);
        Optional<ButtonType> res = dialog.showAndWait();
        if (res.isPresent() && res.get() == ButtonType.OK) {
            try {
                Person p = container.personService.createPerson(
                        name.getText(), tag.getText(), contact.getText(),
                        lang.getText(), window.getText(), note.getText(),
                        clinic.getText(), "", true
                );
                selectedPersonId = p.id();
                onShow(p.id());
            } catch (ValidationException | PermissionDeniedException ex) {
                UiComponents.showError("Unable to create profile", ex.getMessage());
            }
        }
    }

    private void showEditContextDialog(Person person) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Edit Coordination Context");
        dialog.setHeaderText("Update neutral preferences for " + person.fullName());
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(16));

        TextField contact = new TextField(person.preferredContactMethod());
        TextField lang = new TextField(person.preferredLanguage());
        TextField window = new TextField(person.homeContactWindow());
        TextField clinic = new TextField(person.primaryClinicRef());
        TextField nextAppt = new TextField(person.nextAppointmentLabel());
        TextArea note = new TextArea(person.accessibilityNote());
        note.setPrefRowCount(2);

        grid.addRow(0, UiComponents.fieldLabel("Preferred contact *"), contact);
        grid.addRow(1, UiComponents.fieldLabel("Preferred language *"), lang);
        grid.addRow(2, UiComponents.fieldLabel("Contact window"), window);
        grid.addRow(3, UiComponents.fieldLabel("Clinic reference"), clinic);
        grid.addRow(4, UiComponents.fieldLabel("Next demo appointment"), nextAppt);
        grid.addRow(5, UiComponents.fieldLabel("Accessibility / logistics"), note);

        dialog.getDialogPane().setContent(grid);
        Optional<ButtonType> res = dialog.showAndWait();
        if (res.isPresent() && res.get() == ButtonType.OK) {
            try {
                container.personService.updateContext(
                        person.id(), contact.getText(), lang.getText(),
                        window.getText(), note.getText(), clinic.getText(), nextAppt.getText()
                );
                renderProfile();
            } catch (ValidationException | PermissionDeniedException ex) {
                UiComponents.showError("Action not permitted", ex.getMessage());
            }
        }
    }

    private void showAddMemberDialog(Person person) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Add Care-Circle Member");
        dialog.setHeaderText("Add a fictional member to " + person.fullName() + "'s care circle");
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(16));

        TextField name = new TextField();
        ComboBox<Role> role = new ComboBox<>();
        role.getItems().setAll(Role.values());
        role.setValue(Role.CAREGIVER);
        TextField rel = new TextField("Family caregiver");
        TextField pref = new TextField(person.preferredContactMethod());

        grid.addRow(0, UiComponents.fieldLabel("Member name *"), name);
        grid.addRow(1, UiComponents.fieldLabel("Role *"), role);
        grid.addRow(2, UiComponents.fieldLabel("Relationship label"), rel);
        grid.addRow(3, UiComponents.fieldLabel("Contact preference"), pref);

        dialog.getDialogPane().setContent(grid);
        Optional<ButtonType> res = dialog.showAndWait();
        if (res.isPresent() && res.get() == ButtonType.OK) {
            try {
                container.personService.addCircleMember(
                        person.id(), name.getText(), role.getValue(), rel.getText(), pref.getText()
                );
                renderProfile();
            } catch (ValidationException | PermissionDeniedException ex) {
                UiComponents.showError("Unable to add member", ex.getMessage());
            }
        }
    }
}
