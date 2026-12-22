package com.carerelay.ui;

import com.carerelay.AppContainer;
import com.carerelay.model.CarePlanAcknowledgement;
import com.carerelay.model.CarePlanVersion;
import com.carerelay.model.Person;
import com.carerelay.util.DateTimeUtil;
import com.carerelay.util.PermissionDeniedException;
import com.carerelay.util.TextDiffUtil;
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
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.text.FontWeight;

import java.util.List;
import java.util.Optional;

public class CarePlanWorkspacePage implements MainShell.CareRelayPage {
    private final AppContainer container;
    private final MainShell shell;
    private final VBox root = new VBox(14);
    private final ComboBox<Person> personSelector = new ComboBox<>();
    private final VBox versionListBox = new VBox(8);
    private final VBox detailBox = new VBox(16);
    private String selectedPersonId;
    private String selectedVersionId;
    private boolean updatingSelector = false;

    public CarePlanWorkspacePage(AppContainer container, MainShell shell) {
        this.container = container;
        this.shell = shell;
        root.setPadding(new Insets(24, 28, 24, 28));
        root.setStyle("-fx-background-color: " + Theme.IVORY_BG + ";");

        HBox headerRight = new HBox(10);
        headerRight.setAlignment(Pos.CENTER_RIGHT);
        personSelector.setPrefWidth(210);
        personSelector.setStyle(Theme.inputStyle());
        personSelector.setOnAction(e -> {
            if (updatingSelector) return;
            Person p = personSelector.getValue();
            if (p != null && !p.id().equals(selectedPersonId)) {
                selectedPersonId = p.id();
                selectedVersionId = null;
                reloadVersionsAndDetail();
            }
        });
        Button newVersionBtn = new Button("+ New Version");
        Theme.stylePrimaryButton(newVersionBtn);
        newVersionBtn.setOnAction(e -> showNewVersionDialog());
        headerRight.getChildren().addAll(personSelector, newVersionBtn);

        root.getChildren().add(UiComponents.pageHeader(
                "Care plan workspace",
                "Store clinician-provided instructions, preserve version history, and track acknowledgements.",
                headerRight
        ));

        root.getChildren().add(UiComponents.noticeBanner(
                "CareRelay stores and shares clinician-provided instructions only. It does not generate care plans or treatment advice. Demo records are fictional.",
                false
        ));

        HBox split = new HBox(16);
        VBox.setVgrow(split, Priority.ALWAYS);

        VBox versionsPanel = new VBox(10);
        versionsPanel.setMinWidth(235);
        versionsPanel.setPrefWidth(250);
        versionsPanel.setPadding(new Insets(16));
        versionsPanel.setStyle(Theme.cardStyle());
        versionsPanel.getChildren().add(UiComponents.sectionTitle("Versions"));
        ScrollPane vScroll = new ScrollPane(versionListBox);
        vScroll.setFitToWidth(true);
        vScroll.setStyle("-fx-background-color: transparent; -fx-background: transparent; -fx-border-color: transparent;");
        VBox.setVgrow(vScroll, Priority.ALWAYS);
        versionsPanel.getChildren().add(vScroll);

        ScrollPane dScroll = new ScrollPane(detailBox);
        dScroll.setFitToWidth(true);
        Theme.setScrollTransparent(dScroll);
        HBox.setHgrow(dScroll, Priority.ALWAYS);

        split.getChildren().addAll(versionsPanel, dScroll);
        root.getChildren().add(split);
    }

    @Override
    public Node getView() {
        return root;
    }

    @Override
    public void onShow(String contextRecordId) {
        List<Person> people = container.personService.listAll().stream()
                .filter(p -> container.authorizationService.canView(p.id(), com.carerelay.model.RecordType.CARE_PLAN)).toList();
        updatingSelector = true;
        try {
            personSelector.getItems().setAll(people);
            if (contextRecordId != null && !contextRecordId.isBlank()) {
                selectedPersonId = contextRecordId;
                selectedVersionId = null;
            }
            if (people.isEmpty()) {
                selectedPersonId = null;
                selectedVersionId = null;
                versionListBox.getChildren().clear();
                detailBox.getChildren().setAll(UiComponents.emptyState(
                        "No care plans yet",
                        "Load fictional demo data from Overview or add a fictional person first.",
                        "Go to Overview",
                        () -> shell.navigateTo(MainShell.PAGE_OVERVIEW, null)
                ));
                return;
            }
            Person target = people.stream().filter(p -> p.id().equals(selectedPersonId)).findFirst().orElse(people.get(0));
            selectedPersonId = target.id();
            personSelector.setValue(target);
        } finally {
            updatingSelector = false;
        }
        reloadVersionsAndDetail();
    }

