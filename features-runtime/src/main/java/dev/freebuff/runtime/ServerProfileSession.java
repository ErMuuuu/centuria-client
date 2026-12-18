package dev.freebuff.runtime;

import com.google.gson.JsonObject;

/** One automatic application per connection, with an optional return snapshot on leave. */
public final class ServerProfileSession {
    public interface Adapter {
        JsonObject linked(String address)throws Exception;
        JsonObject snapshot()throws Exception;
        void apply(JsonObject profile)throws Exception;
        default void checkpoint(JsonObject profile)throws Exception{}
    }
    private String connection;
    private JsonObject previous;
    private boolean restoring;
    public void update(String address,boolean editorOpen,Adapter adapter)throws Exception{
        if(editorOpen)return; // Never replace configuration underneath an open editor.
        if(restoring){adapter.apply(previous);adapter.checkpoint(null);previous=null;restoring=false;}
        if(connection!=null&&!connection.equals(address)){
            connection=null;
            if(previous!=null){restoring=true;adapter.apply(previous);adapter.checkpoint(null);previous=null;restoring=false;}
        }
        if(address==null||address.equals(connection))return;
        connection=address; // Failure is reported once; reconnect or explicitly Apply to retry.
        JsonObject profile=adapter.linked(address);
        if(profile==null)return;
        JsonObject baseline=adapter.snapshot();adapter.checkpoint(baseline);
        try{adapter.apply(profile);previous=baseline;}catch(Exception failure){try{adapter.checkpoint(null);}catch(Exception cleanup){failure.addSuppressed(cleanup);}throw failure;}
    }
    /** Explicit unlink keeps current settings rather than unexpectedly restoring them later. */
    public void unlinked(String address){if(address!=null&&address.equals(connection))previous=null;}
}
