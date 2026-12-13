package dev.freebuff.launcher.modrinth;

import dev.freebuff.launcher.config.LauncherPaths;
import dev.freebuff.launcher.modpack.Modpack;
import dev.freebuff.launcher.modpack.ModpackManager;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.LongConsumer;

/**
 * End-to-end mod installation into a {@link Modpack}. {@link #install} is
 * <b>transitively safe</b>: before downloading the requested mod it walks
 * Modrinth's dependency graph ({@link DependencyResolver}) and pulls in
 * every required dependency, each pinned to the newest build matching the
 * pack's Minecraft version + loader. Dependencies already in {@code mods/}
 * (any build of the same project) are kept, never duplicated.
 *
 * <p>Old builds of the same project are replaced on install so jars never
 * double up; downloads are SHA-1 verified against Modrinth's hash.</p>
 */
public final class ModrinthInstaller {

    private final ModrinthService modrinth;
    private final LauncherPaths paths;
    private final ModpackManager modpacks;

    public ModrinthInstaller(ModrinthService modrinth, LauncherPaths paths,
                             ModpackManager modpacks) {
        this.modrinth = modrinth;
        this.paths = paths;
        this.modpacks = modpacks;
    }

    /**
     * Installs the newest compatible build of a mod <b>and all of its
     * required dependencies</b> into the pack.
     *
     * @param hit      the search result the user clicked
     * @param modpack  target modpack ({@code mods/} receives the jars)
     * @param progress cumulative-bytes progress consumer (nullable)
     * @return the installed root file name (or a note if nothing was new)
     * @throws IncompatibleDependencyException when a required dependency
     *         has no build for the pack's environment
     */
    public String install(ModrinthModels.ModrinthHit hit, Modpack modpack, LongConsumer progress)
            throws IOException, InterruptedException {
        return install(plan(hit,modpack),modpack,progress);
    }

    public record Plan(String packName,String minecraft,String loader,DependencyResolver.Closure closure,java.util.Map<String,String> original) {
        public int downloads(){return closure.missing().size();}
        public long bytes(){return closure.missing().stream().mapToLong(r->r.file().size()).sum();}
    }

    public Plan plan(ModrinthModels.ModrinthHit hit,Modpack modpack)throws IOException,InterruptedException {
        this.modpacks.refreshMods(modpack);
        List<String> present = listInstalledJars(modpack);
        var original=ModHistory.fingerprint(this.paths.modpackModsDir(modpack.name));

        // 1) Resolve the full transitive closure (BFS on version edges).
        DependencyResolver.Closure closure = new DependencyResolver(this.modrinth)
                .resolve(hit.projectId(), modpack.mcVersion, modpack.loader, present);

        // Unresolvable required deps surface as a typed failure naming the
        // blocking project, so the UI can explain exactly what went wrong.
        if (!closure.problems().isEmpty()) {
            throw new IncompatibleDependencyException(String.join("; ", closure.problems()));
        }
        return new Plan(modpack.name,modpack.mcVersion,modpack.loader,closure,original);
    }

