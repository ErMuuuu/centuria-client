package dev.freebuff.launcher.ui;
import javafx.application.Platform;
import java.util.function.Consumer;
/** At most one queued UI update; sealing prevents late progress from replacing a final result. */
final class FxLatest<T> {
    private final Consumer<T> apply;private T latest;private boolean scheduled,closed;
    FxLatest(Consumer<T> apply){this.apply=apply;}
    synchronized void submit(T value){
        if(closed)return;latest=value;
        if(!scheduled){scheduled=true;Platform.runLater(this::drain);}
    }
    private void drain(){
        T value;synchronized(this){if(closed){scheduled=false;return;}value=latest;latest=null;scheduled=false;}
        if(value!=null)apply.accept(value);
    }
    void finish(Runnable result){
        synchronized(this){if(closed)return;closed=true;latest=null;}
        Platform.runLater(result);
    }
}