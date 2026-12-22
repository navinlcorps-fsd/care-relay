package com.carerelay.ui;

import com.carerelay.AppContainer;
import com.carerelay.model.HandoffComment;
import com.carerelay.model.HandoffStatus;
import com.carerelay.model.MedicationHandoff;
import com.carerelay.model.Person;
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

public class MedicationHandoffsPage implements MainShell.CareRelayPage {
    private final AppContainer container;
    private final MainShell shell;
    private final VBox root = new VBox(14);
    private final ComboBox<String> statusFilter = new ComboBox<>();
    private final VBox listPane = new VBox(8);
    private final VBox detailPane = new VBox(14);
    private String selectedHandoffId;

    public MedicationHandoffsPage(AppContainer container, MainShell shell) {
        this.container = container;
        this.shell = shell;
        root.setPadding(new Insets(24, 28, 24, 28));
        root.setStyle("-fx-background-color: " + Theme.IVORY_BG + ";");

        Button addBtn = new Button("+ Record Handoff");
        Theme.stylePrimaryButton(addBtn);
        addBtn.setOnAction(e -> showNewHandoffDialog());

        root.getChildren().add(UiComponents.pageHeader(
                "Medication handoffs",
                "Keep clinician-supplied updates and home acknowledgements in sync verbatim.",
                addBtn
        ));

        root.getChildren().add(UiComponents.noticeBanner(
                "Demo records only — fictional medication labels and text. CareRelay never calculates, suggests, or alters doses. Confirm unclear instructions with the clinician.",
                true
        ));

        statusFilter.getItems().add("All statuses");
        for (HandoffStatus s : HandoffStatus.values()) {
            statusFilter.getItems().add(s.getDisplayName());
        }
        statusFilter.setValue("All statuses");
        statusFilter.setStyle(Theme.inputStyle());
        statusFilter.setOnAction(e -> reloadListAndDetail());

        HBox split = new HBox(16);
        VBox.setVgrow(split, Priority.ALWAYS);

        VBox left = new VBox(10);
        left.setMinWidth(290);
        left.setPrefWidth(315);
        left.setPadding(new Insets(16));
        left.setStyle(Theme.cardStyle());

        VBox leftHeader = new VBox(8);
        leftHeader.setAlignment(Pos.CENTER_LEFT);
        Label lt = UiComponents.sectionTitle("Handoffs");
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        leftHeader.getChildren().addAll(lt, statusFilter);
        statusFilter.setMaxWidth(Double.MAX_VALUE);

        ScrollPane lScroll = new ScrollPane(listPane);
        lScroll.setFitToWidth(true);
        lScroll.setStyle("-fx-background-color: transparent; -fx-background: transparent; -fx-border-color: transparent;");
        VBox.setVgrow(lScroll, Priority.ALWAYS);
        left.getChildren().addAll(leftHeader, lScroll);

        ScrollPane dScroll = new ScrollPane(detailPane);
        dScroll.setFitToWidth(true);
        Theme.setScrollTransparent(dScroll);
        HBox.setHgrow(dScroll, Priority.ALWAYS);

        split.getChildren().addAll(left, dScroll);
        root.getChildren().add(split);
    }

    @Override
    public Node getView() {
        return root;
    }

    @Override
    public void onShow(String contextRecordId) {
        if (contextRecordId != null && !contextRecordId.isBlank()) {
            selectedHandoffId = contextRecordId;
            statusFilter.setValue("All statuses");
        }
        reloadListAndDetail();
    }

