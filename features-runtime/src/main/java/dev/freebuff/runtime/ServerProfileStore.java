package dev.freebuff.runtime;

import com.google.gson.*;
import java.io.IOException;
import java.net.*;
import java.nio.file.Path;
import java.util.*;

/** Local-only exact server-to-profile links. Never included in portable profile exports. */
public final class ServerProfileStore {
    public static final int LIMIT=128;
    private final Path file;
    private JsonObject document;
    public ServerProfileStore(Path file)throws IOException{
        this.file=file;document=WorkshopFiles.read(file,65536);
        if(document.entrySet().isEmpty()){document.addProperty("schema",1);document.add("servers",new JsonObject());}
        try{
            if(document.get("schema").getAsInt()!=1||!document.get("servers").isJsonObject())throw new IllegalArgumentException();
            if(links().entrySet().size()>LIMIT)throw new IllegalArgumentException();
            for(Map.Entry<String,JsonElement> e:links().entrySet())if(!normalize(e.getKey()).equals(e.getKey())||!validId(e.getValue().getAsString()))throw new IllegalArgumentException();
        }catch(RuntimeException invalid){throw new IOException("Invalid server profile links; existing file preserved",invalid);}
    }
    private JsonObject links(){return document.getAsJsonObject("servers");}
    private static boolean validId(String id){try{return UUID.fromString(id).toString().equals(id);}catch(RuntimeException invalid){return false;}}
    public String profile(String address){JsonElement value=links().get(normalize(address));return value==null?null:value.getAsString();}
    public void bind(String address,String id)throws IOException{
        String key=normalize(address);if(!validId(id))throw new IllegalArgumentException("Invalid profile id");
        if(!links().has(key)&&links().entrySet().size()>=LIMIT)throw new IOException("Server link limit reached (128)");
        JsonObject next=document.deepCopy();next.getAsJsonObject("servers").addProperty(key,id);save(next);
    }
    public void unbind(String address)throws IOException{JsonObject next=document.deepCopy();if(next.getAsJsonObject("servers").remove(normalize(address))!=null)save(next);}
    public void removeProfile(String id)throws IOException{JsonObject next=document.deepCopy();for(Map.Entry<String,JsonElement> e:links().entrySet())if(id.equals(e.getValue().getAsString()))next.getAsJsonObject("servers").remove(e.getKey());if(!next.equals(document))save(next);}
    private void save(JsonObject next)throws IOException{WorkshopFiles.write(file,next);document=next;}
    /** No SRV or hostname resolution: profile matching must not make network requests. */
    public static String normalize(String address){
        if(address==null)throw new IllegalArgumentException("Server address required");String raw=address.trim();
        if(raw.isEmpty()||raw.length()>300||raw.matches(".*[\\s/@?#%\\\\].*"))throw new IllegalArgumentException("Use a server hostname and optional port");
        String host,port="25565";boolean ipv6=raw.startsWith("[");
        if(ipv6){int end=raw.indexOf(']');if(end<2)throw new IllegalArgumentException("Invalid IPv6 server");host=raw.substring(1,end);String rest=raw.substring(end+1);if(!rest.isEmpty()){if(!rest.startsWith(":"))throw new IllegalArgumentException("Invalid server port");port=rest.substring(1);}
            if(!host.contains(":")||!host.matches("[0-9a-fA-F:.]+"))throw new IllegalArgumentException("Invalid IPv6 server");
            try{host=InetAddress.getByName(host).getHostAddress().toLowerCase(Locale.ROOT);if(host.indexOf(':')<0)ipv6=false;}catch(UnknownHostException invalid){throw new IllegalArgumentException("Invalid IPv6 server",invalid);}
        }else{
            int colon=raw.indexOf(':');if(colon>=0){if(colon!=raw.lastIndexOf(':'))throw new IllegalArgumentException("Wrap IPv6 addresses in brackets");host=raw.substring(0,colon);port=raw.substring(colon+1);}else host=raw;
            host=IDN.toASCII(host,IDN.USE_STD3_ASCII_RULES).toLowerCase(Locale.ROOT);if(host.endsWith("."))host=host.substring(0,host.length()-1);
            if(host.isEmpty()||host.endsWith(".")||host.contains("..")||host.length()>253)throw new IllegalArgumentException("Invalid server hostname");
        }
        if(!port.matches("[0-9]{1,5}"))throw new IllegalArgumentException("Invalid server port");int number=Integer.parseInt(port);if(number<1||number>65535)throw new IllegalArgumentException("Invalid server port");
        return (ipv6?"["+host+"]":host)+":"+number;
    }
}
