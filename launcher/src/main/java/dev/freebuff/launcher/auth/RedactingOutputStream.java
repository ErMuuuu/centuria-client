package dev.freebuff.launcher.auth;

import java.io.*;
import java.nio.charset.StandardCharsets;

/** Line framing prevents split writes from leaking tokens; oversized lines are dropped whole. */
public final class RedactingOutputStream extends OutputStream {
    private static final int LIMIT=65_536;
    private final OutputStream sink;
    private final ByteArrayOutputStream line=new ByteArrayOutputStream();
    private boolean oversized;
    public RedactingOutputStream(OutputStream sink){this.sink=sink;}
    @Override public synchronized void write(int value)throws IOException{
        if(value=='\n'){emit();return;}
        if(!oversized){if(line.size()<LIMIT)line.write(value);else{oversized=true;line.reset();}}
    }
    @Override public synchronized void write(byte[] bytes,int offset,int length)throws IOException{
        java.util.Objects.checkFromIndexSize(offset,length,bytes.length);
        for(int i=offset;i<offset+length;i++)write(bytes[i]&255);
    }
    private void emit()throws IOException{
        String text=oversized?"[Oversized diagnostic line omitted]":SecretRedactor.redact(line.toString(StandardCharsets.UTF_8));
        sink.write(text.getBytes(StandardCharsets.UTF_8));sink.write('\n');line.reset();oversized=false;
    }
    @Override public synchronized void flush()throws IOException{sink.flush();}
    @Override public synchronized void close()throws IOException{try{if(line.size()>0||oversized)emit();}finally{sink.close();}}
}