    private void reloadListAndDetail() {
        listPane.getChildren().clear();
        detailPane.getChildren().clear();

        Map<String, String> names = container.overviewService.personNameMap();
        List<MedicationHandoff> all = container.handoffService.listAll();
        String filterVal = statusFilter.getValue();
        List<MedicationHandoff> filtered = all.stream()
                .filter(h -> filterVal == null || "All statuses".equals(filterVal) || h.status().getDisplayName().equals(filterVal))
                .toList();

        if (filtered.isEmpty()) {
            Label empty = UiComponents.readableLabel("No handoffs match this filter.");
            empty.setStyle("-fx-text-fill: " + Theme.TEXT_MUTED + ";");
            listPane.getChildren().add(empty);
            detailPane.getChildren().add(UiComponents.emptyState(
                    "No medication handoffs found",
                    "Record a fictional clinician-supplied handoff to track review, clarification, acknowledgement, and sharing with home.",
                    "+ Record Handoff",
                    this::showNewHandoffDialog
            ));
            return;
        }

        if (selectedHandoffId == null || filtered.stream().noneMatch(h -> h.id().equals(selectedHandoffId))) {
            selectedHandoffId = filtered.get(0).id();
        }

        MedicationHandoff selected = filtered.get(0);
        for (MedicationHandoff h : filtered) {
            boolean isCurrent = h.id().equals(selectedHandoffId);
            if (isCurrent) selected = h;

            VBox item = new VBox(5);
            item.setPadding(new Insets(11, 12, 11, 12));
            item.setStyle(isCurrent ? Theme.selectedCardStyle()
                    : "-fx-background-color: transparent; -fx-background-radius: 10; -fx-border-color: " + Theme.BORDER + "; -fx-border-radius: 10; -fx-cursor: hand;");
            UiComponents.activateCard(item, () -> {
                selectedHandoffId = h.id();
                reloadListAndDetail();
            });

            HBox top = new HBox(8);
            top.setAlignment(Pos.CENTER_LEFT);
            Label pName = UiComponents.readableLabel(names.getOrDefault(h.personId(), "Demo Person"));
            pName.setFont(Theme.sans(13.5, FontWeight.BOLD));
            pName.setStyle("-fx-text-fill: " + Theme.TEXT_PRIMARY + ";");
            Region sp = new Region();
            HBox.setHgrow(sp, Priority.ALWAYS);
            Label dt = UiComponents.readableLabel(DateTimeUtil.formatDisplayDate(h.receivedAt()));
            dt.setFont(Theme.sans(11, FontWeight.NORMAL));
            dt.setStyle("-fx-text-fill: " + Theme.TEXT_MUTED + ";");
            top.getChildren().addAll(pName, sp, dt);

            Label src = UiComponents.readableLabel(h.medicationLabel() + " · " + h.source());
            src.setFont(Theme.sans(12, FontWeight.NORMAL));
            src.setStyle("-fx-text-fill: " + Theme.TEXT_SECONDARY + ";");
            src.setWrapText(true);

            item.getChildren().addAll(top, src, Theme.handoffStatusPill(h.status()));
            listPane.getChildren().add(item);
        }

        renderDetail(selected, names.getOrDefault(selected.personId(), "Demo Person"));
    }

