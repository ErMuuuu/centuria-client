package dev.freebuff.launcher.config;

import dev.freebuff.launcher.util.Json;
import java.io.IOException;
import java.net.IDN;
import java.nio.file.*;
import java.util.Map;

/** Only Minecraft server TCP traffic uses this setting. No credentials are stored. */
public record GameProxy(Type type, String host, int port) {
    public enum Type { OFF, SOCKS5, SOCKS4, HTTP }
    public GameProxy {
        if (type == null) type = Type.OFF;
        host = host == null ? "" : host.trim();
        if (type == Type.OFF) { host = ""; port = 0; }
        else {
            if (host.startsWith("[") && host.endsWith("]")) host = host.substring(1, host.length()-1);
            if (host.isEmpty() || host.length()>253 || host.chars().anyMatch(c -> c<=32 || "/\\@?#".indexOf(c)>=0)
                    || port<1 || port>65535) throw new IllegalArgumentException("proxy.invalid");
            if (!host.contains(":")) host = IDN.toASCII(host);
            else if (!host.matches("[0-9a-fA-F:.]+")) throw new IllegalArgumentException("proxy.invalid");
        }
    }
    public static GameProxy off() { return new GameProxy(Type.OFF,"",0); }
    public static GameProxy load(LauncherPaths paths) throws IOException {
        Path file=paths.root().resolve("game-proxy.json");
        if (!Files.exists(file)) return off();
        try {
            var json=Json.parseFile(file).getAsJsonObject();
            return new GameProxy(Type.valueOf(json.get("type").getAsString()),json.get("host").getAsString(),json.get("port").getAsInt());
        } catch (RuntimeException e) { throw new IOException("proxy.invalid",e); }
    }
    public void save(LauncherPaths paths) throws IOException {
        Path file=paths.root().resolve("game-proxy.json"); Files.createDirectories(file.getParent());
        Path temporary=Files.createTempFile(file.getParent(),".game-proxy-",".tmp");
        try {
            Files.writeString(temporary,new com.google.gson.Gson().toJson(Map.of("type",type.name(),"host",host,"port",port)));
            try { Files.move(temporary,file,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING); }
            catch (AtomicMoveNotSupportedException e) { Files.move(temporary,file,StandardCopyOption.REPLACE_EXISTING); }
        } finally { Files.deleteIfExists(temporary); }
    }
    public void configure(ProcessBuilder process) {
        var env=process.environment();
        env.put("CENTURIA_PROXY_TYPE",type.name()); env.put("CENTURIA_PROXY_HOST",host); env.put("CENTURIA_PROXY_PORT",Integer.toString(port));
    }
}
