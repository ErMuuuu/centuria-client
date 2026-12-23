package dev.freebuff.launcher.ui;

import javafx.application.Platform;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/**
 * Shared game-console widget (Play tab + Modpacks detail): a status line
 * above a scrolling, monospaced log. {@link #appendLine} is safe to call
 * from any thread — non-FX calls hop through {@link Platform#runLater}.
 * The buffer is truncated at ~400k characters so marathon sessions cannot
 * exhaust memory.
 */
public final class ConsolePane extends VBox {

    private static final int MAX_CHARS = 400_000;
    private static final int TRIM_TO = 200_000;

    private static final int MAX_PENDING_CHARS = 400_000;
    private static final int DRAIN_CHARS = 16_384;
    private static final String CLEAR_LOG = new String("");
    private final Object logLock = new Object();
    private final java.util.ArrayDeque<String> pendingLogs = new java.util.ArrayDeque<>();
    private int pendingChars;
    private long trimmedPendingChars;
    private boolean logDrainScheduled;

    private final TextArea console = new TextArea();
    private final Label status = new Label();
    /** Observer of the status line (Play tab's collapsed logs pill). */
    private java.util.function.Consumer<String> statusListener;
    /** Observer of the busy flag (dot state), fired on the FX thread. */
    private java.util.function.Consumer<Boolean> busyListener;
    private boolean busy;
    private Runnable supportAction;
    public void supportAction(Runnable action){supportAction=action;}
    private final javafx.scene.control.ProgressBar progress=new javafx.scene.control.ProgressBar();
    private final Label stage=new Label();
    private final javafx.scene.layout.FlowPane recovery=new javafx.scene.layout.FlowPane(8,8);
    private dev.freebuff.launcher.game.LaunchProgress current;
    private final java.util.concurrent.atomic.AtomicReference<dev.freebuff.launcher.game.LaunchProgress> latest=new java.util.concurrent.atomic.AtomicReference<>();
    private final java.util.concurrent.atomic.AtomicBoolean scheduled=new java.util.concurrent.atomic.AtomicBoolean();

    public ConsolePane() {
        getStyleClass().add("console-pane");
        setSpacing(6);

        this.console.setEditable(false);
        this.console.setWrapText(true);
        this.console.getStyleClass().add("log");
        VBox.setVgrow(this.console, Priority.ALWAYS);
        this.status.getStyleClass().add("console-status");
        this.status.textProperty().addListener((obs,old,value)->{if(statusListener!=null)statusListener.accept(value);});

        progress.setMaxWidth(Double.MAX_VALUE);
        progress.setVisible(false);progress.managedProperty().bind(progress.visibleProperty());
        stage.setWrapText(true);stage.getStyleClass().add("launch-stage");
        stage.managedProperty().bind(stage.textProperty().isNotEmpty());stage.visibleProperty().bind(stage.managedProperty());
        recovery.managedProperty().bind(recovery.visibleProperty());recovery.setVisible(false);
        getChildren().addAll(stage,progress,this.status,recovery,this.console);
        Lang.languageProperty().addListener((obs,old,value)->{if(current!=null)displayProgress(current);});
    }

    public void displayProgress(dev.freebuff.launcher.game.LaunchProgress value) {
        if(!Platform.isFxApplicationThread()){
            latest.set(value);
            if(scheduled.compareAndSet(false,true))Platform.runLater(()->{scheduled.set(false);var last=latest.getAndSet(null);if(last!=null)displayProgress(last);});
            return;
        }
        current=value; progress.setVisible(true);progress.setProgress(value.fraction());
        stage.setText(Lang.tr("ux.stageNumber",value.stage().ordinal()+1,7,Lang.tr(value.key())));
        String detail=value.total()>0?(value.bytes()?Lang.tr("ux.bytes",mb(value.done()),mb(value.total())):Lang.tr("ux.files",value.done(),value.total())):"";
        setStatus(detail.isEmpty()?Lang.tr(value.key()):Lang.tr(value.key())+" · "+detail);
    }
    private static String mb(long bytes){return String.format(Lang.locale(),"%.1f",bytes/1048576.0);}
    public void failure(String key,Runnable retry,Runnable settings,Runnable account) {
        if(!Platform.isFxApplicationThread()){Platform.runLater(()->failure(key,retry,settings,account));return;}
        current=null;progress.setVisible(false);stage.setText("");
        status.textProperty().unbind();Lang.bind(status,key);
        if(statusListener!=null)statusListener.accept(status.getText());
        recovery.getChildren().clear();
        action("ux.retry",retry);action("settings.title",settings);action("accounts.title",account);action("nav.support",supportAction);
        recovery.setVisible(true);
    }
    public void failure(dev.freebuff.launcher.auth.AuthException error,Runnable retry,Runnable settings,Runnable account) {
        if(!Platform.isFxApplicationThread()){Platform.runLater(()->failure(error,retry,settings,account));return;}
        failure(error.messageKey(),retry,settings,account);
        status.textProperty().unbind();
        status.textProperty().bind(Lang.authErrorBinding(error));
        if(statusListener!=null)statusListener.accept(status.getText());
    }
    private void action(String key,Runnable action){if(action==null)return;var button=Lang.button(key);button.getStyleClass().add("action-button");button.setOnAction(e->action.run());recovery.getChildren().add(button);}

