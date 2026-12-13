package dev.freebuff.launcher.game;

import dev.freebuff.launcher.config.LauncherPaths;
import dev.freebuff.launcher.modrinth.ModrinthModels;
import dev.freebuff.launcher.modrinth.ModrinthService;
import dev.freebuff.launcher.util.Http;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.function.Consumer;

/**
 * Installs and configures the CustomSkinLoader (CSL) client mod into every
 * modpack at launch time so that customized offline skins are visible to
 * <b>other players</b>.
 *
 * <p><b>Why a mod, and not the resource pack?</b> A resource pack only
 * retextures the game on the local machine — the server never forwards skin
 * data to other clients, so nobody else ever sees it. CSL works differently:
 * it is a client-only mod that resolves every player by <i>username</i>
 * through an ordered list of skin services (its default load list already
 * includes Mojang, LittleSkin, Blessing Skin, <b>Ely.by</b>, TLauncher and
 * Glitchless). Any player whose skin is uploaded to one of those services is
 * rendered with it on every machine that runs CSL — including two Centuria
 * users on the same cracked server.</p>
 *
 * <p><b>Local override first:</b> before the online services, the engine
 * stages the active account's customized skin as CSL's LocalSkin override
 * ({@code <pack>/CustomSkinLoader/LocalSkin/skins/<Username>.png}), so the
 * user sees their own skin instantly in singleplayer <i>and</i> — once they
 * upload the same PNG to a free Ely.by account — everyone else sees it in
 * multiplayer, with zero further launcher setup.</p>
 *
 * <p>The mod jar is shared per Minecraft version under
 * {@code <root>/csl/<mc>/CustomSkinLoader.jar} (one download serves all
 * modpacks of that version), SHA-1-verified by the Modrinth client, and is
 * copied into each pack's {@code mods/} directory before the game starts.
 * Failures are non-fatal: the game still launches, the skin simply stays
 * local-only.</p>
 */
public final class CustomSkinLoaderInstaller {

    private static final Logger LOG = LoggerFactory.getLogger(CustomSkinLoaderInstaller.class);

    /** Modrinth project id for CustomSkinLoader (Universal build, 1.8 → 1.21.x). */
    private static final String CSL_PROJECT_ID = "idMHQ4n2";

    /** Cache dir name under the launcher root, per Minecraft version. */
    private static final String CSL_CACHE_DIR = "csl";

    /** Filename used inside the per-version cache and each pack's mods dir. */
    private static final String CSL_JAR_NAME = "CustomSkinLoader.jar";

    private final LauncherPaths paths;

    public CustomSkinLoaderInstaller(LauncherPaths paths) {
        this.paths = paths;
    }

    /**
     * Ensures CSL is installed into {@code modpackName}'s mods directory for
     * the given MC version.
     *
     * @return the installed jar path, or empty string when skipped/failed
     *         (never throws — skin visibility must not block a launch)
     */
    public String ensureInstalled(String mcVersion, String modpackName,
                                  Consumer<String> progress) {
        try {
            Path cached = cacheJarFor(mcVersion);
            Files.createDirectories(cached.getParent());
            if (!Files.isRegularFile(cached)) {
                progress.accept("Downloading CustomSkinLoader (one-time, per version)");
                ModrinthService service = new ModrinthService();
                ModrinthModels.ModrinthVersion version =
                        service.latestCompatible(CSL_PROJECT_ID, mcVersion, "fabric");
                ModrinthService.download(ModrinthService.primaryFile(version), cached,
                        done -> { /* silent: small jar */ });
                LOG.info("CSL {} cached for {}", version.versionNumber(), mcVersion);
            }

            // Copy into the pack's mods dir (refresh: the cache may have been
            // re-downloaded after a failed/partial copy earlier).
            Path mods = this.paths.modpackModsDir(modpackName);
            Files.createDirectories(mods);
            Path target = mods.resolve(CSL_JAR_NAME);
            Files.copy(cached, target, StandardCopyOption.REPLACE_EXISTING);

            LOG.info("CSL installed into {}", target);
            return target.toAbsolutePath().toString();
        } catch (Exception e) {
            LOG.info("CSL install skipped: {}", e.toString());
            progress.accept("CustomSkinLoader could not be installed (skin stays local-only): "
                    + e.getMessage());
            return "";
        }
    }

    /**
     * Stages the account's custom skin as CSL's LocalSkin override inside
     * the pack's game dir
     * ({@code <pack>/CustomSkinLoader/LocalSkin/skins/<Username>.png}).
     * Non-fatal on any failure.
     */
    public void stageLocalSkin(String modpackName, String username, String accountSkin) {
        if (accountSkin == null || accountSkin.isBlank()) {
            return;
        }
        try {
            byte[] png = readSkinBytes(accountSkin.trim());
            if (png.length == 0) {
                return;
            }
            Path gameDir = this.paths.modpackDir(modpackName);
            Path skins = gameDir.resolve("CustomSkinLoader").resolve("LocalSkin").resolve("skins");
            Files.createDirectories(skins);
            Files.write(skins.resolve(username + ".png"), png);
            LOG.info("LocalSkin staged for {} in {}", username, gameDir);
        } catch (Exception e) {
            LOG.info("LocalSkin staging failed: {}", e.toString());
        }
    }

    /** {@code <root>/csl/<mc>/CustomSkinLoader.jar}. */
    private Path cacheJarFor(String mcVersion) {
        return this.paths.root().resolve(CSL_CACHE_DIR).resolve(mcVersion).resolve(CSL_JAR_NAME);
    }

    /** Reads the skin from disk or https; empty array when unreadable. */
    private static byte[] readSkinBytes(String source) {
        try {
            if (source.contains("://")) {
                return Http.getBytes(source);
            }
            Path file = Path.of(source);
            return Files.isRegularFile(file) ? Files.readAllBytes(file) : new byte[0];
        } catch (Exception e) {
            LOG.info("Skin source unreadable ({}): {}", source, e.toString());
            return new byte[0];
        }
    }
}
