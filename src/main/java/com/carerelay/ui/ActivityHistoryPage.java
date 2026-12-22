package com.carerelay.ui;

import com.carerelay.AppContainer;
import com.carerelay.model.AuditEvent;
import com.carerelay.model.Person;
import com.carerelay.util.DateTimeUtil;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.text.FontWeight;
import javafx.stage.FileChooser;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class ActivityHistoryPage implements MainShell.CareRelayPage {
    private final AppContainer container;
    private final MainShell shell;
    private final VBox root = new VBox(14);
    private final ComboBox<String> personFilter = new ComboBox<>();
    private final ComboBox<String> typeFilter = new ComboBox<>();
    private final DatePicker fromDate = new DatePicker();
    private final DatePicker toDate = new DatePicker();
    private final TextField searchField = new TextField();
    private final VBox timelineBox = new VBox(10);
    private final VBox detailBox = new VBox(10);
    private final Map<String, String> personLabelToId = new LinkedHashMap<>();
    private List<AuditEvent> currentEvents = List.of();
    private String selectedEventId;
    private boolean updatingFilters = false;

    public ActivityHistoryPage(AppContainer container, MainShell shell) {
        this.container = container;
        this.shell = shell;
        root.setPadding(new Insets(24, 28, 24, 28));
        root.setStyle("-fx-background-color: " + Theme.IVORY_BG + ";");

        Button exportBtn = new Button("Export CSV (Fictional)");
        Theme.stylePrimaryButton(exportBtn);
        exportBtn.setOnAction(e -> exportFilteredCsv());

        root.getChildren().add(UiComponents.pageHeader(
                "Activity history",
                "Read-only, chronological audit trail for care plans, acknowledgements, handoffs, follow-ups, and permissions.",
                exportBtn
        ));

        // Filter bar (wraps cleanly at narrower laptop widths)
        FlowPane filters = new FlowPane(10, 8);
        filters.setAlignment(Pos.CENTER_LEFT);
        filters.setPadding(new Insets(10, 14, 10, 14));
        filters.setStyle(Theme.warmCardStyle());

        personFilter.setStyle(Theme.inputStyle());
        personFilter.setPrefWidth(155);
        personFilter.setOnAction(e -> {
            if (!updatingFilters) reload();
        });

        typeFilter.getItems().setAll(
                "ALL",
                "CARE_PLAN_VERSION_CREATED",
                "CARE_PLAN_ACKNOWLEDGED",
                "HANDOFF_CREATED",
                "HANDOFF_STATUS_CHANGED",
                "HANDOFF_COMMENT_ADDED",
                "FOLLOW_UP_CREATED",
                "FOLLOW_UP_OUTREACH_LOGGED",
                "FOLLOW_UP_STATUS_CHANGED",
                "FOLLOW_UP_UPDATED",
                "PERMISSION_CHANGED",
                "PERSON_CREATED",
                "PERSON_UPDATED",
                "CARE_CIRCLE_UPDATED"
        );
        typeFilter.setValue("ALL");
        typeFilter.setStyle(Theme.inputStyle());
        typeFilter.setPrefWidth(185);
        typeFilter.setOnAction(e -> reload());

        fromDate.setPromptText("From date");
        fromDate.setPrefWidth(125);
        fromDate.setOnAction(e -> reload());
        toDate.setPromptText("To date");
        toDate.setPrefWidth(125);
        toDate.setOnAction(e -> reload());

        searchField.setPromptText("Search activity...");
        searchField.setStyle(Theme.inputStyle());
        searchField.setPrefWidth(180);
        searchField.textProperty().addListener((o, a, b) -> reload());

        Button clearBtn = new Button("Clear");
        Theme.styleSubtleButton(clearBtn);
        clearBtn.setOnAction(e -> {
            personFilter.setValue("All people");
            typeFilter.setValue("ALL");
            fromDate.setValue(null);
            toDate.setValue(null);
            searchField.clear();
            reload();
        });

        filters.getChildren().addAll(personFilter, typeFilter, fromDate, toDate, searchField, clearBtn);
        root.getChildren().add(filters);

        HBox split = new HBox(16);
        VBox.setVgrow(split, Priority.ALWAYS);

        ScrollPane tScroll = new ScrollPane(timelineBox);
        tScroll.setFitToWidth(true);
        Theme.setScrollTransparent(tScroll);
        HBox.setHgrow(tScroll, Priority.ALWAYS);

        VBox detailCard = new VBox(detailBox);
        detailCard.setMinWidth(0);
        detailCard.setPrefWidth(330);
        detailCard.setPadding(new Insets(18));
        detailCard.setStyle(Theme.cardStyle());
        ScrollPane dScroll = new ScrollPane(detailCard);
        dScroll.setFitToWidth(true);
        dScroll.setMinWidth(305);
        dScroll.setPrefWidth(335);
        dScroll.setStyle("-fx-background-color: transparent; -fx-background: transparent; -fx-border-color: transparent;");

        split.getChildren().addAll(tScroll, dScroll);
        root.getChildren().add(split);
    }

    @Override
    public Node getView() {
        return root;
    }

    @Override
    public void onShow(String contextRecordId) {
        updatingFilters = true;
        try {
            personLabelToId.clear();
            personFilter.getItems().clear();
            personFilter.getItems().add("All people");
            String selectedLabel = "All people";
            for (Person p : container.personService.listAll()) {
                personLabelToId.put(p.fullName(), p.id());
                personFilter.getItems().add(p.fullName());
                if (p.id().equals(contextRecordId)) {
                    selectedLabel = p.fullName();
                }
            }
            personFilter.setValue(selectedLabel);
        } finally {
            updatingFilters = false;
        }
        reload();
    }

    private void reload() {
        timelineBox.getChildren().clear();
        detailBox.getChildren().clear();

        String pId = personLabelToId.get(personFilter.getValue());
        String type = typeFilter.getValue();
        LocalDate from = fromDate.getValue();
        LocalDate to = toDate.getValue();

        if (fromDate.getValue() != null && toDate.getValue() != null && fromDate.getValue().isAfter(toDate.getValue())) {
            currentEvents = List.of(); selectedEventId = null;
            timelineBox.getChildren().setAll(UiComponents.noticeBanner("From date must not be after To date.", true));
            detailBox.getChildren().clear(); return;
        }
        currentEvents = container.auditService.query(pId, type, from, to, searchField.getText());
        if (currentEvents.isEmpty()) {
            timelineBox.getChildren().add(UiComponents.emptyState(
                    "No audit events match",
                    "Perform actions in CareRelay or adjust the filter criteria above.",
                    null, null
            ));
            detailBox.getChildren().add(UiComponents.readableLabel("Select an event to inspect immutable metadata."));
            return;
        }

        if (selectedEventId == null || currentEvents.stream().noneMatch(e -> e.id().equals(selectedEventId))) {
            selectedEventId = currentEvents.get(0).id();
        }

        Map<String, List<AuditEvent>> grouped = currentEvents.stream()
                .collect(Collectors.groupingBy(
                        e -> DateTimeUtil.formatDisplayDate(e.createdAt()),
                        LinkedHashMap::new,
                        Collectors.toList()
                ));

        for (Map.Entry<String, List<AuditEvent>> group : grouped.entrySet()) {
            Label dayPill = Theme.pill(group.getKey(), Theme.SAGE_BG, Theme.SAGE_TEXT, Theme.SAGE_BORDER);
            timelineBox.getChildren().add(dayPill);

            for (AuditEvent ev : group.getValue()) {
                boolean selected = ev.id().equals(selectedEventId);
                VBox card = new VBox(4);
                card.setPadding(new Insets(12, 14, 12, 14));
                card.setStyle(selected ? Theme.selectedCardStyle() : Theme.cardStyle() + "-fx-cursor: hand;");
                UiComponents.activateCard(card, () -> {
                    selectedEventId = ev.id();
                    reload();
                });

                HBox top = new HBox(8);
                top.setAlignment(Pos.CENTER_LEFT);
                Label act = UiComponents.readableLabel(ev.action());
                act.setFont(Theme.sans(13.5, FontWeight.BOLD));
                act.setStyle("-fx-text-fill: " + Theme.PLUM_TEXT + ";");
                Region sp = new Region();
                HBox.setHgrow(sp, Priority.ALWAYS);
                Label time = UiComponents.readableLabel(DateTimeUtil.formatDisplayTime(ev.createdAt()));
                time.setFont(Theme.sans(11.5, FontWeight.MEDIUM));
                time.setStyle("-fx-text-fill: " + Theme.TEXT_MUTED + ";");
                top.getChildren().addAll(act, sp, time);

                Label sum = UiComponents.readableLabel(ev.summary());
                sum.setFont(Theme.sans(12.5, FontWeight.NORMAL));
                sum.setStyle("-fx-text-fill: " + Theme.TEXT_PRIMARY + ";");
                sum.setWrapText(true);

                Label meta = UiComponents.readableLabel(ev.personName() + "  ·  " + ev.actorName() + " (" + ev.actorRole().getDisplayName() + ")");
                meta.setFont(Theme.sans(11.5, FontWeight.NORMAL));
                meta.setStyle("-fx-text-fill: " + Theme.TEXT_MUTED + ";");

                card.getChildren().addAll(top, sum, meta);
                timelineBox.getChildren().add(card);
            }
        }

        currentEvents.stream()
                .filter(e -> e.id().equals(selectedEventId))
                .findFirst()
                .ifPresent(this::renderInspector);
    }

    private void renderInspector(AuditEvent ev) {
        Label h = UiComponents.readableLabel(ev.action());
        h.setFont(Theme.serif(19, FontWeight.BOLD));
        h.setStyle("-fx-text-fill: " + Theme.PLUM_TEXT + ";");
        h.setWrapText(true);

        Label sub = UiComponents.readableLabel("Event details for " + ev.personName());
        sub.setFont(Theme.sans(12, FontWeight.NORMAL));
        sub.setStyle("-fx-text-fill: " + Theme.TEXT_SECONDARY + ";");

        VBox refs = new VBox(6);
        refs.setPadding(new Insets(12));
        refs.setStyle(Theme.warmCardStyle());
        refs.getChildren().addAll(
                metaRow("Event ID", ev.id()),
                metaRow("Event type", ev.eventType()),
                metaRow("Timestamp", DateTimeUtil.formatDisplayDateTime(ev.createdAt())),
                metaRow("Actor", ev.actorName()),
                metaRow("Role", ev.actorRole().getDisplayName()),
                metaRow("Source record", ev.sourceRecordType() + " · " + ev.sourceRecordId()),
                metaRow("Before ref", ev.beforeRef().isEmpty() ? "—" : ev.beforeRef()),
                metaRow("After ref", ev.afterRef().isEmpty() ? "—" : ev.afterRef()),
                metaRow("Source system", ev.sourceSystem()),
                metaRow("Immutability", "Read-only audit record (non-editable)")
        );

        Label summary = UiComponents.readableLabel(ev.summary());
        summary.setFont(Theme.sans(12.5, FontWeight.NORMAL));
        summary.setStyle("-fx-text-fill: " + Theme.TEXT_PRIMARY + ";");
        summary.setWrapText(true);

        detailBox.getChildren().addAll(
                h, sub,
                Theme.pill("IMMUTABLE · READ-ONLY", Theme.SAGE_BG, Theme.SAGE_TEXT, Theme.SAGE_BORDER),
                refs,
                UiComponents.fieldLabel("Summary"),
                summary
        );
    }

    private VBox metaRow(String label, String value) {
        VBox box = new VBox(1);
        Label l = UiComponents.fieldLabel(label);
        Label v = UiComponents.readableLabel(value);
        v.setFont(Theme.sans(12, FontWeight.MEDIUM));
        v.setStyle("-fx-text-fill: " + Theme.TEXT_PRIMARY + ";");
        v.setWrapText(true);
        box.getChildren().addAll(l, v);
        return box;
    }

    private void exportFilteredCsv() {
        FileChooser fc = new FileChooser();
        fc.setTitle("Export Filtered Fictional Coordination History");
        fc.setInitialFileName("carerelay-fictional-audit-export.csv");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV Files", "*.csv"));
        File file = fc.showSaveDialog(root.getScene().getWindow());
        if (file == null) {
            return;
        }
        try {
            container.auditService.exportCsv(file.toPath(), currentEvents);
            UiComponents.showInfo("Export complete",
                    "Exported " + currentEvents.size() + " fictional audit record(s) to:\n" + file.getAbsolutePath());
        } catch (IOException ex) {
            UiComponents.showError("Export failed", "Unable to write CSV file: " + ex.getMessage());
        }
    }
}