    private void reloadVersionsAndDetail() {
        versionListBox.getChildren().clear();
        detailBox.getChildren().clear();
        if (selectedPersonId == null) {
            return;
        }
        List<CarePlanVersion> versions = container.carePlanService.listVersions(selectedPersonId);
        if (versions.isEmpty()) {
            Label none = UiComponents.readableLabel("No versions saved yet.");
            none.setFont(Theme.sans(12.5, FontWeight.NORMAL));
            none.setStyle("-fx-text-fill: " + Theme.TEXT_MUTED + ";");
            versionListBox.getChildren().add(none);
            detailBox.getChildren().add(UiComponents.emptyState(
                    "Create the first care plan version",
                    "Record fictional clinician-provided instructions organized into daily support, appointments, and contacts.",
                    "+ New Version",
                    this::showNewVersionDialog
            ));
            return;
        }
        if (selectedVersionId == null || versions.stream().noneMatch(v -> v.id().equals(selectedVersionId))) {
            selectedVersionId = versions.get(0).id();
        }
        CarePlanVersion selected = versions.get(0);
        CarePlanVersion previous = null;
        for (int i = 0; i < versions.size(); i++) {
            CarePlanVersion v = versions.get(i);
            if (v.id().equals(selectedVersionId)) {
                selected = v;
                previous = (i + 1 < versions.size()) ? versions.get(i + 1) : null;
            }
            boolean isCurrent = v.id().equals(selectedVersionId);
            VBox item = new VBox(3);
            item.setPadding(new Insets(10, 12, 10, 12));
            item.setStyle(isCurrent ? Theme.selectedCardStyle()
                    : "-fx-background-color: transparent; -fx-background-radius: 9; -fx-border-color: " + Theme.BORDER + "; -fx-border-radius: 9; -fx-cursor: hand;");
            UiComponents.activateCard(item, () -> {
                selectedVersionId = v.id();
                reloadVersionsAndDetail();
            });
            HBox top = new HBox(6);
            top.setAlignment(Pos.CENTER_LEFT);
            Label ver = UiComponents.readableLabel(v.versionLabel());
            ver.setFont(Theme.sans(13, FontWeight.BOLD));
            ver.setStyle("-fx-text-fill: " + Theme.PLUM_TEXT + ";");
            top.getChildren().add(ver);
            if (i == 0) {
                top.getChildren().add(Theme.pill("Latest", Theme.SAGE_BG, Theme.SAGE_TEXT, Theme.SAGE_BORDER));
            }
            Label t = UiComponents.readableLabel(v.title());
            t.setFont(Theme.sans(12, FontWeight.SEMI_BOLD));
            t.setStyle("-fx-text-fill: " + Theme.TEXT_PRIMARY + ";");
            t.setWrapText(true);
            Label dt = UiComponents.readableLabel(DateTimeUtil.formatDisplayDate(v.createdAt()));
            dt.setFont(Theme.sans(11, FontWeight.NORMAL));
            dt.setStyle("-fx-text-fill: " + Theme.TEXT_MUTED + ";");
            item.getChildren().addAll(top, t, dt);
            versionListBox.getChildren().add(item);
        }

        renderVersionDetail(selected, previous);
    }

