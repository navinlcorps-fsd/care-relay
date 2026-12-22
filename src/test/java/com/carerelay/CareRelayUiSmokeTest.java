package com.carerelay;

import com.carerelay.model.*;
import com.carerelay.ui.MainShell;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

class CareRelayUiSmokeTest {
    @TempDir Path tempDir;
    private static final List<String> PAGES = List.of("OVERVIEW", "PEOPLE", "CARE_PLANS", "HANDOFFS", "FOLLOW_UPS", "ACTIVITY", "PERMISSIONS");
    private AppContainer app;
    private MainShell shell;
    private Stage stage;

    private static void fx(Runnable action) throws Exception {
        var done = new CompletableFuture<Void>();
        Platform.runLater(() -> { try { action.run(); done.complete(null); } catch (Throwable ex) { done.completeExceptionally(ex); } });
        done.get(20, TimeUnit.SECONDS);
    }
    private static void pulse() throws Exception {
        var done = new CompletableFuture<Void>();
        Platform.runLater(() -> {
            var pause = new PauseTransition(Duration.millis(80));
            pause.setOnFinished(e -> done.complete(null)); pause.play();
        });
        done.get(10, TimeUnit.SECONDS);
    }
    @Test void allSevenPagesRenderOnARealStageAndClearRevokedDetails() throws Exception {
        var ready = new CountDownLatch(1);
        try { Platform.startup(ready::countDown); assertTrue(ready.await(10, TimeUnit.SECONDS)); }
        catch (IllegalStateException alreadyStarted) { /* toolkit shared by UI tests */ }
        fx(() -> {
            Platform.setImplicitExit(false);
            app = new AppContainer(tempDir.resolve("ui.db")); shell = new MainShell(app);
            stage = new Stage(); stage.setTitle("CareRelay UI verification - fictional records");
            stage.setScene(new Scene(shell.getRoot(), 1280, 800)); stage.show();
        });
        try {
            checkPages("empty");
            fx(() -> app.demoDataService.loadDemoData());
            checkPages("demo");
            for (Role role : Role.values()) {
                fx(() -> app.session.switchRole(role));
                for (String page : PAGES) fx(() -> {
                    shell.navigateTo(page, null); shell.getRoot().applyCss(); shell.getRoot().layout();
                    assertFalse(labels(shell.getRoot()).isBlank());
                });
            }
            fx(() -> {
                app.session.switchRole(Role.CARE_COORDINATOR);
                app.authorizationService.updateRule("PER-DEMO-01", Role.PATIENT, RecordType.PERSON_PROFILE, false, false, false, false);
                shell.navigateTo("PEOPLE", "PER-DEMO-01");
                app.session.switchRole(Role.PATIENT);
                shell.getRoot().applyCss(); shell.getRoot().layout();
                assertFalse(labels(shell.getRoot()).contains("Evelyn Carter"));
                var overview = button(shell.getRoot(), "Overview"); assertNotNull(overview); overview.fire();
                assertTrue(labels(shell.getRoot()).contains("Care overview"));
                shell.navigateTo("PERMISSIONS", null); shell.getRoot().applyCss(); shell.getRoot().layout();
                assertTrue(button(shell.getRoot(), "Clear fictional profiles").isDisabled());
                app.session.switchRole(Role.CARE_COORDINATOR);
                var cancelled = app.followUpService.createFollowUp("PER-DEMO-01", "UI reopen demo", "Demo clinic", "", "Demo owner", Role.CARE_COORDINATOR, java.time.LocalDate.now(), "Phone");
                app.followUpService.cancel(cancelled.id(), "Fictional cancellation");
                shell.navigateTo("FOLLOW_UPS", cancelled.id()); shell.getRoot().applyCss(); shell.getRoot().layout();
                var reopen = button(shell.getRoot(), "Reopen follow-up"); assertNotNull(reopen); assertFalse(reopen.isDisabled());
                reopen.fire();
                assertEquals(FollowUpStatus.NEEDS_SCHEDULING, app.followUpService.findById(cancelled.id()).orElseThrow().status());
                var upcoming = button(shell.getRoot(), "Upcoming list"); assertNotNull(upcoming); upcoming.fire();
                shell.getRoot().applyCss(); shell.getRoot().layout();
                assertFalse(labels(shell.getRoot()).contains("Share printed summary after visit"), "Completed work must be excluded from Upcoming list");
                var keyboardCard = keyboardCard(shell.getRoot()); assertNotNull(keyboardCard);
                assertTrue(keyboardCard.isFocusTraversable());
                keyboardCard.fireEvent(new javafx.scene.input.KeyEvent(javafx.scene.input.KeyEvent.KEY_PRESSED,
                        "", "", javafx.scene.input.KeyCode.ENTER, false, false, false, false));
            });
        } finally { fx(() -> stage.close()); }
    }
    private void checkPages(String state) throws Exception {
        for (int[] size : List.of(new int[]{1280,800}, new int[]{1024,680})) {
            fx(() -> { stage.setWidth(size[0]); stage.setHeight(size[1]); });
            pulse();
            for (String page : PAGES) {
                fx(() -> shell.navigateTo(page, null)); pulse();
                fx(() -> {
                    shell.getRoot().applyCss(); shell.getRoot().layout();
                    assertTrue(stage.isShowing());
                    assertTrue(stage.getScene().getWidth() <= size[0]);
                    assertEquals(stage.getScene().getWidth(), shell.getRoot().getWidth(), 1, "Root must fit actual scene width");
                    String output = System.getProperty("carerelay.ui.snapshots");
                    if (output != null) saveSnapshot(Path.of(output), state + "-" + page + "-" + size[0]);
                });
            }
        }
    }
    private void saveSnapshot(Path directory, String name) {
        try {
            java.nio.file.Files.createDirectories(directory);
            var image = shell.getRoot().snapshot(null, null);
            var buffer = new java.awt.image.BufferedImage((int)image.getWidth(), (int)image.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
            var pixels = image.getPixelReader();
            for (int y=0; y<buffer.getHeight(); y++) for (int x=0; x<buffer.getWidth(); x++) buffer.setRGB(x,y,pixels.getArgb(x,y));
            javax.imageio.ImageIO.write(buffer,"png",directory.resolve(name+".png").toFile());
        } catch (java.io.IOException ex) { throw new RuntimeException(ex); }
    }
    private static String labels(Node node) {
        var text = new StringBuilder();
        if (node instanceof Label label) text.append(label.getText()).append('\n');
        if (node instanceof Parent parent) for (var child : parent.getChildrenUnmodifiable()) text.append(labels(child));
        return text.toString();
    }
    private static Button button(Node node, String name) {
        if (node instanceof Button b && name.equals(b.getText())) return b;
        if (node instanceof Parent p) for (var child : p.getChildrenUnmodifiable()) { var b = button(child,name); if (b != null) return b; }
        return null;
    }
    private static Node keyboardCard(Node node) {
        if (!(node instanceof Button) && node.getAccessibleRole() == AccessibleRole.BUTTON && node.getOnKeyPressed() != null) return node;
        if (node instanceof Parent parent) for (var child : parent.getChildrenUnmodifiable()) {
            var found = keyboardCard(child); if (found != null) return found;
        }
        return null;
    }
}