    public String install(Plan plan,Modpack modpack,LongConsumer progress)throws IOException,InterruptedException {
        if(!modpack.operation.compareAndSet(false,true))throw new IOException("ux.working");
        try {
        if(modpack.busy||modpack.sessionStart>0)throw new IOException("ux.closeGame");
        if(!plan.packName().equals(modpack.name)||!plan.minecraft().equals(modpack.mcVersion)||!plan.loader().equals(modpack.loader))throw new IOException("ux.planChanged");
        if(!plan.original().equals(ModHistory.fingerprint(paths.modpackModsDir(modpack.name))))throw new IOException("ux.planChanged");
        DependencyResolver.Closure closure=plan.closure();

        // 2) Dependencies first, then the root mod (BFS order ≈ dependency
        //    order for typical chains; Fabric API-style hubs come early).
        List<DependencyResolver.Resolved> toFetch = closure.missing();
        Path modsDir = this.paths.modpackModsDir(modpack.name);
        Files.createDirectories(modsDir);
        Path staging=Files.createTempDirectory(this.paths.root(),"mod-download-");
        ModHistory history=new ModHistory(paths);Path backup=null;
        try {
            long complete=0;
            for (DependencyResolver.Resolved resolved : toFetch) {
                String filename=resolved.file().filename();
                if(!Path.of(filename).getFileName().toString().equals(filename)||filename.contains("\\")||filename.contains("/")||!filename.endsWith(".jar"))throw new IOException("ux.planChanged");
                final long base=complete;
                ModrinthService.download(resolved.file(),staging.resolve(filename),progress==null?null:n->progress.accept(base+n));
                complete+=resolved.file().size();
            }
            if(!plan.original().equals(ModHistory.fingerprint(modsDir)))throw new IOException("ux.planChanged");
            if(!toFetch.isEmpty())backup=history.snapshot(modpack);
            try(var files=Files.list(staging)){for(Path file:files.toList())Files.copy(file,modsDir.resolve(file.getFileName()),java.nio.file.StandardCopyOption.REPLACE_EXISTING);}

        // 3) Replace stale builds of every freshly-downloaded project so
        //    old jars never shadow the new ones (keep = the file we just
        //    downloaded; null keep would nuke the jar itself).
        for (DependencyResolver.Resolved resolved : toFetch) {
            cleanupOldBuilds(modsDir, resolved.slug(), resolved.file().filename());
        }
        this.modpacks.refreshMods(modpack);
        if(backup!=null)history.committed(modpack,backup);
        return toFetch.isEmpty()
                ? "installed"
                : toFetch.get(toFetch.size() - 1).file().filename();
        } catch(IOException|InterruptedException|RuntimeException failure){
            if(backup!=null){history.restore(modpack,backup);this.modpacks.refreshMods(modpack);}
            throw failure;
        } finally {
            try(var files=Files.list(staging)){for(Path file:files.toList())Files.deleteIfExists(file);}
            Files.deleteIfExists(staging);
        }
        } finally {modpack.operation.set(false);}
    }

    /** Uninstalls one mod file from a modpack. */
    public void uninstall(Modpack modpack, String filename) throws IOException {
        if(!modpack.operation.compareAndSet(false,true))throw new IOException("ux.working");
        try{
        if(modpack.busy||modpack.sessionStart>0)throw new IOException("ux.closeGame");
        Path target = this.paths.modpackModsDir(modpack.name).resolve(filename);
        Files.deleteIfExists(target);
        this.modpacks.refreshMods(modpack);
        }finally{modpack.operation.set(false);}
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    /** Removes other builds of {@code slug} when they aren't {@code keep}. */
    private static void cleanupOldBuilds(Path modsDir, String slug, String keep) throws IOException {
        if (slug == null || slug.isBlank()) {
            return;
        }
        try (var stream = Files.list(modsDir)) {
            for (Path existing : stream.toList()) {
                String name = existing.getFileName().toString().toLowerCase();
                if (name.endsWith(".jar") && (name.startsWith(slug.toLowerCase()+"-")||name.startsWith(slug.toLowerCase()+"_")||name.equals(slug.toLowerCase()+".jar"))
                        && (keep == null || !name.equals(keep.toLowerCase()))) {
                    Files.deleteIfExists(existing);
                }
            }
        }
    }

    private static List<String> listInstalledJars(Modpack modpack) {
        List<String> jars = new ArrayList<>();
        for (String jar : modpack.mods) {
            jars.add(jar.toLowerCase());
        }
        return jars;
    }

    /** Typed failure naming the dependency that has no compatible build. */
    public static final class IncompatibleDependencyException extends IOException {
        public IncompatibleDependencyException(String message) {
            super(message);
        }
    }
}