    private void renderDetail(MedicationHandoff h, String personName) {
        VBox card = new VBox(16);
        card.setPadding(new Insets(20));
        card.setStyle(Theme.cardStyle());

        VBox top = new VBox(8);
        top.setAlignment(Pos.CENTER_LEFT);
        VBox headText = new VBox(2);
        Label t = UiComponents.readableLabel(h.medicationLabel());
        t.setFont(Theme.serif(22, FontWeight.BOLD));
        t.setStyle("-fx-text-fill: " + Theme.PLUM_TEXT + ";");
        Label sub = UiComponents.readableLabel(personName + "  ·  Source: " + h.source() + "  ·  Received: " + DateTimeUtil.formatDisplayDateTime(h.receivedAt()));
        sub.setFont(Theme.sans(12.5, FontWeight.NORMAL));
        sub.setStyle("-fx-text-fill: " + Theme.TEXT_SECONDARY + ";");
        headText.getChildren().addAll(t, sub);
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        top.getChildren().addAll(headText, Theme.handoffStatusPill(h.status()));
        card.getChildren().add(top);

        // Summary table
        VBox summaryBox = new VBox(6);
        summaryBox.setPadding(new Insets(12));
        summaryBox.setStyle(Theme.warmCardStyle());
        summaryBox.getChildren().addAll(
                summaryRow("Medication label (fictional)", h.medicationLabel()),
                summaryRow("Effective date", h.effectiveDate()),
                summaryRow("Supplied by", h.source()),
                summaryRow("Acknowledged", h.acknowledgedBy() == null ? "Pending" : h.acknowledgedBy() + " · " + DateTimeUtil.formatDisplayDateTime(h.acknowledgedAt())),
                summaryRow("Shared with home", h.sharedWithHomeBy() == null ? "Not yet shared" : h.sharedWithHomeBy() + " · " + DateTimeUtil.formatDisplayDateTime(h.sharedWithHomeAt()))
        );
        card.getChildren().add(summaryBox);

        // Verbatim prior -> updated comparison
        Label verbatimTitle = UiComponents.readableLabel("Transcribed instruction — confirm with clinician if unclear");
        verbatimTitle.setFont(Theme.sans(13.5, FontWeight.BOLD));
        verbatimTitle.setStyle("-fx-text-fill: " + Theme.PLUM_TEXT + ";");

        VBox compare = new VBox(10);
        compare.setAlignment(Pos.CENTER_LEFT);
        VBox priorBox = instructionBox("Previous instruction (verbatim)", h.priorInstruction(), Theme.SURFACE_WARM, Theme.BORDER);
        Label arrow = UiComponents.readableLabel("→");
        arrow.setFont(Theme.sans(22, FontWeight.BOLD));
        arrow.setStyle("-fx-text-fill: " + Theme.TEXT_MUTED + ";");
        VBox updatedBox = instructionBox("Updated instruction from clinic (verbatim)", h.updatedInstruction(), Theme.SAGE_BG, Theme.SAGE_BORDER);
        HBox.setHgrow(priorBox, Priority.ALWAYS);
        HBox.setHgrow(updatedBox, Priority.ALWAYS);
        compare.getChildren().addAll(priorBox, updatedBox);
        card.getChildren().addAll(verbatimTitle, compare);

        if (h.clarificationNote() != null && !h.clarificationNote().isBlank()) {
            card.getChildren().add(UiComponents.noticeBanner("Latest clarification request: " + h.clarificationNote(), true));
        }

        // Action buttons (wrap cleanly on narrower laptop screens)
        FlowPane actionRow = new FlowPane(10, 8);
        actionRow.setAlignment(Pos.CENTER_LEFT);

        Button ackBtn = new Button("Acknowledge receipt");
        Theme.stylePrimaryButton(ackBtn);
        ackBtn.setDisable(!h.status().canTransitionTo(HandoffStatus.ACKNOWLEDGED));
        if (ackBtn.isDisabled()) {
            ackBtn.setTooltip(new Tooltip("Cannot acknowledge from status '" + h.status().getDisplayName() + "'."));
        }
        ackBtn.setOnAction(e -> promptTransition(h, HandoffStatus.ACKNOWLEDGED, "Acknowledge Receipt",
                "Optional note confirming receipt of the transcribed clinic update:"));

        Button clarBtn = new Button("Request clarification");
        Theme.styleSecondaryButton(clarBtn);
        clarBtn.setDisable(!h.status().canTransitionTo(HandoffStatus.CLARIFICATION_REQUESTED));
        if (clarBtn.isDisabled()) {
            clarBtn.setTooltip(new Tooltip("Clarification can only be requested before receipt is acknowledged."));
        }
        clarBtn.setOnAction(e -> promptTransition(h, HandoffStatus.CLARIFICATION_REQUESTED, "Request Clarification",
                "Describe what should be confirmed with the clinician (required):"));

        Button shareBtn = new Button("Mark shared with home");
        Theme.styleSecondaryButton(shareBtn);
        shareBtn.setDisable(!h.status().canTransitionTo(HandoffStatus.SHARED_WITH_HOME));
        if (shareBtn.isDisabled()) {
            shareBtn.setTooltip(new Tooltip("Acknowledge receipt first before marking this handoff shared with home."));
        }
        shareBtn.setOnAction(e -> promptTransition(h, HandoffStatus.SHARED_WITH_HOME, "Mark Shared With Home",
                "Optional coordination note on how the update was shared:"));

        Button reviewBtn = new Button("Needs review");
        Theme.styleSubtleButton(reviewBtn);
        reviewBtn.setDisable(!h.status().canTransitionTo(HandoffStatus.NEEDS_REVIEW));
        if (reviewBtn.isDisabled()) {
            reviewBtn.setTooltip(new Tooltip("Only Received or Clarification Requested handoffs can return to Needs Review."));
        }
        reviewBtn.setOnAction(e -> {
            try {
                container.handoffService.markNeedsReview(h.id(), "Returned to Needs Review queue.");
                reloadListAndDetail();
            } catch (ValidationException | PermissionDeniedException ex) {
                UiComponents.showError("Unable to update status", ex.getMessage());
            }
        });

        UiComponents.restrictAction(ackBtn, container, h.personId(), com.carerelay.model.RecordType.MEDICATION_HANDOFF, com.carerelay.service.AuthorizationService.Action.ACKNOWLEDGE);
        UiComponents.restrictAction(clarBtn, container, h.personId(), com.carerelay.model.RecordType.MEDICATION_HANDOFF, com.carerelay.service.AuthorizationService.Action.ACKNOWLEDGE);
        UiComponents.restrictAction(shareBtn, container, h.personId(), com.carerelay.model.RecordType.MEDICATION_HANDOFF, com.carerelay.service.AuthorizationService.Action.COORDINATE);
        UiComponents.restrictAction(reviewBtn, container, h.personId(), com.carerelay.model.RecordType.MEDICATION_HANDOFF, com.carerelay.service.AuthorizationService.Action.COORDINATE);
        actionRow.getChildren().addAll(ackBtn, clarBtn, shareBtn, reviewBtn);
        card.getChildren().add(actionRow);

        // Comments section
        VBox commentsCard = new VBox(10);
        commentsCard.setPadding(new Insets(16));
        commentsCard.setStyle(Theme.warmCardStyle());
        List<HandoffComment> comments = container.handoffService.listComments(h.id());
        commentsCard.getChildren().add(UiComponents.sectionTitle("Coordination notes (" + comments.size() + ")"));

        for (HandoffComment c : comments) {
            VBox cb = new VBox(2);
            cb.setPadding(new Insets(8, 10, 8, 10));
            cb.setStyle(Theme.cardStyle());
            Label author = UiComponents.readableLabel(c.authorName() + " (" + c.authorRole().getDisplayName() + ")  ·  " + DateTimeUtil.formatDisplayDateTime(c.createdAt()));
            author.setFont(Theme.sans(11.5, FontWeight.BOLD));
            author.setStyle("-fx-text-fill: " + Theme.PLUM_TEXT + ";");
            Label text = UiComponents.readableLabel(c.commentText());
            text.setFont(Theme.sans(12.5, FontWeight.NORMAL));
            text.setStyle("-fx-text-fill: " + Theme.TEXT_PRIMARY + ";");
            text.setWrapText(true);
            cb.getChildren().addAll(author, text);
            commentsCard.getChildren().add(cb);
        }

        HBox addCommentRow = new HBox(8);
        TextField commentInput = new TextField();
        commentInput.setPromptText("Add a coordination note (no dosing advice)...");
        commentInput.setStyle(Theme.inputStyle());
        HBox.setHgrow(commentInput, Priority.ALWAYS);
        Button sendBtn = new Button("Post note");
        Theme.styleSecondaryButton(sendBtn);
        sendBtn.setOnAction(e -> {
            try {
                container.handoffService.addComment(h.id(), commentInput.getText());
                reloadListAndDetail();
            } catch (ValidationException | PermissionDeniedException ex) {
                UiComponents.showError("Unable to post note", ex.getMessage());
            }
        });
        addCommentRow.getChildren().addAll(commentInput, sendBtn);
        commentsCard.getChildren().add(addCommentRow);

        card.getChildren().add(commentsCard);
        detailPane.getChildren().add(card);
    }

