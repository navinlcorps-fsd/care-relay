package com.carerelay.ui;

import com.carerelay.AppContainer;
import com.carerelay.model.ActionItem;
import com.carerelay.model.AuditEvent;
import com.carerelay.model.FollowUpTask;
import com.carerelay.model.OverviewMetrics;
import com.carerelay.util.DateTimeUtil;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.OverrunStyle;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.text.FontWeight;

import java.util.List;
import java.util.Map;

public class CareOverviewPage implements MainShell.CareRelayPage {
    private final AppContainer container;
    private final MainShell shell;
    private final ScrollPane scrollPane = new ScrollPane();
    private final VBox body = new VBox(20);

    public CareOverviewPage(AppContainer container, MainShell shell) {
        this.container = container;
        this.shell = shell;
        body.setPadding(new Insets(24, 28, 28, 28));
        body.setStyle("-fx-background-color: " + Theme.IVORY_BG + ";");
        scrollPane.setContent(body);
        scrollPane.setFitToWidth(true);
        Theme.setScrollTransparent(scrollPane);
    }

    @Override
    public Node getView() {
        return scrollPane;
    }

    @Override
    public void onShow(String contextRecordId) {
        body.getChildren().clear();

        Button quickRefresh = new Button("Refresh");
        Theme.styleSubtleButton(quickRefresh);
        quickRefresh.setOnAction(e -> onShow(null));

        body.getChildren().add(UiComponents.pageHeader(
                "Care overview",
                "Coordinate the next steps between clinic visits and home.",
                quickRefresh
        ));

        if (!container.demoDataService.hasDemoData()) {
            body.getChildren().add(UiComponents.noticeBanner(
                    "CareRelay is a local portfolio demonstration. It stores clinician-provided instructions for coordination only and does not provide clinical advice.",
                    false
            ));
            body.getChildren().add(UiComponents.emptyState(
                    "Welcome to CareRelay",
                    "Your local SQLite workspace is currently empty. You can load completely fictional demo records to explore people, care plans, medication handoffs, follow-ups, and the audit trail — or start by adding your own fictional person in People & Circles.",
                    "Load Fictional Demo Data",
                    () -> {
                        if (!container.authorizationService.isWorkspaceCoordinator()) {
                            UiComponents.showError("Coordinator required", "Switch to Care Coordinator to load fictional demo data.");
                            return;
                        }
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

        OverviewMetrics m = container.overviewService.computeMetrics();
        body.getChildren().add(buildMetricsStrip(m));

        // Needs Attention Queue
        body.getChildren().add(UiComponents.sectionTitle("Needs attention"));
        List<ActionItem> actions = container.overviewService.deriveActionItems(8);
        if (actions.isEmpty()) {
            body.getChildren().add(UiComponents.emptyState(
                    "All caught up",
                    "There are no pending care-plan acknowledgements, handoffs awaiting review, or unconfirmed follow-ups right now.",
                    null, null
            ));
        } else {
            FlowPane cardsRow = new FlowPane(14, 14);
            cardsRow.setPrefWrapLength(Region.USE_COMPUTED_SIZE);
            for (ActionItem item : actions) {
                VBox card = buildActionCard(item);
                card.setPrefWidth(260);
                cardsRow.getChildren().add(card);
            }
            body.getChildren().add(cardsRow);
        }

        // Bottom two columns: Today's Activity & Upcoming Follow-ups
        VBox bottomRow = new VBox(16);
        VBox activityCard = buildRecentActivityCard();
        VBox followUpCard = buildUpcomingFollowUpsCard();
        HBox.setHgrow(activityCard, Priority.ALWAYS);
        HBox.setHgrow(followUpCard, Priority.ALWAYS);
        activityCard.setPrefWidth(360);
        followUpCard.setPrefWidth(460);
        bottomRow.getChildren().addAll(activityCard, followUpCard);
        body.getChildren().add(bottomRow);
    }

    private HBox buildMetricsStrip(OverviewMetrics m) {
        HBox strip = new HBox(0);
        strip.setStyle(Theme.warmCardStyle());
        strip.setPadding(new Insets(16, 20, 16, 20));
        strip.setAlignment(Pos.CENTER_LEFT);

        strip.getChildren().addAll(
                metricCell(String.valueOf(m.followUpsNeedingAction()), "follow-ups needing action",
                        m.overdueFollowUps() > 0 ? m.overdueFollowUps() + " overdue" : "all on track", false),
                verticalDivider(),
                metricCell(String.valueOf(m.handoffsAwaitingReview()), "open medication handoffs",
                        m.pendingAcknowledgements() + " care-plan acknowledgements pending", true),
                verticalDivider(),
                metricCell(String.valueOf(m.upcomingAppointments()), "confirmed follow-ups",
                        m.totalPeople() + " fictional people", false)
        );
        return strip;
    }

    private VBox metricCell(String number, String label, String sub, boolean coralIfPositive) {
        Label num = UiComponents.readableLabel(number);
        num.setFont(Theme.serif(32, FontWeight.BOLD));
        num.setStyle("-fx-text-fill: " + (coralIfPositive && !"0".equals(number) ? Theme.CORAL_TEXT : Theme.PLUM_TEXT) + ";");

        VBox text = new VBox(2);
        Label l = UiComponents.readableLabel(label);
        l.setFont(Theme.sans(13, FontWeight.SEMI_BOLD));
        l.setStyle("-fx-text-fill: " + Theme.TEXT_PRIMARY + ";");
        Label s = UiComponents.readableLabel(sub);
        s.setFont(Theme.sans(11.5, FontWeight.NORMAL));
        s.setStyle("-fx-text-fill: " + Theme.TEXT_MUTED + ";");
        text.getChildren().addAll(l, s);

        VBox cell = new VBox(5, num, text);
        cell.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(cell, Priority.ALWAYS);
        cell.setPadding(new Insets(0, 16, 0, 16));
        return cell;
    }

    private Region verticalDivider() {
        Region div = new Region();
        div.setMinWidth(1);
        div.setMaxWidth(1);
        div.setPrefHeight(42);
        div.setStyle("-fx-background-color: " + Theme.BORDER_STRONG + ";");
        return div;
    }

    private VBox buildActionCard(ActionItem item) {
        boolean urgent = "HIGH".equals(item.urgency()) || "ATTENTION".equals(item.urgency());
        VBox card = new VBox(10);
        card.setPadding(new Insets(16));
        card.setStyle(urgent ? Theme.attentionCardStyle() : Theme.cardStyle());

        HBox top = new HBox(8);
        top.setAlignment(Pos.CENTER_LEFT);
        Label badge = Theme.pill(
                item.category(),
                urgent ? Theme.CORAL_BG : Theme.SAGE_BG,
                urgent ? Theme.CORAL_TEXT : Theme.SAGE_TEXT,
                urgent ? Theme.CORAL_BORDER : Theme.SAGE_BORDER
        );
        top.getChildren().add(badge);

        Label title = UiComponents.readableLabel(item.title());
        title.setFont(Theme.sans(14.5, FontWeight.BOLD));
        title.setStyle("-fx-text-fill: " + Theme.TEXT_PRIMARY + ";");
        title.setWrapText(true);

        Label person = UiComponents.readableLabel(item.personName());
        person.setFont(Theme.sans(12.5, FontWeight.SEMI_BOLD));
        person.setStyle("-fx-text-fill: " + Theme.TEXT_MUTED + ";");

        Label desc = UiComponents.readableLabel(item.description());
        desc.setFont(Theme.sans(12.5, FontWeight.NORMAL));
        desc.setStyle("-fx-text-fill: " + Theme.TEXT_SECONDARY + ";");
        desc.setWrapText(true);

        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);

        Button cta = new Button(item.actionLabel() + "  →");
        cta.setMaxWidth(Double.MAX_VALUE);
        if (urgent) {
            Theme.stylePrimaryButton(cta);
        } else {
            Theme.styleSecondaryButton(cta);
        }
        cta.setOnAction(e -> {
            String target = switch (item.targetPage()) {
                case "CARE_PLANS" -> MainShell.PAGE_CARE_PLANS;
                case "HANDOFFS" -> MainShell.PAGE_HANDOFFS;
                case "FOLLOW_UPS" -> MainShell.PAGE_FOLLOW_UPS;
                default -> MainShell.PAGE_OVERVIEW;
            };
            shell.navigateTo(target, item.targetRecordId());
        });

        card.getChildren().addAll(top, title, person, desc, spacer, cta);
        return card;
    }

    private VBox buildRecentActivityCard() {
        VBox card = new VBox(12);
        card.setPadding(new Insets(18));
        card.setStyle(Theme.cardStyle());

        HBox header = new HBox();
        header.setAlignment(Pos.CENTER_LEFT);
        Label t = UiComponents.sectionTitle("Recent care activity");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Button viewAll = new Button("View history");
        Theme.styleSubtleButton(viewAll);
        viewAll.setOnAction(e -> shell.navigateTo(MainShell.PAGE_ACTIVITY, null));
        header.getChildren().addAll(t, spacer, viewAll);
        card.getChildren().add(header);

        List<AuditEvent> events = container.overviewService.getRecentActivity(5);
        if (events.isEmpty()) {
            Label empty = UiComponents.readableLabel("No activity recorded yet.");
            empty.setFont(Theme.sans(13, FontWeight.NORMAL));
            empty.setStyle("-fx-text-fill: " + Theme.TEXT_MUTED + ";");
            card.getChildren().add(empty);
        } else {
            for (AuditEvent ev : events) {
                HBox row = new HBox(12);
                row.setAlignment(Pos.TOP_LEFT);
                row.setPadding(new Insets(6, 0, 6, 0));
                row.setStyle("-fx-border-color: " + Theme.BORDER + "; -fx-border-width: 0 0 1 0;");

                Label time = UiComponents.readableLabel(DateTimeUtil.formatDisplayTime(ev.createdAt()));
                time.setMinWidth(68);
                time.setFont(Theme.sans(11.5, FontWeight.MEDIUM));
                time.setStyle("-fx-text-fill: " + Theme.TEXT_MUTED + ";");

                VBox info = new VBox(2);
                Label act = UiComponents.readableLabel(ev.action());
                act.setFont(Theme.sans(13, FontWeight.SEMI_BOLD));
                act.setStyle("-fx-text-fill: " + Theme.TEXT_PRIMARY + ";");
                Label detail = UiComponents.readableLabel(ev.personName() + " — " + ev.actorName());
                detail.setFont(Theme.sans(12, FontWeight.NORMAL));
                detail.setStyle("-fx-text-fill: " + Theme.TEXT_SECONDARY + ";");
                detail.setWrapText(true);
                info.getChildren().addAll(act, detail);

                row.getChildren().addAll(time, info);
                card.getChildren().add(row);
            }
        }
        return card;
    }

    private VBox buildUpcomingFollowUpsCard() {
        VBox card = new VBox(12);
        card.setPadding(new Insets(18));
        card.setStyle(Theme.cardStyle());

        HBox header = new HBox();
        header.setAlignment(Pos.CENTER_LEFT);
        Label t = UiComponents.sectionTitle("Upcoming follow-ups");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Button viewAll = new Button("Open board");
        Theme.styleSubtleButton(viewAll);
        viewAll.setOnAction(e -> shell.navigateTo(MainShell.PAGE_FOLLOW_UPS, null));
        header.getChildren().addAll(t, spacer, viewAll);
        card.getChildren().add(header);

        Map<String, String> names = container.overviewService.personNameMap();
        List<FollowUpTask> tasks = container.overviewService.getUpcomingFollowUps(6);
        if (tasks.isEmpty()) {
            Label empty = UiComponents.readableLabel("No open follow-ups scheduled.");
            empty.setFont(Theme.sans(13, FontWeight.NORMAL));
            empty.setStyle("-fx-text-fill: " + Theme.TEXT_MUTED + ";");
            card.getChildren().add(empty);
        } else {
            // Column header
            HBox headRow = new HBox(8);
            headRow.setPadding(new Insets(6, 10, 6, 10));
            headRow.setStyle("-fx-background-color: " + Theme.SAGE_BG + "; -fx-background-radius: 7;");
            headRow.getChildren().addAll(
                    colHeader("Due Date", 86),
                    colHeader("Person", 104),
                    colHeader("Owner", 96),
                    colHeader("Status", 120)
            );
            card.getChildren().add(headRow);

            for (FollowUpTask f : tasks) {
                HBox row = new HBox(8);
                row.setAlignment(Pos.CENTER_LEFT);
                row.setPadding(new Insets(7, 10, 7, 10));
                row.setStyle("-fx-border-color: " + Theme.BORDER + "; -fx-border-width: 0 0 1 0; -fx-cursor: hand;");
                UiComponents.activateCard(row, () -> shell.navigateTo(MainShell.PAGE_FOLLOW_UPS, f.id()));

                Label d = UiComponents.readableLabel(DateTimeUtil.formatDisplayDateDow(f.dueDate()));
                d.setMinWidth(86);
                d.setPrefWidth(86);
                d.setFont(Theme.sans(11.5, FontWeight.MEDIUM));
                d.setStyle("-fx-text-fill: " + Theme.TEXT_PRIMARY + ";");

                Label p = UiComponents.readableLabel(names.getOrDefault(f.personId(), "Demo Person"));
                p.setMinWidth(104);
                p.setPrefWidth(104);
                p.setTextOverrun(OverrunStyle.ELLIPSIS);
                p.setFont(Theme.sans(12, FontWeight.SEMI_BOLD));
                p.setStyle("-fx-text-fill: " + Theme.TEXT_PRIMARY + ";");

                Label o = UiComponents.readableLabel(f.ownerName());
                o.setMinWidth(96);
                o.setPrefWidth(96);
                o.setTextOverrun(OverrunStyle.ELLIPSIS);
                o.setFont(Theme.sans(11.5, FontWeight.NORMAL));
                o.setStyle("-fx-text-fill: " + Theme.TEXT_SECONDARY + ";");

                Label pill = Theme.followUpStatusPill(f.status(), f.isOverdue(DateTimeUtil.today()));
                pill.setTextOverrun(OverrunStyle.ELLIPSIS);
                row.getChildren().addAll(d, p, o, pill);
                card.getChildren().add(row);
            }
        }
        return card;
    }

    private Label colHeader(String text, double width) {
        Label l = UiComponents.readableLabel(text);
        l.setMinWidth(width);
        l.setMaxWidth(width);
        l.setFont(Theme.sans(11.5, FontWeight.BOLD));
        l.setStyle("-fx-text-fill: " + Theme.SAGE_TEXT + ";");
        return l;
    }
}
