package dev.freebuff.launcher.modrinth;

import java.util.List;

/** Modrinth API v2 response models (only the fields the launcher consumes). */
public final class ModrinthModels {

    private ModrinthModels() {
    }

    /** A search result ("hit") from {@code /v2/search}. */
    public record ModrinthHit(
            String projectId,
            String slug,
            String title,
            String description,
            String projectType,
            String iconUrl,
            long downloads,
            List<String> categories) {
    }

    /** A downloadable version of a project from {@code /v2/project/{id}/version}. */
    public record ModrinthVersion(
            String id,
            String versionNumber,
            String versionType,
            String datePublished,
            List<String> gameVersions,
            List<String> loaders,
            List<ModrinthFile> files,
            List<ModrinthDependency> dependencies) {
    }

    /** A version's dependency edge ({@code /v2/version} payload). */
    public record ModrinthDependency(
            String projectId,
            String versionId,
            String dependencyType) {
    }

    /** One downloadable file attached to a version. */
    public record ModrinthFile(
            String url,
            String filename,
            boolean primary,
            long size,
            String sha1) {
    }

    /** A search page: hits plus the total count for pagination UI. */
    public record SearchResult(List<ModrinthHit> hits, long totalHits) {
    }
}