    private HBox summaryRow(String label, String value) {
        Label l = UiComponents.readableLabel(label);
        l.setMinWidth(190);
        l.setFont(Theme.sans(12, FontWeight.SEMI_BOLD));
        l.setStyle("-fx-text-fill: " + Theme.TEXT_MUTED + ";");
        Label v = UiComponents.readableLabel(value);
        v.setFont(Theme.sans(12.5, FontWeight.MEDIUM));
        v.setStyle("-fx-text-fill: " + Theme.TEXT_PRIMARY + ";");
        v.setWrapText(true);
        return new HBox(10, l, v);
    }

    private VBox instructionBox(String title, String content, String bg, String border) {
        VBox box = new VBox(5);
        box.setPadding(new Insets(12));
        box.setStyle("-fx-background-color: " + bg + "; -fx-border-color: " + border + "; -fx-border-radius: 9; -fx-background-radius: 9;");
        Label t = UiComponents.readableLabel(title);
        t.setFont(Theme.sans(11.5, FontWeight.BOLD));
        t.setStyle("-fx-text-fill: " + Theme.TEXT_SECONDARY + ";");
        Label c = UiComponents.readableLabel(content);
        c.setFont(Theme.sans(13.5, FontWeight.SEMI_BOLD));
        c.setStyle("-fx-text-fill: " + Theme.TEXT_PRIMARY + ";");
        c.setWrapText(true);
        box.getChildren().addAll(t, c);
        return box;
    }

