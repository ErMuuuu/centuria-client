package dev.freebuff.launcher.modrinth;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.freebuff.launcher.util.Http;
import dev.freebuff.launcher.util.Json;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.function.LongConsumer;

/**
 * Modrinth (Labrinth API v2) client — search, version resolution and
 * verified downloads. All methods are blocking; the UI wraps them in
 * background tasks.
 *
 * <p>The User-Agent header is <b>mandatory</b> per Modrinth's API rules and
 * is set centrally in {@link Http}.</p>
 */
public final class ModrinthService {

    private static final String API = "https://api.modrinth.com/v2";

    /** Downloads a file and verifies its SHA-1 against Modrinth's hash. */
    public static void download(ModrinthModels.ModrinthFile file, Path target, LongConsumer progress)
            throws IOException, InterruptedException {
        Http.downloadToFile(file.url(), target, progress);
        String actual = sha1(target);
        if (file.sha1() != null && !file.sha1().isBlank() && !actual.equalsIgnoreCase(file.sha1())) {
            Files.deleteIfExists(target);
            throw new IOException("SHA-1 mismatch for " + file.filename()
                    + " (expected " + file.sha1() + ", got " + actual + ")");
        }
    }

    /** @return the lowercase hex SHA-1 of a file's contents. */
    public static String sha1(Path file) throws IOException {
        try (InputStream in = Files.newInputStream(file)) {
            MessageDigest digest = MessageDigest.getInstance("SHA-1");
            byte[] buffer = new byte[64 * 1024];
            int read;
            while ((read = in.read(buffer)) != -1) {
                digest.update(buffer, 0, read);
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IOException("JVM is missing SHA-1", e);
        }
    }

    private final Map<String, String> authHeaders;
    // Search listings only. Version/dependency/install checks always query current server state.
    private record SearchEntry(ModrinthModels.SearchResult value,long created){}
    private final Map<String,SearchEntry> searches=new java.util.LinkedHashMap<>(16,.75f,true);
    private static final long SEARCH_TTL=java.util.concurrent.TimeUnit.SECONDS.toNanos(30);
    private final String api;

    public ModrinthService() {
        this(null,API);
    }

    /**
     * @param pat an optional Modrinth Personal Access Token to raise the rate
     *            limit and allow account-scoped features; nullable.
     */
    public ModrinthService(String pat) {
        this(pat,API);
    }
    public ModrinthService(String pat,String endpoint) {
        this.api=endpoint.replaceAll("/+$","");
        this.authHeaders = pat == null || pat.isBlank()
                ? Map.of()
                : Map.of("Authorization", pat);
    }

    /**
     * Searches mods.
     *
     * @param query     free-text query, may be empty
     * @param mcVersion restrict to this game version, or null for any
     * @param loader    restrict to this loader (e.g. "fabric"), or null for any
     * @param index     relevance ordering: relevance | downloads | follows | newest | updated
     * @param offset    pagination offset
     * @param limit     page size (max 100 per API rules)
     */
    public ModrinthModels.SearchResult search(String query, String mcVersion, String loader,
                                              String index, int offset, int limit)
            throws IOException, InterruptedException {
        List<String> facets = new ArrayList<>();
        facets.add("[\"project_type:mod\"]");
        if (mcVersion != null && !mcVersion.isBlank()) {
            facets.add("[\"versions:" + mcVersion + "\"]");
        }
        if (loader != null && !loader.isBlank()) {
            facets.add("[\"categories:" + loader + "\"]");
        }

        StringBuilder url = new StringBuilder(this.api).append("/search?limit=").append(limit)
                .append("&offset=").append(offset)
                .append("&index=").append(urlEncode(index == null ? "relevance" : index));
        if (query != null && !query.isBlank()) {
            url.append("&query=").append(urlEncode(query));
        }
        url.append("&facets=").append(urlEncode("[" + String.join(",", facets) + "]"));

        String key=url.toString();
        synchronized(searches){
            SearchEntry cached=searches.get(key);
            if(cached!=null&&System.nanoTime()-cached.created()<SEARCH_TTL)return cached.value();
            searches.remove(key);
        }
        JsonObject response = Json.parse(Http.getString(key, this.authHeaders))
                .getAsJsonObject();
        List<ModrinthModels.ModrinthHit> hits = new ArrayList<>();
        for (JsonElement element : response.getAsJsonArray("hits")) {
            JsonObject hit = element.getAsJsonObject();
            hits.add(new ModrinthModels.ModrinthHit(
                    hit.get("project_id").getAsString(),
                    str(hit, "slug"),
                    str(hit, "title"),
                    str(hit, "description"),
                    str(hit, "project_type"),
                    str(hit, "icon_url"),
                    hit.has("downloads") ? hit.get("downloads").getAsLong() : 0,
                    stringList(hit.getAsJsonArray("categories"))));
        }
        var result=new ModrinthModels.SearchResult(List.copyOf(hits),
                response.has("total_hits") ? response.get("total_hits").getAsLong() : hits.size());
        synchronized(searches){
            searches.put(key,new SearchEntry(result,System.nanoTime()));
            while(searches.size()>48)searches.remove(searches.keySet().iterator().next());
        }
        return result;
    }

    /**
     * Lists versions of a project, optionally filtered server-side.
     *
     * @param projectId project id or slug
     * @param mcVersion game version filter, nullable
     * @param loader    loader filter ("fabric"), nullable
     */
    public List<ModrinthModels.ModrinthVersion> versions(String projectId, String mcVersion, String loader)
            throws IOException, InterruptedException {
        StringBuilder url = new StringBuilder(this.api).append("/project/").append(urlEncode(projectId))
                .append("/version");
        boolean first = true;
        if (loader != null && !loader.isBlank()) {
            url.append("?loaders=").append(urlEncode("[\"" + loader + "\"]"));
            first = false;
        }
        if (mcVersion != null && !mcVersion.isBlank()) {
            url.append(first ? '?' : '&').append("game_versions=")
                    .append(urlEncode("[\"" + mcVersion + "\"]"));
        }

        JsonArray array = Json.parse(Http.getString(url.toString(), this.authHeaders)).getAsJsonArray();
        List<ModrinthModels.ModrinthVersion> versions = new ArrayList<>();
        for (JsonElement element : array) {
            versions.add(parseVersion(element.getAsJsonObject()));
        }
        return versions;
    }

    /**
     * Identifies installed jars by content hash — Modrinth's
     * {@code POST /v2/version_files}. This is how the compatibility pass
     * learns a hand-dropped jar's project, version and dependencies.
     *
     * @param sha1Hashes lowercase hex SHA-1 hashes of the jar files
     * @return a JSON object mapping each found hash to its version payload
     */
    public JsonObject versionFiles(List<String> sha1Hashes) throws IOException, InterruptedException {
        JsonObject body = new JsonObject();
        JsonArray hashes = new JsonArray();
        for (String hash : sha1Hashes) {
            hashes.add(hash);
        }
        body.add("hashes", hashes);
        body.addProperty("algorithm", "sha1");
        return Json.parse(Http.postJson(this.api + "/version_files",
                Json.gson().toJson(body), this.authHeaders)).getAsJsonObject();
    }

    /** Parses one version payload (project versions and hash lookups share it). */
    public static ModrinthModels.ModrinthVersion parseVersion(JsonObject version) {
        return new ModrinthModels.ModrinthVersion(
                version.has("id") ? version.get("id").getAsString() : "",
                str(version, "version_number"),
                str(version, "version_type"),
                str(version, "date_published"),
                stringList(version.has("game_versions")
                        ? version.getAsJsonArray("game_versions") : null),
                stringList(version.has("loaders")
                        ? version.getAsJsonArray("loaders") : null),
                files(version.has("files") ? version.getAsJsonArray("files") : null),
                dependencies(version.has("dependencies")
                        ? version.getAsJsonArray("dependencies") : null));
    }

    /** Fetches a full project body (title, slug, side availability…). */
    public JsonObject project(String idOrSlug) throws IOException, InterruptedException {
        return Json.parse(Http.getString(
                this.api + "/project/" + urlEncode(idOrSlug), this.authHeaders)).getAsJsonObject();
    }
    public JsonObject version(String id)throws IOException,InterruptedException {
        return Json.parse(Http.getString(this.api+"/version/"+urlEncode(id),this.authHeaders)).getAsJsonObject();
    }

    /** Picks the newest version that matches the filters (the API returns newest-first). */
    public ModrinthModels.ModrinthVersion latestCompatible(String projectId, String mcVersion, String loader)
            throws IOException, InterruptedException {
        List<ModrinthModels.ModrinthVersion> versions = this.versions(projectId, mcVersion, loader);
        if (versions.isEmpty()) {
            throw new IOException("No " + loader + " version of this mod exists for Minecraft " + mcVersion);
        }
        return versions.get(0);
    }

    /** @return the primary file of a version (falls back to the first file). */
    public static ModrinthModels.ModrinthFile primaryFile(ModrinthModels.ModrinthVersion version) {
        for (ModrinthModels.ModrinthFile file : version.files()) {
            if (file.primary()) {
                return file;
            }
        }
        if (version.files().isEmpty()) {
            throw new IllegalArgumentException("Version " + version.versionNumber() + " has no files");
        }
        return version.files().get(0);
    }

    // ------------------------------------------------------------------
    // JSON helpers
    // ------------------------------------------------------------------

    private static List<ModrinthModels.ModrinthFile> files(JsonArray array) {
        List<ModrinthModels.ModrinthFile> files = new ArrayList<>();
        if (array == null) {
            return files;
        }
        for (JsonElement element : array) {
            JsonObject file = element.getAsJsonObject();
            String sha1 = "";
            if (file.has("hashes") && file.getAsJsonObject("hashes").has("sha1")) {
                sha1 = file.getAsJsonObject("hashes").get("sha1").getAsString();
            }
            files.add(new ModrinthModels.ModrinthFile(
                    file.get("url").getAsString(),
                    file.get("filename").getAsString(),
                    file.has("primary") && file.get("primary").getAsBoolean(),
                    file.has("size") ? file.get("size").getAsLong() : -1,
                    sha1));
        }
        return files;
    }

    /** Parses a version's dependency edges (project_id + type). */
    private static List<ModrinthModels.ModrinthDependency> dependencies(JsonArray array) {
        if (array == null) {
            return List.of();
        }
        List<ModrinthModels.ModrinthDependency> deps = new ArrayList<>(array.size());
        for (JsonElement element : array) {
            JsonObject dep = element.getAsJsonObject();
            String projectId = dep.has("project_id") && !dep.get("project_id").isJsonNull()
                    ? dep.get("project_id").getAsString() : "";
            if (projectId.isBlank() && (!dep.has("version_id") || dep.get("version_id").isJsonNull() || dep.get("version_id").getAsString().isBlank())) {
                continue;
            }
            deps.add(new ModrinthModels.ModrinthDependency(
                    projectId,
                    dep.has("version_id") && !dep.get("version_id").isJsonNull()
                            ? dep.get("version_id").getAsString() : "",
                    dep.has("dependency_type") && !dep.get("dependency_type").isJsonNull()
                            ? dep.get("dependency_type").getAsString() : "required"));
        }
        return deps;
    }

    private static List<String> stringList(JsonArray array) {
        if (array == null) {
            return List.of();
        }
        List<String> values = new ArrayList<>(array.size());
        for (JsonElement element : array) {
            values.add(element.getAsString());
        }
        return values;
    }

    /** Null-safe string field of a JSON object ("" when absent). */
    static String str(JsonObject object, String key) {
        return object.has(key) && !object.get(key).isJsonNull()
                ? object.get(key).getAsString() : "";
    }

    private static String urlEncode(String value) {
        return java.net.URLEncoder.encode(value, java.nio.charset.StandardCharsets.UTF_8);
    }
}
