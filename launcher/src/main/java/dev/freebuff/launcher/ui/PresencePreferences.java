package dev.freebuff.launcher.ui;
import dev.freebuff.launcher.config.SettingsStore;
import dev.freebuff.core.discord.DiscordRPC;
import javafx.beans.InvalidationListener;
/** Binds only privacy preferences; no account identity is passed to Discord. */
public final class PresencePreferences implements AutoCloseable {
    private final SettingsStore settings;private final DiscordRPC presence;
    private final InvalidationListener changed=ignored->apply();
    public PresencePreferences(SettingsStore settings,DiscordRPC presence){
        this.settings=settings;this.presence=presence;
        settings.discordPresenceProperty().addListener(changed);settings.discordShowPackNameProperty().addListener(changed);apply();
    }
    private void apply(){presence.configure(settings.discordPresenceProperty().get(),settings.discordShowPackNameProperty().get());}
    @Override public void close(){settings.discordPresenceProperty().removeListener(changed);settings.discordShowPackNameProperty().removeListener(changed);}
}
