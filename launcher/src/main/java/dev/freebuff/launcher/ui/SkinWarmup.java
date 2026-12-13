package dev.freebuff.launcher.ui;

import dev.freebuff.launcher.auth.*;
import javafx.application.Platform;
import javafx.beans.value.ChangeListener;
import java.util.concurrent.*;

/** One delayed, low-priority job for the active account; never prompts or polls. */
public final class SkinWarmup implements AutoCloseable {
    private final AccountStore store;private final ScheduledThreadPoolExecutor worker;
    private final ChangeListener<MicrosoftAccount> changed=(o,a,b)->schedule();
    private final javafx.beans.InvalidationListener skinChanged=o->schedule();
    private ScheduledFuture<?> pending;private volatile long generation;private volatile boolean closed;
    public SkinWarmup(AccountStore store){
        this.store=store;worker=new ScheduledThreadPoolExecutor(1,r->{Thread t=new Thread(r,"centuria-skin-warmup");t.setDaemon(true);t.setPriority(Thread.MIN_PRIORITY);return t;});worker.setRemoveOnCancelPolicy(true);
        store.activeProperty().addListener(changed);store.skinRevisionProperty().addListener(skinChanged);schedule();
    }
    private synchronized void schedule(){
        if(closed)return;long ticket=++generation;if(pending!=null)pending.cancel(true);
        MicrosoftAccount account=store.active();if(account==null)return;
        var current=store.auth().skins().cached(account);if(PreparedSkinAssets.cached(current)!=null)return;
        pending=worker.schedule(()->{
            try{
                var skin=store.auth().skins().publicPreview(account);var assets=PreparedSkinAssets.prepare(skin);
                if(closed||ticket!=generation||Thread.currentThread().isInterrupted())return;
                Platform.runLater(()->{if(!closed&&ticket==generation&&account.equals(store.active())&&store.accounts().contains(account))store.skinChanged();});
            }catch(Exception ignored){/* Account/skin views keep their normal fallback and explicit retry. */}
        },750,TimeUnit.MILLISECONDS);
    }
    @Override public synchronized void close(){closed=true;generation++;if(pending!=null)pending.cancel(true);worker.shutdownNow();store.activeProperty().removeListener(changed);store.skinRevisionProperty().removeListener(skinChanged);}
}
