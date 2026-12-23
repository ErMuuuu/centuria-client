package dev.freebuff.launcher.ui;

import dev.freebuff.launcher.LauncherApp;
import dev.freebuff.launcher.auth.AccountStore;
import dev.freebuff.launcher.auth.MicrosoftAccount;
import dev.freebuff.launcher.auth.AuthException;
import dev.freebuff.launcher.game.MinecraftLaunchEngine;
import dev.freebuff.launcher.modpack.Modpack;
import dev.freebuff.launcher.modpack.ModpackManager;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Shared launch coordinator used by the Play tab and the Modpacks tab:
 * resolves + spawns the game on a worker thread, streams output into the
 * caller's {@link ConsolePane}, marks the pack played, and prevents
 * double-launching the same pack while a resolve is in flight.
 */
public final class LaunchService {

    private final LauncherApp app;
    private final MinecraftLaunchEngine engine;
    private final AccountStore accounts;
    private final ModpackManager packs;
    private final Set<String> inFlight = ConcurrentHashMap.newKeySet();
    private Runnable openSettings,openAccounts,openSupport;
    public void supportNavigation(Runnable support){openSupport=support;}
    public void navigation(Runnable settings,Runnable accounts){openSettings=settings;openAccounts=accounts;}
    public javafx.beans.property.ObjectProperty<MicrosoftAccount> activeAccount(){return accounts.activeProperty();}
    public boolean busy(Modpack pack){return inFlight.contains(pack.name)||pack.sessionStart>0;}

    public LaunchService(LauncherApp app, MinecraftLaunchEngine engine,
                         AccountStore accounts, ModpackManager packs) {
        this.app = app;
        this.engine = engine;
        this.accounts = accounts;
        this.packs = packs;
    }

    /**
     * Launches {@code pack} with the active account.
     *
     * @return false (without side effects) if no account is active or the
     *         pack is already launching.
     */
    public boolean launch(Modpack pack, ConsolePane console) {
        console.supportAction(openSupport);
        this.packs.visit(pack);
        MicrosoftAccount account = this.accounts.active();
        if (account == null) {
            console.failure("play.status.noAccount",null,null,openAccounts);
            return false;
        }
        if (!this.inFlight.add(pack.name)) {
            console.setStatus(Lang.tr("ux.alreadyRunning"));
            return false;
        }
        if(!pack.operation.compareAndSet(false,true)){inFlight.remove(pack.name);console.setStatus(Lang.tr("ux.working"));return false;}
        console.clear();
        pack.busy=true;
        console.setStatus(Lang.tr("common.preparing"));
        console.setBusy(true);
        dev.freebuff.core.discord.DiscordRPC.get().setLauncherState("Launching Minecraft " + pack.mcVersion,pack.name);
        MicrosoftAccount snapshot = account;
        this.app.workers().submit(() -> {
            try {
                dev.freebuff.launcher.modpack.BundledPacks.prepare(this.packs,pack);
                MinecraftLaunchEngine.LaunchHandle handle = this.engine.launch(
                        pack, snapshot,
                        line -> console.appendLine("[launcher] "+line),
                        console::appendLine,console::displayProgress);
                this.packs.sessionBegin(pack);
                this.packs.markPlayed(pack);
                dev.freebuff.core.discord.DiscordRPC.get().setLauncherState("Playing Minecraft " + pack.mcVersion,pack.name);
                console.setStatus(Lang.tr("play.status.running",
                        handle.process().pid()));
                // The launcher drops to the taskbar while the game is up and
                // restores itself the moment Minecraft exits.
                dev.freebuff.launcher.LauncherApp.minimizeToBackground();
                watchForExit(handle, pack, console);
            } catch (Exception e) {
                dev.freebuff.core.discord.DiscordRPC.get().setLauncherState("In the launcher");
                this.packs.sessionEnd(pack); // resolve failed: stop the clock
                console.setBusy(false);
                String key=e instanceof AuthException auth?auth.messageKey():failureKey(e);
                if(e instanceof AuthException auth) console.failure(auth,()->launch(pack,console),openSettings,openAccounts);
                else console.failure(key,()->launch(pack,console),openSettings,openAccounts);
                console.appendLine("[launcher] " + (e instanceof AuthException auth?Lang.authError(auth):Lang.tr(key)));
                this.inFlight.remove(pack.name);
                pack.busy=false;
                pack.operation.set(false);
            }
        });
        return true;
    }

    /**
     * Daemon watcher that folds the session into the pack's total playtime
     * when the game process exits (crash or clean quit both count).
     */
    private void watchForExit(MinecraftLaunchEngine.LaunchHandle handle, Modpack pack,
                              ConsolePane console) {
        Thread watcher = new Thread(() -> {
            int exit;
            try {
                exit=handle.waitFor();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
            // Game closed: the launcher comes back to the front.
            dev.freebuff.launcher.LauncherApp.restoreFromBackground();
            dev.freebuff.core.discord.DiscordRPC.get().setLauncherState("In the launcher");
            this.packs.sessionEnd(pack);
            this.inFlight.remove(pack.name);
            pack.busy=false;
            pack.operation.set(false);
            console.setBusy(false);
            if(exit==0)console.setStatus(Lang.tr("ux.gameClosed"));
            else {console.appendLine("[launcher] Minecraft exit code "+exit);String hint=dev.freebuff.launcher.support.SupportChecks.crashKey(packs.paths().modpackDir(pack.name));console.failure(hint.equals("support.crashNone")||hint.equals("support.crashUnreadable")?"ux.failure.crash":hint,()->launch(pack,console),openSettings,null);}
        }, "centuria-playtime-" + pack.name);
        watcher.setDaemon(true);
        watcher.start();
    }

    /** @return true while {@code pack}'s resolve/spawn is in flight. */
    public boolean isLaunching(Modpack pack) {
        return this.inFlight.contains(pack.name);
    }

    public static String failureKey(Throwable failure) {
        if(java.util.Set.of("preset.failed","preset.version","preset.conflict","preset.hash","proxy.invalid","proxy.fabricRequired").contains(String.valueOf(failure.getMessage())))return failure.getMessage();
        for(Throwable cause=failure;cause!=null;cause=cause.getCause()){
            if(cause instanceof java.net.ConnectException||cause instanceof java.net.UnknownHostException||cause instanceof java.net.http.HttpTimeoutException)
                return "ux.failure.network";
            if(cause instanceof java.nio.file.AccessDeniedException)return "ux.failure.access";
        }
        String text=String.valueOf(failure.getMessage()).toLowerCase(java.util.Locale.ROOT);
        if(text.contains("java")||text.contains("runtime"))return "ux.failure.java";
        if(text.contains("space")||text.contains("disk"))return "ux.failure.disk";
        return "ux.failure.generic";
    }
}