    private void renderVersionDetail(CarePlanVersion version, CarePlanVersion previous) {
        // Metadata card
        VBox metaCard = new VBox(8);
        metaCard.setPadding(new Insets(18));
        metaCard.setStyle(Theme.cardStyle());
        VBox titleRow = new VBox(7);
        titleRow.setAlignment(Pos.CENTER_LEFT);
        Label t = UiComponents.readableLabel(version.versionLabel() + " — " + version.title());
        t.setFont(Theme.serif(21, FontWeight.BOLD));
        t.setStyle("-fx-text-fill: " + Theme.PLUM_TEXT + ";");
        titleRow.getChildren().addAll(t, Theme.pill("Preserved Version", Theme.SURFACE_WARM, Theme.TEXT_SECONDARY, Theme.BORDER_STRONG));
        Label meta = UiComponents.readableLabel("Source: " + version.source() + "  ·  Entered by: " + version.authorName()
                + "  ·  " + DateTimeUtil.formatDisplayDateTime(version.createdAt()));
        meta.setFont(Theme.sans(12, FontWeight.NORMAL));
        meta.setStyle("-fx-text-fill: " + Theme.TEXT_SECONDARY + ";");
        meta.setWrapText(true);
        Label summary = UiComponents.readableLabel("Change summary: " + version.changeSummary());
        summary.setFont(Theme.sans(12.5, FontWeight.MEDIUM));
        summary.setStyle("-fx-text-fill: " + Theme.TEAL_PRIMARY + ";");
        metaCard.getChildren().addAll(titleRow, meta, summary);
        detailBox.getChildren().add(metaCard);

        // Sections
        VBox secGrid = new VBox(12);
        VBox leftSecs = new VBox(12,
                sectionCard("Daily support", version.dailySupportSection()),
                sectionCard("Additional notes", version.additionalNotes().isEmpty() ? "No additional notes." : version.additionalNotes())
        );
        VBox rightSecs = new VBox(12,
                sectionCard("Appointments", version.appointmentsSection().isEmpty() ? "None listed." : version.appointmentsSection()),
                sectionCard("Contacts", version.contactsSection().isEmpty() ? "None listed." : version.contactsSection())
        );
        HBox.setHgrow(leftSecs, Priority.ALWAYS);
        HBox.setHgrow(rightSecs, Priority.ALWAYS);
        secGrid.getChildren().addAll(leftSecs, rightSecs);
        detailBox.getChildren().add(secGrid);

        // Acknowledgement Panel
        VBox ackCard = new VBox(10);
        ackCard.setPadding(new Insets(18));
        ackCard.setStyle(Theme.cardStyle());
        ackCard.getChildren().add(UiComponents.sectionTitle("Care-circle acknowledgements (" + version.versionLabel() + ")"));

        List<CarePlanAcknowledgement> acks = container.carePlanService.listAcknowledgements(version.id());
        if (acks.isEmpty()) {
            Label none = UiComponents.readableLabel("No care-circle members assigned.");
            none.setStyle("-fx-text-fill: " + Theme.TEXT_MUTED + ";");
            ackCard.getChildren().add(none);
        } else {
            for (CarePlanAcknowledgement ack : acks) {
                javafx.scene.layout.FlowPane row = new javafx.scene.layout.FlowPane(10, 8);
                row.setAlignment(Pos.CENTER_LEFT);
                row.setPadding(new Insets(9, 12, 9, 12));
                row.setStyle("-fx-background-color: " + Theme.SURFACE_WARM + "; -fx-background-radius: 9;");

                VBox info = new VBox(2);
                info.setPrefWidth(210);
                Label nm = UiComponents.readableLabel(ack.memberName() + " (" + ack.memberRole().getDisplayName() + ")");
                nm.setFont(Theme.sans(13, FontWeight.SEMI_BOLD));
                nm.setStyle("-fx-text-fill: " + Theme.TEXT_PRIMARY + ";");
                Label st = UiComponents.readableLabel(ack.acknowledged()
                        ? "Acknowledged " + DateTimeUtil.formatDisplayDateTime(ack.acknowledgedAt())
                        + (ack.note().isEmpty() ? "" : " · " + ack.note())
                        : "Awaiting acknowledgement");
                st.setFont(Theme.sans(11.5, FontWeight.NORMAL));
                st.setStyle("-fx-text-fill: " + Theme.TEXT_SECONDARY + ";");
                st.setWrapText(true);
                info.getChildren().addAll(nm, st);

                Region sp = new Region();
                HBox.setHgrow(sp, Priority.ALWAYS);

                if (ack.acknowledged()) {
                    row.getChildren().addAll(info, sp, Theme.pill("Acknowledged", Theme.SAGE_BG, Theme.SAGE_TEXT, Theme.SAGE_BORDER));
                } else {
                    boolean delegated = container.session.getActiveRole() != ack.memberRole();
                    Button ackBtn = new Button(delegated ? "Record on behalf" : "Acknowledge");
                    Theme.stylePrimaryButton(ackBtn);
                    ackBtn.setDisable(!container.carePlanService.canRecordAcknowledgement(ack));
                    ackBtn.setTooltip(new javafx.scene.control.Tooltip(delegated
                            ? "Only the Care Coordinator can record a member acknowledgement on their behalf."
                            : "Record receipt using the matching simulated role. This is not identity verification."));
                    ackBtn.setOnAction(e -> {
                        try {
                            javafx.scene.control.TextInputDialog confirmation = new javafx.scene.control.TextInputDialog();
                            confirmation.setTitle(delegated ? "Record on behalf of member" : "Acknowledge care plan");
                            confirmation.setHeaderText("Fictional acknowledgement for " + ack.memberName());
                            confirmation.setContentText(delegated ? "How was their acknowledgement received?" : "Receipt note:");
                            var note = confirmation.showAndWait();
                            if (note.isEmpty()) return;
                            container.carePlanService.recordAcknowledgement(version.id(), ack.memberId(),
                                    (delegated ? "Recorded on behalf by " : "Recorded by ")
                                            + container.session.getActorName() + ": "
                                            + DateTimeUtil.requireNonBlank(note.get(), "Receipt note"));
                            reloadVersionsAndDetail();
                        } catch (ValidationException | PermissionDeniedException ex) {
                            UiComponents.showError("Unable to acknowledge", ex.getMessage());
                        }
                    });
                    row.getChildren().addAll(info, sp, Theme.pill("Pending", Theme.CORAL_BG, Theme.CORAL_TEXT, Theme.CORAL_BORDER), ackBtn);
                }
                ackCard.getChildren().add(row);
            }
        }
        detailBox.getChildren().add(ackCard);

        // Version Diff Panel
        VBox diffCard = new VBox(10);
        diffCard.setPadding(new Insets(18));
        diffCard.setStyle(Theme.cardStyle());
        String diffHeader = previous == null
                ? "Changes in " + version.versionLabel() + " (initial version)"
                : "Version comparison: " + previous.versionLabel() + " → " + version.versionLabel();
        diffCard.getChildren().add(UiComponents.sectionTitle(diffHeader));

        List<TextDiffUtil.SectionDiff> diffs = container.carePlanService.compareVersions(previous, version);
        boolean anyChange = false;
        for (TextDiffUtil.SectionDiff sd : diffs) {
            if (!sd.changed() && previous != null) continue;
            anyChange = true;
            VBox secDiff = new VBox(3);
            secDiff.setPadding(new Insets(8, 12, 8, 12));
            secDiff.setStyle(Theme.warmCardStyle());
            Label sName = UiComponents.readableLabel(sd.sectionName() + (sd.changed() ? " (changed)" : ""));
            sName.setFont(Theme.sans(12, FontWeight.BOLD));
            sName.setStyle("-fx-text-fill: " + Theme.PLUM_TEXT + ";");
            secDiff.getChildren().add(sName);
            for (TextDiffUtil.DiffLine dl : sd.lines()) {
                String prefix = switch (dl.type()) {
                    case ADDED -> "+ ";
                    case REMOVED -> "− ";
                    case UNCHANGED -> "  ";
                };
                String bg = switch (dl.type()) {
                    case ADDED -> Theme.SAGE_BG;
                    case REMOVED -> Theme.CORAL_BG;
                    case UNCHANGED -> "transparent";
                };
                String fg = switch (dl.type()) {
                    case ADDED -> Theme.SAGE_TEXT;
                    case REMOVED -> Theme.CORAL_TEXT;
                    case UNCHANGED -> Theme.TEXT_SECONDARY;
                };
                Label line = UiComponents.readableLabel(prefix + dl.text());
                line.setFont(Theme.sans(12, dl.type() == TextDiffUtil.DiffType.UNCHANGED ? FontWeight.NORMAL : FontWeight.MEDIUM));
                line.setStyle("-fx-background-color: " + bg + "; -fx-text-fill: " + fg + "; -fx-padding: 2 6 2 6; -fx-background-radius: 4;");
                line.setWrapText(true);
                line.setMaxWidth(Double.MAX_VALUE);
                secDiff.getChildren().add(line);
            }
            diffCard.getChildren().add(secDiff);
        }
        if (!anyChange) {
            Label unchanged = UiComponents.readableLabel("No text differences between these versions.");
            unchanged.setStyle("-fx-text-fill: " + Theme.TEXT_MUTED + ";");
            diffCard.getChildren().add(unchanged);
        }
        detailBox.getChildren().add(diffCard);
    }

