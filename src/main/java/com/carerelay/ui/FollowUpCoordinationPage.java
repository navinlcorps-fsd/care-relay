package com.carerelay.ui;

import com.carerelay.AppContainer;
import com.carerelay.model.FollowUpOutreach;
import com.carerelay.model.FollowUpStatus;
import com.carerelay.model.FollowUpTask;
import com.carerelay.model.Person;
import com.carerelay.model.Role;
import com.carerelay.util.DateTimeUtil;
import com.carerelay.util.PermissionDeniedException;
import com.carerelay.util.ValidationException;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.text.FontWeight;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class FollowUpCoordinationPage implements MainShell.CareRelayPage {
    private final AppContainer container;
    private final MainShell shell;
    private final VBox root = new VBox(14);
    private final TextField searchField = new TextField();
    private final ComboBox<String> statusFilter = new ComboBox<>();
    private final ScrollPane boardScroll = new ScrollPane();
    private final HBox boardRow = new HBox(12);
    private final VBox inspectorPane = new VBox(12);
    private final HBox weekStrip = new HBox(8);
    private boolean calendarMode = false;
    private final Button boardToggleBtn = new Button("Task board");
    private final Button calToggleBtn = new Button("Upcoming list");
    private String selectedTaskId;

    public FollowUpCoordinationPage(AppContainer container, MainShell shell) {
        this.container = container;
        this.shell = shell;
        root.setPadding(new Insets(20, 22, 20, 22));
        root.setStyle("-fx-background-color: " + Theme.IVORY_BG + ";");

        Button addBtn = new Button("+ New follow-up");
        Theme.stylePrimaryButton(addBtn);
        addBtn.setOnAction(e -> showNewFollowUpDialog());

        root.getChildren().add(UiComponents.pageHeader(
                "Follow-up coordination",
                "Track clinic-recommended follow-up requests through local demo status steps.",
                addBtn
        ));

        root.getChildren().add(UiComponents.noticeBanner(
                "CareRelay tracks coordination notes only. It does not book real appointments, send messages, or contact clinics.",
                false
        ));

        // Compact 7-day strip
        weekStrip.setPadding(new Insets(10, 12, 10, 12));
        weekStrip.setStyle(Theme.warmCardStyle());
        root.getChildren().add(weekStrip);

        // Toolbar (wraps cleanly on narrower laptop screens)
        FlowPane toolbar = new FlowPane(10, 8);
        toolbar.setAlignment(Pos.CENTER_LEFT);
        boardToggleBtn.setOnAction(e -> {
            calendarMode = false;
            updateToggleStyle();
            reload();
        });
        calToggleBtn.setOnAction(e -> {
            calendarMode = true;
            updateToggleStyle();
            reload();
        });
        updateToggleStyle();

        searchField.setPromptText("Search follow-ups, people, or owners...");
        searchField.setStyle(Theme.inputStyle());
        searchField.setPrefWidth(240);
        searchField.textProperty().addListener((o, a, b) -> reload());

        statusFilter.getItems().add("All statuses");
        for (FollowUpStatus s : FollowUpStatus.values()) {
            statusFilter.getItems().add(s.getDisplayName());
        }
        statusFilter.setValue("All statuses");
        statusFilter.setStyle(Theme.inputStyle());
        statusFilter.setOnAction(e -> reload());

        toolbar.getChildren().addAll(boardToggleBtn, calToggleBtn, searchField, statusFilter);
        root.getChildren().add(toolbar);

        // Main Split: Board/List on left + Detail Inspector on right
        HBox split = new HBox(14);
        VBox.setVgrow(split, Priority.ALWAYS);

        boardScroll.setContent(boardRow);
        boardScroll.setFitToHeight(true);
        boardScroll.setFitToWidth(false);
        boardScroll.setPannable(false);
        Theme.setScrollTransparent(boardScroll);
        HBox.setHgrow(boardScroll, Priority.ALWAYS);

        VBox inspectorCard = new VBox(inspectorPane);
        inspectorCard.setPadding(new Insets(14));
        inspectorCard.setStyle(Theme.cardStyle());
        ScrollPane insScroll = new ScrollPane(inspectorCard);
        insScroll.setFitToWidth(true);
        insScroll.setStyle("-fx-background-color: transparent; -fx-background: transparent; -fx-border-color: transparent;");
        insScroll.setMinWidth(265);
        insScroll.setPrefWidth(285);
        insScroll.setMaxWidth(310);

        split.getChildren().addAll(boardScroll, insScroll);
        root.getChildren().add(split);
    }

    private void updateToggleStyle() {
        if (calendarMode) {
            Theme.styleSubtleButton(boardToggleBtn);
            Theme.stylePrimaryButton(calToggleBtn);
        } else {
            Theme.stylePrimaryButton(boardToggleBtn);
            Theme.styleSubtleButton(calToggleBtn);
        }
    }

    @Override
    public Node getView() {
        return root;
    }

    @Override
    public void onShow(String contextRecordId) {
        if (contextRecordId != null && !contextRecordId.isBlank()) {
            selectedTaskId = contextRecordId;
            statusFilter.setValue("All statuses");
        }
        reload();
    }

    private void reload() {
        weekStrip.getChildren().clear();
        boardRow.getChildren().clear();
        inspectorPane.getChildren().clear();

        Map<String, String> names = container.overviewService.personNameMap();
        List<FollowUpTask> all = container.followUpService.listAll();
        buildWeekStrip(all, names);

        String q = searchField.getText() == null ? "" : searchField.getText().trim().toLowerCase();
        String sf = statusFilter.getValue();

        List<FollowUpTask> filtered = all.stream()
                .filter(f -> !calendarMode || !f.status().isTerminal())
                .filter(f -> sf == null || "All statuses".equals(sf) || f.status().getDisplayName().equals(sf))
                .filter(f -> q.isEmpty()
                        || f.title().toLowerCase().contains(q)
                        || f.ownerName().toLowerCase().contains(q)
                        || f.clinicSource().toLowerCase().contains(q)
                        || names.getOrDefault(f.personId(), "").toLowerCase().contains(q))
                .toList();

        if (filtered.isEmpty()) {
            boardRow.getChildren().add(UiComponents.emptyState(
                    "No follow-up tasks",
                    "Create a fictional follow-up request or adjust your filters.",
                    "+ New follow-up",
                    this::showNewFollowUpDialog
            ));
            return;
        }

        if (selectedTaskId == null || filtered.stream().noneMatch(f -> f.id().equals(selectedTaskId))) {
            selectedTaskId = filtered.get(0).id();
        }

        if (calendarMode) {
            boardScroll.setFitToWidth(true);
            VBox listBox = new VBox(8);
            listBox.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(listBox, Priority.ALWAYS);
            for (FollowUpTask f : filtered) {
                listBox.getChildren().add(taskCard(f, names.getOrDefault(f.personId(), "Demo Person"), f.id().equals(selectedTaskId)));
            }
            boardRow.getChildren().add(listBox);
        } else {
            boardScroll.setFitToWidth(false);
            boardRow.setPadding(new Insets(2, 4, 8, 2));
            for (FollowUpStatus status : List.of(
                    FollowUpStatus.NEEDS_SCHEDULING,
                    FollowUpStatus.CONTACT_IN_PROGRESS,
                    FollowUpStatus.CONFIRMED,
                    FollowUpStatus.COMPLETED
            )) {
                List<FollowUpTask> colTasks = filtered.stream().filter(f -> f.status() == status).toList();
                VBox col = new VBox(10);
                col.setMinWidth(195);
                col.setPrefWidth(210);
                col.setMaxWidth(240);

                HBox colHead = new HBox(6);
                colHead.setAlignment(Pos.CENTER_LEFT);
                Label title = UiComponents.readableLabel(status.getDisplayName());
                title.setFont(Theme.sans(12.5, FontWeight.BOLD));
                title.setStyle("-fx-text-fill: " + Theme.PLUM_TEXT + ";");
                Label count = Theme.pill(String.valueOf(colTasks.size()), Theme.SURFACE_WARM, Theme.TEXT_SECONDARY, Theme.BORDER);
                colHead.getChildren().addAll(title, count);
                col.getChildren().add(colHead);

                for (FollowUpTask f : colTasks) {
                    col.getChildren().add(taskCard(f, names.getOrDefault(f.personId(), "Demo Person"), f.id().equals(selectedTaskId)));
                }
                boardRow.getChildren().add(col);
            }
            long cancelledCount = filtered.stream().filter(f -> f.status() == FollowUpStatus.CANCELLED).count();
            if (cancelledCount > 0) {
                VBox cancelledCol = new VBox(10);
                cancelledCol.setMinWidth(185);
                cancelledCol.setPrefWidth(200);
                HBox colHead = new HBox(6);
                colHead.setAlignment(Pos.CENTER_LEFT);
                Label title = UiComponents.readableLabel(FollowUpStatus.CANCELLED.getDisplayName());
                title.setFont(Theme.sans(12.5, FontWeight.BOLD));
                title.setStyle("-fx-text-fill: " + Theme.TEXT_MUTED + ";");
                Label count = Theme.pill(String.valueOf(cancelledCount), Theme.SURFACE_WARM, Theme.TEXT_MUTED, Theme.BORDER);
                colHead.getChildren().addAll(title, count);
                cancelledCol.getChildren().add(colHead);
                filtered.stream().filter(f -> f.status() == FollowUpStatus.CANCELLED)
                        .forEach(f -> cancelledCol.getChildren().add(taskCard(f, names.getOrDefault(f.personId(), "Demo Person"), f.id().equals(selectedTaskId))));
                boardRow.getChildren().add(cancelledCol);
            }
        }

        filtered.stream()
                .filter(f -> f.id().equals(selectedTaskId))
                .findFirst()
                .ifPresent(f -> renderInspector(f, names.getOrDefault(f.personId(), "Demo Person")));
    }

    private void buildWeekStrip(List<FollowUpTask> all, Map<String, String> names) {
        LocalDate today = DateTimeUtil.today();
        for (int i = 0; i < 7; i++) {
            LocalDate d = today.plusDays(i);
            long count = all.stream().filter(f -> d.equals(f.dueDate()) && !f.status().isTerminal()).count();
            VBox day = new VBox(2);
            day.setAlignment(Pos.CENTER);
            day.setPadding(new Insets(6, 8, 6, 8));
            HBox.setHgrow(day, Priority.ALWAYS);
            day.setStyle(i == 0
                    ? "-fx-background-color: " + Theme.SAGE_BG + "; -fx-border-color: " + Theme.SAGE_BORDER + "; -fx-border-radius: 8; -fx-background-radius: 8;"
                    : "-fx-background-color: " + Theme.SURFACE + "; -fx-border-color: " + Theme.BORDER + "; -fx-border-radius: 8; -fx-background-radius: 8;");
            Label dl = UiComponents.readableLabel(DateTimeUtil.formatDisplayDateDow(d));
            dl.setFont(Theme.sans(11, FontWeight.BOLD));
            dl.setStyle("-fx-text-fill: " + (i == 0 ? Theme.SAGE_TEXT : Theme.TEXT_SECONDARY) + ";");
            Label cl = UiComponents.readableLabel(count == 0 ? "—" : count + (count == 1 ? " task" : " tasks"));
            cl.setFont(Theme.sans(11.5, FontWeight.SEMI_BOLD));
            cl.setStyle("-fx-text-fill: " + (count > 0 ? Theme.PLUM_TEXT : Theme.TEXT_MUTED) + ";");
            day.getChildren().addAll(dl, cl);
            weekStrip.getChildren().add(day);
        }
    }

    private VBox taskCard(FollowUpTask f, String personName, boolean selected) {
        VBox card = new VBox(5);
        card.setPadding(new Insets(12));
        card.setStyle(selected ? Theme.selectedCardStyle() : Theme.cardStyle() + "-fx-cursor: hand;");
        UiComponents.activateCard(card, () -> {
            selectedTaskId = f.id();
            reload();
        });

        Label pn = UiComponents.readableLabel(personName);
        pn.setFont(Theme.sans(13, FontWeight.BOLD));
        pn.setStyle("-fx-text-fill: " + Theme.TEXT_PRIMARY + ";");

        Label title = UiComponents.readableLabel(f.title());
        title.setFont(Theme.sans(12, FontWeight.NORMAL));
        title.setStyle("-fx-text-fill: " + Theme.TEXT_SECONDARY + ";");
        title.setWrapText(true);

        Label due = UiComponents.readableLabel("Due: " + DateTimeUtil.formatDisplayDate(f.dueDate()));
        due.setFont(Theme.sans(11.5, FontWeight.SEMI_BOLD));
        due.setStyle("-fx-text-fill: " + (f.isOverdue(DateTimeUtil.today()) ? Theme.CORAL_TEXT : Theme.TEXT_MUTED) + ";");

        Label owner = UiComponents.readableLabel("Owner: " + f.ownerName());
        owner.setFont(Theme.sans(11.5, FontWeight.NORMAL));
        owner.setStyle("-fx-text-fill: " + Theme.TEXT_MUTED + ";");

        Label pill = Theme.followUpStatusPill(f.status(), f.isOverdue(DateTimeUtil.today()));
        pill.setWrapText(true);
        pill.setMaxWidth(Double.MAX_VALUE);
        pill.setTooltip(new Tooltip(pill.getText()));
        card.getChildren().addAll(pn, title, due, owner, pill);
        return card;
    }

    private void renderInspector(FollowUpTask f, String personName) {
        Label name = UiComponents.readableLabel(personName);
        name.setFont(Theme.serif(20, FontWeight.BOLD));
        name.setStyle("-fx-text-fill: " + Theme.PLUM_TEXT + ";");

        Label statusPill = Theme.followUpStatusPill(f.status(), f.isOverdue(DateTimeUtil.today()));

        VBox details = new VBox(4);
        details.setPadding(new Insets(10));
        details.setStyle(Theme.warmCardStyle());
        details.getChildren().addAll(
                insRow("Request", f.title()),
                insRow("Clinic source", f.clinicSource()),
                insRow("Owner", f.ownerName() + " (" + f.ownerRole().getDisplayName() + ")"),
                insRow("Due date", DateTimeUtil.formatDisplayDate(f.dueDate())),
                insRow("Contact method", f.contactMethod()),
                insRow("Confirmation", f.confirmationDetails().isEmpty() ? "Not yet confirmed" : f.confirmationDetails())
        );

        // Outreach timeline
        Label otTitle = UiComponents.readableLabel("Outreach timeline");
        otTitle.setFont(Theme.sans(13, FontWeight.BOLD));
        otTitle.setStyle("-fx-text-fill: " + Theme.PLUM_TEXT + ";");
        VBox timeline = new VBox(6);
        List<FollowUpOutreach> logs = container.followUpService.listOutreach(f.id());
        if (logs.isEmpty()) {
            Label none = UiComponents.readableLabel("No outreach logged yet.");
            none.setFont(Theme.sans(12, FontWeight.NORMAL));
            none.setStyle("-fx-text-fill: " + Theme.TEXT_MUTED + ";");
            timeline.getChildren().add(none);
        } else {
            for (FollowUpOutreach o : logs) {
                VBox lb = new VBox(2);
                lb.setPadding(new Insets(7, 9, 7, 9));
                lb.setStyle(Theme.warmCardStyle());
                Label head = UiComponents.readableLabel(DateTimeUtil.formatDisplayDate(o.createdAt()) + " · " + o.channel());
                head.setFont(Theme.sans(11, FontWeight.BOLD));
                head.setStyle("-fx-text-fill: " + Theme.SAGE_TEXT + ";");
                Label sum = UiComponents.readableLabel(o.summary());
                sum.setFont(Theme.sans(12, FontWeight.NORMAL));
                sum.setStyle("-fx-text-fill: " + Theme.TEXT_PRIMARY + ";");
                sum.setWrapText(true);
                lb.getChildren().addAll(head, sum);
                if (!o.responseNote().isEmpty()) {
                    Label rn = UiComponents.readableLabel("Response: " + o.responseNote());
                    rn.setFont(Theme.sans(11.5, FontWeight.NORMAL));
                    rn.setStyle("-fx-text-fill: " + Theme.TEXT_SECONDARY + ";");
                    rn.setWrapText(true);
                    lb.getChildren().add(rn);
                }
                timeline.getChildren().add(lb);
            }
        }

        // Actions
        VBox actions = new VBox(8);
        Button logBtn = new Button("Log outreach");
        logBtn.setMaxWidth(Double.MAX_VALUE);
        Theme.stylePrimaryButton(logBtn);
        logBtn.setDisable(f.status().isTerminal());
        if (logBtn.isDisabled()) {
            logBtn.setTooltip(new Tooltip("Outreach cannot be logged for a " + f.status().getDisplayName() + " follow-up."));
        }
        logBtn.setOnAction(e -> showLogOutreachDialog(f));

        Button confirmBtn = new Button("Confirm follow-up");
        confirmBtn.setMaxWidth(Double.MAX_VALUE);
        Theme.styleSecondaryButton(confirmBtn);
        confirmBtn.setDisable(!f.status().canTransitionTo(FollowUpStatus.CONFIRMED));
        if (confirmBtn.isDisabled()) {
            confirmBtn.setTooltip(new Tooltip("Cannot confirm from status '" + f.status().getDisplayName() + "'."));
        }
        confirmBtn.setOnAction(e -> showConfirmDialog(f));

        Button completeBtn = new Button("Mark completed");
        completeBtn.setMaxWidth(Double.MAX_VALUE);
        Theme.styleSecondaryButton(completeBtn);
        completeBtn.setDisable(!f.status().canTransitionTo(FollowUpStatus.COMPLETED));
        if (completeBtn.isDisabled()) {
            completeBtn.setTooltip(new Tooltip("Confirm the follow-up first before marking it completed."));
        }
        completeBtn.setOnAction(e -> {
            try {
                container.followUpService.complete(f.id(), "Completed in local coordination board.");
                reload();
            } catch (ValidationException | PermissionDeniedException ex) {
                UiComponents.showError("Unable to complete", ex.getMessage());
            }
        });

        Button reassignBtn = new Button("Reassign owner");
        reassignBtn.setMaxWidth(Double.MAX_VALUE);
        Theme.styleSubtleButton(reassignBtn);
        reassignBtn.setOnAction(e -> showReassignDialog(f));

        Button cancelBtn = new Button("Cancel follow-up");
        cancelBtn.setMaxWidth(Double.MAX_VALUE);
        Theme.styleDangerButton(cancelBtn);
        cancelBtn.setDisable(!f.status().canTransitionTo(FollowUpStatus.CANCELLED));
        if (cancelBtn.isDisabled()) {
            cancelBtn.setTooltip(new Tooltip("Cannot cancel a follow-up that is already " + f.status().getDisplayName() + "."));
        }
        cancelBtn.setOnAction(e -> {
            try {
                container.followUpService.cancel(f.id(), "Cancelled via coordination board.");
                reload();
            } catch (ValidationException | PermissionDeniedException ex) {
                UiComponents.showError("Unable to cancel", ex.getMessage());
            }
        });

        Button reopenBtn = new Button("Reopen follow-up");
        Theme.styleSecondaryButton(reopenBtn);
        reopenBtn.setMaxWidth(Double.MAX_VALUE);
        reopenBtn.setOnAction(e -> {
            try { container.followUpService.reopen(f.id(), "Reopened in fictional coordination workspace."); reload(); }
            catch (ValidationException | PermissionDeniedException ex) { UiComponents.showError("Unable to reopen", ex.getMessage()); }
        });
        actions.getChildren().addAll(logBtn, confirmBtn, completeBtn, reassignBtn, cancelBtn);
        if (f.status() == FollowUpStatus.CANCELLED) actions.getChildren().add(reopenBtn);
        for (var action : actions.getChildren()) if (action instanceof Button button) {
            UiComponents.restrictAction(button, container, f.personId(), com.carerelay.model.RecordType.FOLLOW_UP, com.carerelay.service.AuthorizationService.Action.COORDINATE);
        }
        inspectorPane.getChildren().addAll(name, statusPill, details, otTitle, timeline, actions);
    }

    private VBox insRow(String label, String value) {
        VBox b = new VBox(1);
        Label l = UiComponents.fieldLabel(label);
        Label v = UiComponents.readableLabel(value);
        v.setFont(Theme.sans(12.5, FontWeight.MEDIUM));
        v.setStyle("-fx-text-fill: " + Theme.TEXT_PRIMARY + ";");
        v.setWrapText(true);
        b.getChildren().addAll(l, v);
        return b;
    }

    private void showNewFollowUpDialog() {
        List<Person> people = container.personService.listAll();
        if (people.isEmpty()) {
            UiComponents.showError("No people available", "Load demo data or add a fictional person first.");
            return;
        }
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("New Follow-up Request");
        dialog.setHeaderText("Track a clinic-recommended follow-up locally.");
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(16));

        ComboBox<Person> personBox = new ComboBox<>();
        personBox.getItems().setAll(people);
        personBox.setValue(people.get(0));
        TextField title = new TextField();
        TextField source = new TextField("Riverside Demo Clinic");
        TextField owner = new TextField(container.session.getActorName());
        ComboBox<Role> ownerRole = new ComboBox<>();
        ownerRole.getItems().setAll(Role.values());
        ownerRole.setValue(container.session.getActiveRole());
        DatePicker due = new DatePicker(LocalDate.now().plusDays(3));
        TextField method = new TextField("Phone call");
        TextArea desc = new TextArea();
        desc.setPrefRowCount(2);

        grid.addRow(0, UiComponents.fieldLabel("Person *"), personBox);
        grid.addRow(1, UiComponents.fieldLabel("Follow-up title *"), title);
        grid.addRow(2, UiComponents.fieldLabel("Clinic source *"), source);
        grid.addRow(3, UiComponents.fieldLabel("Owner name *"), owner);
        grid.addRow(4, UiComponents.fieldLabel("Owner role"), ownerRole);
        grid.addRow(5, UiComponents.fieldLabel("Due date *"), due);
        grid.addRow(6, UiComponents.fieldLabel("Contact method *"), method);
        grid.addRow(7, UiComponents.fieldLabel("Details"), desc);

        dialog.getDialogPane().setContent(grid);
        Optional<ButtonType> res = dialog.showAndWait();
        if (res.isPresent() && res.get() == ButtonType.OK) {
            try {
                FollowUpTask created = container.followUpService.createFollowUp(
                        personBox.getValue().id(), title.getText(), source.getText(),
                        desc.getText(), owner.getText(), ownerRole.getValue(),
                        due.getValue(), method.getText()
                );
                selectedTaskId = created.id();
                reload();
            } catch (ValidationException | PermissionDeniedException ex) {
                UiComponents.showError("Unable to create follow-up", ex.getMessage());
            }
        }
    }

    private void showLogOutreachDialog(FollowUpTask f) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Log Outreach");
        dialog.setHeaderText("Record an outreach note for: " + f.title());
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(16));
        TextField channel = new TextField(f.contactMethod());
        TextArea summary = new TextArea();
        summary.setPrefRowCount(2);
        TextArea resp = new TextArea();
        resp.setPrefRowCount(2);
        grid.addRow(0, UiComponents.fieldLabel("Channel"), channel);
        grid.addRow(1, UiComponents.fieldLabel("Outreach summary *"), summary);
        grid.addRow(2, UiComponents.fieldLabel("Response note"), resp);
        dialog.getDialogPane().setContent(grid);

        Optional<ButtonType> res = dialog.showAndWait();
        if (res.isPresent() && res.get() == ButtonType.OK) {
            try {
                container.followUpService.logOutreach(f.id(), channel.getText(), summary.getText(), resp.getText());
                reload();
            } catch (ValidationException | PermissionDeniedException ex) {
                UiComponents.showError("Unable to log outreach", ex.getMessage());
            }
        }
    }

    private void showConfirmDialog(FollowUpTask f) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Confirm Follow-up");
        dialog.setHeaderText("Enter confirmation details for: " + f.title());
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        VBox box = new VBox(8);
        box.setPadding(new Insets(16));
        TextArea details = new TextArea("Confirmed demo time with clinic scheduling desk (fictional).");
        details.setPrefRowCount(3);
        box.getChildren().addAll(UiComponents.fieldLabel("Confirmation details *"), details);
        dialog.getDialogPane().setContent(box);

        Optional<ButtonType> res = dialog.showAndWait();
        if (res.isPresent() && res.get() == ButtonType.OK) {
            try {
                container.followUpService.confirm(f.id(), details.getText());
                reload();
            } catch (ValidationException | PermissionDeniedException ex) {
                UiComponents.showError("Unable to confirm", ex.getMessage());
            }
        }
    }

    private void showReassignDialog(FollowUpTask f) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Reassign Owner");
        dialog.setHeaderText("Reassign: " + f.title());
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(16));
        TextField owner = new TextField(f.ownerName());
        ComboBox<Role> role = new ComboBox<>();
        role.getItems().setAll(Role.values());
        role.setValue(f.ownerRole());
        grid.addRow(0, UiComponents.fieldLabel("New owner name *"), owner);
        grid.addRow(1, UiComponents.fieldLabel("Owner role"), role);
        dialog.getDialogPane().setContent(grid);

        Optional<ButtonType> res = dialog.showAndWait();
        if (res.isPresent() && res.get() == ButtonType.OK) {
            try {
                container.followUpService.reassignOwner(f.id(), owner.getText(), role.getValue());
                reload();
            } catch (ValidationException | PermissionDeniedException ex) {
                UiComponents.showError("Unable to reassign", ex.getMessage());
            }
        }
    }
}