    /** Sanitizes on the producer thread; only safe text enters the bounded UI queue. */
    public void appendLine(String line) {
        String safe = dev.freebuff.launcher.auth.SecretRedactor.redact(line)
            .replace("\r\n", "\n").replace('\r', '\n') + "\n";
        synchronized (logLock) {
            if (safe.length() > MAX_PENDING_CHARS) {
                trimmedPendingChars += safe.length() - MAX_PENDING_CHARS;
                safe = safe.substring(safe.length() - MAX_PENDING_CHARS);
            }
            while (pendingChars + safe.length() > MAX_PENDING_CHARS) {
                String removed = pendingLogs.peekFirst();
                if (removed == CLEAR_LOG) {
                    pendingLogs.removeFirst();
                    String dropped = pendingLogs.pollFirst();
                    pendingLogs.addFirst(CLEAR_LOG);
                    if (dropped == null) break;
                    pendingChars -= dropped.length();
                    trimmedPendingChars += dropped.length();
                } else {
                    removed = pendingLogs.removeFirst();
                    pendingChars -= removed.length();
                    trimmedPendingChars += removed.length();
                }
            }
            pendingLogs.addLast(safe);
            pendingChars += safe.length();
            scheduleLogDrain();
        }
    }

    /** Called with logLock held; exactly one drain chain owns the queue. */
    private void scheduleLogDrain() {
        if (!logDrainScheduled) {
            logDrainScheduled = true;
            Platform.runLater(this::drainLogs);
        }
    }

    private void drainLogs() {
        StringBuilder batch;
        boolean clearDisplay = false;
        synchronized (logLock) {
            batch = new StringBuilder(Math.min(DRAIN_CHARS, pendingChars) + 128);
            if (pendingLogs.peekFirst() == CLEAR_LOG) {
                pendingLogs.removeFirst();
                clearDisplay = true;
            }
            if (trimmedPendingChars > 0) {
                batch.append("[launcher] Older pending console output trimmed (")
                    .append(trimmedPendingChars).append(" characters).").append(System.lineSeparator());
                trimmedPendingChars = 0;
            }
            int remaining = DRAIN_CHARS;
            while (remaining > 0 && !pendingLogs.isEmpty()) {
                String text = pendingLogs.peekFirst();
                int take = Math.min(remaining, text.length());
                if (take < text.length() && Character.isHighSurrogate(text.charAt(take - 1))
                        && Character.isLowSurrogate(text.charAt(take))) take--;
                if (take == 0) break;
                batch.append(text, 0, take);
                pendingLogs.removeFirst();
                if (take < text.length()) pendingLogs.addFirst(text.substring(take));
                pendingChars -= take;
                remaining -= take;
            }
        }
        if (clearDisplay) clearDisplay();
        if (!batch.isEmpty()) {
            if (console.getLength() + batch.length() > MAX_CHARS) {
                console.deleteText(0, Math.max(0, console.getLength() - TRIM_TO));
                console.appendText("[launcher] Older displayed console output trimmed.\n");
            }
            console.appendText(batch.toString());
        }
        synchronized (logLock) {
            if (pendingLogs.isEmpty()) logDrainScheduled = false;
            else Platform.runLater(this::drainLogs);
        }
    }

    /** Sets the status line and notifies the listener (thread-safe). */
    public void setStatus(String text) {
        if (!Platform.isFxApplicationThread()) {
            Platform.runLater(() -> this.setStatus(text));
            return;
        }
        this.status.textProperty().unbind();this.status.setText(text);
        if (this.statusListener != null) {
            this.statusListener.accept(text);
        }
    }

    /** Registers an observer fired (on the FX thread) on status changes. */
    public void setStatusListener(java.util.function.Consumer<String> listener) {
        this.statusListener = listener;
        if (listener != null) {
            listener.accept(this.status.getText());
        }
    }

    /**
     * Marks the attached pipeline busy/idle (launch in flight, game
     * running). Language-independent — set by {@code LaunchService} at
     * state transitions, not derived from status text.
     */
    public void setBusy(boolean busy) {
        if (!Platform.isFxApplicationThread()) {
            Platform.runLater(() -> setBusy(busy));
            return;
        }
        this.busy = busy;
        if(!busy){this.current=null;this.progress.setVisible(false);this.stage.setText("");}
        if (this.busyListener != null) {
            this.busyListener.accept(busy);
        }
    }

    /** @return the current busy flag. */
    public boolean isBusy() {
        return this.busy;
    }

    /** Registers an observer fired (on the FX thread) on busy changes. */
    public void setBusyListener(java.util.function.Consumer<Boolean> listener) {
        this.busyListener = listener;
        if (listener != null) {
            listener.accept(this.busy);
        }
    }

    /** Clears pending and displayed output without allowing old queued lines to return. */
    public void clear() {
        synchronized (logLock) {
            pendingLogs.clear();
            pendingChars = 0;
            trimmedPendingChars = 0;
            if (!Platform.isFxApplicationThread()) {
                pendingLogs.addLast(CLEAR_LOG);
                scheduleLogDrain();
                return;
            }
        }
        clearDisplay();
    }

    private void clearDisplay() {
        this.console.clear();
        this.recovery.setVisible(false);this.current=null;this.stage.setText("");
    }
}