    private VBox sectionCard(String title, String content) {
        VBox box = new VBox(6);
        box.setPadding(new Insets(16));
        box.setStyle(Theme.cardStyle());
        Label t = UiComponents.readableLabel(title);
        t.setFont(Theme.sans(13.5, FontWeight.BOLD));
        t.setStyle("-fx-text-fill: " + Theme.PLUM_TEXT + ";");
        Label c = UiComponents.readableLabel(content);
        c.setFont(Theme.sans(13, FontWeight.NORMAL));
        c.setStyle("-fx-text-fill: " + Theme.TEXT_PRIMARY + ";");
        c.setWrapText(true);
        box.getChildren().addAll(t, c);
        return box;
    }

    private void showNewVersionDialog() {
        if (selectedPersonId == null) {
            UiComponents.showError("Select a person", "Please select a fictional person first.");
            return;
        }
        Optional<CarePlanVersion> latest = container.carePlanService.getLatestVersion(selectedPersonId);

        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Create New Care Plan Version");
        dialog.setHeaderText("Saves a new version while preserving all earlier versions.");
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(16));

        TextField title = new TextField(latest.map(CarePlanVersion::title).orElse("Post-visit coordination sheet"));
        TextField source = new TextField(latest.map(CarePlanVersion::source).orElse("Riverside Demo Clinic (fictional)"));
        TextArea daily = new TextArea(latest.map(CarePlanVersion::dailySupportSection).orElse(""));
        daily.setPrefRowCount(3);
        TextArea appts = new TextArea(latest.map(CarePlanVersion::appointmentsSection).orElse(""));
        appts.setPrefRowCount(2);
        TextArea contacts = new TextArea(latest.map(CarePlanVersion::contactsSection).orElse(""));
        contacts.setPrefRowCount(2);
        TextArea notes = new TextArea(latest.map(CarePlanVersion::additionalNotes).orElse("Demo placeholder — fictional instructions only."));
        notes.setPrefRowCount(2);
        TextField summary = new TextField();
        summary.setPromptText("Summarize what changed in this version");

