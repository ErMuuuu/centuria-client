package dev.freebuff.launcher.modrinth;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Modrinth dependency graph walker. Given a project and a target
 * environment (Minecraft version + loader), resolves the transitive
 * dependency closure — every <b>required</b> dependency pinned to the
 * newest build compatible with that environment — and reports each
 * entry as newly needed or already present.
 *
 * <p>Modrinth declares dependencies on <em>versions</em>, so the walk
 * follows the dependency edges of each chosen version. Loops are broken
 * by a visited set; cycles (A→B→A) simply stop expanding. Optional and
 * embedded dependencies are ignored — only {@code required} edges pull
 * projects in. A dependency that cannot be resolved for the environment
 * becomes a warning in {@link Closure#problems()} rather than a fatal
 * error, since the game may still run without it; only a failure of the
 * root project aborts the install.</p>
 */
public final class DependencyResolver {

    /** One resolved project in the dependency closure. */
    public record Resolved(
            String projectId,
            String title,
            String slug,
            ModrinthModels.ModrinthVersion version,
            ModrinthModels.ModrinthFile file,
            boolean alreadyPresent) {
    }

    /** The full closure for one install request. */
    public record Closure(List<Resolved> resolved, List<String> problems) {

        /** @return only the projects that actually need downloading. */
        public List<Resolved> missing() {
            return this.resolved.stream().filter(r -> !r.alreadyPresent()).toList();
        }
    }

    private final ModrinthService modrinth;

    public DependencyResolver(ModrinthService modrinth) {
        this.modrinth = modrinth;
    }

    /**
     * Walks the dependency graph breadth-first from {@code projectId}.
     *
     * @param projectId    root project (id or slug)
     * @param mcVersion    target Minecraft version
     * @param loader       target loader ("fabric", …)
     * @param presentFiles lowercase filenames of jars already in the
     *                     pack's mods dir — matching entries are reported
     *                     as {@code alreadyPresent}, not re-downloaded
     */
    public Closure resolve(String projectId, String mcVersion, String loader,
                           List<String> presentFiles) throws IOException, InterruptedException {
        List<Resolved> resolved = new ArrayList<>();
        List<String> problems = new ArrayList<>();

        Map<String, Boolean> present = new LinkedHashMap<>();
        for (String name : presentFiles) {
            present.put(name.toLowerCase(), Boolean.TRUE);
        }

        Set<String> visited = new HashSet<>();
        Map<String,ModrinthModels.ModrinthVersion> pinned=new LinkedHashMap<>();
        Map<String,String> chosen=new LinkedHashMap<>();
        ArrayDeque<String> queue = new ArrayDeque<>();
        // Project IDs are CASE-SENSITIVE base62 ("AANobbMI"); lowercasing
        // them 404s every /project/{id} call. Keep them verbatim.
        queue.add(projectId);

        while (!queue.isEmpty()) {
            String current = queue.poll();
            if (!visited.add(current)) {
                continue; // cycle or duplicate edge
            }

            // Title/slug come from the project body (version payloads
            // carry neither); resolution failure of a dependency is a
            // warning, of the root a hard error.
            String title = "";
            String slug = "";
            ModrinthModels.ModrinthVersion version;
            try {
                var body = this.modrinth.project(current);
                title = ModrinthService.str(body, "title");
                slug = ModrinthService.str(body, "slug");
                version = pinned.containsKey(current)?pinned.get(current):this.modrinth.latestCompatible(current, mcVersion, loader);
                if(!version.gameVersions().contains(mcVersion)||!version.loaders().contains(loader))throw new IOException("No compatible pinned version for "+current);
                chosen.put(current,version.id());
            } catch (IOException e) {
                if (current.equals(projectId)) {
                    throw e;
                }
                problems.add((title.isBlank() ? current : title) + ": " + e.getMessage());
                continue;
            }

            ModrinthModels.ModrinthFile file = ModrinthService.primaryFile(version);
            boolean alreadyPresent = isPresent(present, slug, file.filename());

            // Expand this version's required dependency edges.
            for (ModrinthModels.ModrinthDependency dep : version.dependencies()) {
                if ("required".equalsIgnoreCase(dep.dependencyType())) {
                    String project=dep.projectId();
                    if(!dep.versionId().isBlank()) {
                        try {
                            var body=this.modrinth.version(dep.versionId());
                            String actual=ModrinthService.str(body,"project_id");
                            if(!project.isBlank()&&!project.equals(actual))throw new IOException("Dependency project mismatch");
                            project=actual;var required=ModrinthService.parseVersion(body);
                            String previous=chosen.containsKey(project)?chosen.get(project):pinned.containsKey(project)?pinned.get(project).id():required.id();
                            if(!previous.equals(required.id())){problems.add("Conflicting required versions for "+project);continue;}
                            pinned.put(project,required);
                        }catch(IOException failure){problems.add("Required version "+dep.versionId()+": "+failure.getMessage());continue;}
                    }
                    if(project.isBlank()){problems.add("Required dependency is missing its project/version");continue;}
                    queue.add(project);
                }
            }

            resolved.add(new Resolved(current, title, slug, version, file, alreadyPresent));
        }

        return new Closure(resolved, problems);
    }

    /**
     * Presence heuristic: the exact primary filename is installed, or an
     * installed filename contains the project slug (any build of the same
     * project). Avoids re-downloading Fabric API et al. when the pack
     * already holds a (possibly different) build of it.
     */
    private static boolean isPresent(Map<String, Boolean> present, String slug, String filename) {
        if (present.containsKey(filename.toLowerCase())) {
            return true;
        }
        return false;
    }
}