    private void promptTransition(MedicationHandoff h, HandoffStatus target, String title, String promptText) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle(title);
        dialog.setHeaderText(h.medicationLabel() + " — " + target.getDisplayName());
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        VBox content = new VBox(8);
        content.setPadding(new Insets(14));
        Label lbl = UiComponents.readableLabel(promptText);
        lbl.setWrapText(true);
        TextArea noteArea = new TextArea();
        noteArea.setPrefRowCount(3);
        content.getChildren().addAll(lbl, noteArea);
        dialog.getDialogPane().setContent(content);
        dialog.getDialogPane().setPrefWidth(460);

        Optional<ButtonType> res = dialog.showAndWait();
        if (res.isPresent() && res.get() == ButtonType.OK) {
            try {
                switch (target) {
                    case ACKNOWLEDGED -> container.handoffService.acknowledgeReceipt(h.id(), noteArea.getText());
                    case CLARIFICATION_REQUESTED -> container.handoffService.requestClarification(h.id(), noteArea.getText());
                    case SHARED_WITH_HOME -> container.handoffService.markSharedWithHome(h.id(), noteArea.getText());
                    default -> {}
                }
                reloadListAndDetail();
            } catch (ValidationException | PermissionDeniedException ex) {
                UiComponents.showError("Unable to update handoff", ex.getMessage());
            }
        }
    }

    private void showNewHandoffDialog() {
        List<Person> people = container.personService.listAll();
        if (people.isEmpty()) {
            UiComponents.showError("No people available", "Load demo data or add a fictional person first.");
            return;
        }
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Record Medication Handoff");
        dialog.setHeaderText("Enter fictional clinician-supplied instruction verbatim (no dose calculations).");
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(16));

        ComboBox<Person> personBox = new ComboBox<>();
        personBox.getItems().setAll(people);
        personBox.setValue(people.get(0));
        TextField label = new TextField();
        label.setPromptText("e.g. Demo Item D (Fictional)");
        TextField source = new TextField("Dr. Park / Riverside Demo Clinic");
        DatePicker effective = new DatePicker(LocalDate.now());
        ComboBox<HandoffStatus> initialStatus = new ComboBox<>();
        initialStatus.getItems().setAll(HandoffStatus.RECEIVED, HandoffStatus.NEEDS_REVIEW);
        initialStatus.setValue(HandoffStatus.NEEDS_REVIEW);
        TextArea prior = new TextArea();
        prior.setPrefRowCount(2);
        prior.setPromptText("Exact prior fictional instruction text");
        TextArea updated = new TextArea();
        updated.setPrefRowCount(2);
        updated.setPromptText("Exact updated fictional instruction text");

        grid.addRow(0, UiComponents.fieldLabel("Person *"), personBox);
        grid.addRow(1, UiComponents.fieldLabel("Fictional label *"), label);
        grid.addRow(2, UiComponents.fieldLabel("Clinician source *"), source);
        grid.addRow(3, UiComponents.fieldLabel("Effective date *"), effective);
        grid.addRow(4, UiComponents.fieldLabel("Initial status"), initialStatus);
        grid.addRow(5, UiComponents.fieldLabel("Prior instruction *"), prior);
        grid.addRow(6, UiComponents.fieldLabel("Updated instruction *"), updated);

        dialog.getDialogPane().setContent(grid);
        dialog.getDialogPane().setPrefWidth(540);
        Optional<ButtonType> res = dialog.showAndWait();
        if (res.isPresent() && res.get() == ButtonType.OK) {
            try {
                MedicationHandoff created = container.handoffService.createHandoff(
                        personBox.getValue().id(),
                        label.getText(),
                        source.getText(),
                        effective.getValue() == null ? "" : effective.getValue().toString(),
                        prior.getText(),
                        updated.getText(),
                        initialStatus.getValue()
                );
                selectedHandoffId = created.id();
                statusFilter.setValue("All statuses");
                reloadListAndDetail();
            } catch (ValidationException | PermissionDeniedException ex) {
                UiComponents.showError("Unable to record handoff", ex.getMessage());
            }
        }
    }
}