        grid.addRow(0, UiComponents.fieldLabel("Title *"), title);
        grid.addRow(1, UiComponents.fieldLabel("Source *"), source);
        grid.addRow(2, UiComponents.fieldLabel("Daily support *"), daily);
        grid.addRow(3, UiComponents.fieldLabel("Appointments"), appts);
        grid.addRow(4, UiComponents.fieldLabel("Contacts"), contacts);
        grid.addRow(5, UiComponents.fieldLabel("Additional notes"), notes);
        grid.addRow(6, UiComponents.fieldLabel("Change summary"), summary);

        dialog.getDialogPane().setContent(grid);
        dialog.getDialogPane().setPrefWidth(560);
        Optional<ButtonType> res = dialog.showAndWait();
        if (res.isPresent() && res.get() == ButtonType.OK) {
            try {
                CarePlanVersion created = container.carePlanService.createNewVersion(
                        selectedPersonId, title.getText(), source.getText(),
                        daily.getText(), appts.getText(), contacts.getText(),
                        notes.getText(), summary.getText()
                );
                selectedVersionId = created.id();
                reloadVersionsAndDetail();
            } catch (ValidationException | PermissionDeniedException ex) {
                UiComponents.showError("Unable to save version", ex.getMessage());
            }
        }
    }
}
