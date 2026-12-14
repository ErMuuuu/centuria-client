import java.nio.file.*;
import java.io.IOException;
import dev.freebuff.launcher.config.LauncherPaths;
import dev.freebuff.launcher.modpack.*;

/** Run with launcher runtime jars and the compiled importer on the classpath. */
public class ModrinthSyncedOptionsCheck {
    public static void main(String[] args) throws Exception {
        Path fixture=Files.createTempDirectory("centuria-synced-options-test-");
        try {
            Path app=fixture.resolve("app"), profile=app.resolve("profiles/example");
            Files.createDirectories(profile);
            Files.writeString(profile.resolve("profile.json"), """
                {"metadata":{"name":"Example","game_version":"1.21.1","loader":"fabric","loader_version":"0.16.10"}}
                """);
            Path shared=app.resolve("synced-options/servers/generated/local/servers.dat");
            Files.createDirectories(shared.getParent());
            Files.writeString(shared,"synthetic server data");
            Files.createSymbolicLink(profile.resolve("servers.dat"),shared);
            var manager=new ModpackManager(new LauncherPaths(fixture.resolve("centuria")));
            var importer=new ModrinthAppImporter(manager);
            var instance=importer.inspect(app).getFirst();
            var pack=importer.copy(instance,null);
            Path copied=manager.paths().modpackDir(pack.name).resolve("servers.dat");
            if(Files.isSymbolicLink(copied)||!Files.readString(copied).equals("synthetic server data"))throw new AssertionError("Expected independent copy");
            Files.writeString(shared,"changed source");
            if(!Files.readString(copied).equals("synthetic server data"))throw new AssertionError("Copy is not independent");
            Files.delete(profile.resolve("servers.dat"));
            Path outside=fixture.resolve("outside.dat");Files.writeString(outside,"private");
            Files.createSymbolicLink(profile.resolve("servers.dat"),outside);
            reject(importer,instance);
            Files.delete(profile.resolve("servers.dat"));
            Files.createDirectories(profile.resolve("mods"));
            Files.createSymbolicLink(profile.resolve("mods/external.jar"),shared);
            reject(importer,instance);
            System.out.println("PASS: shared options copied independently; outside and nested links rejected");
        } finally { ModrinthAppImporter.removeTree(fixture); }
    }
    private static void reject(ModrinthAppImporter importer,ModrinthAppImporter.Instance instance)throws Exception {
        try { importer.copy(instance,null);throw new AssertionError("Unsafe link accepted"); }
        catch(IOException expected){if(!"migration.link".equals(expected.getMessage()))throw expected;}
    }
}
