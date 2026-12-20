package dev.freebuff.launcher.config;

import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import com.google.gson.*;

/** Proportional hardware allocation, preserved manual choices and fresh launch-time heap snapshots. */
public final class MemoryPolicyCheck {
    private static int checks;
    private static final long GIB=1024L*1024L*1024L;
    private static void require(boolean value,String message){checks++;if(!value)throw new AssertionError(message);}
    public static void main(String[] args)throws Exception{
        for(int gib:new int[]{4,8,12,16,24,32,48,64,128,256}){
            int ram=MemoryPolicy.recommendedMemoryMb(gib*GIB);
            require(ram==gib*1024/4,"Recommendation scales at "+gib+" GiB");
        }
        for(long mb=3072;mb<=262144;mb+=127){
            int value=MemoryPolicy.recommendedMemoryMb(mb*1048576L);
            require(value>=1024&&value%MemoryPolicy.STEP_MB==0,"Valid aligned heap");
            require(value<=mb-2048,"At least 2 GiB remains for OS");
            if(mb>=4096)require(Math.abs(value-mb/4D)<=MemoryPolicy.STEP_MB/2D,"Rounding stays within one half-step of 25 percent");
        }
        for(long bad:new long[]{0,-1,Long.MIN_VALUE})require(MemoryPolicy.recommendedMemoryMb(bad)==1024,"Unknown memory uses minimum");
        require(MemoryPolicy.recommendedMemoryMb(2*GIB)==1024,"Low-memory minimum");
        require(MemoryPolicy.maximumMemoryMb(Long.MAX_VALUE)>0&&MemoryPolicy.recommendedMemoryMb(Long.MAX_VALUE)>0,"Large memory never overflows integer heap");
        Path root=Files.createTempDirectory("centuria-memory-policy-");
        try{
            AtomicLong ram=new AtomicLong(16*GIB);Path file=root.resolve("settings.json");SettingsStore settings=SettingsStore.load(file,ram::get);
            require(settings.automaticMemoryProperty().get()&&settings.maxMemoryMb()==4096,"Fresh install uses proportional automatic memory");
            settings.useAutomaticMemory();ram.set(32*GIB);
            var next=settings.memoryForLaunch();require(next.minimumMb()==1024&&next.maximumMb()==8192,"Fresh RAM used by next JVM launch");
            require(settings.maxMemoryMb()==4096,"Worker launch snapshot does not mutate FX properties");
            settings.useAutomaticMemory();require(settings.maxMemoryMb()==8192&&settings.automaticMemoryProperty().get(),"Recommendation action refreshes new capacity");
            ram.set(64*GIB);SettingsStore reloaded=SettingsStore.load(file,ram::get);require(reloaded.maxMemoryMb()==16384&&reloaded.automaticMemoryProperty().get(),"Automatic settings recalculate after hardware upgrade and restart");
            reloaded.automaticMemoryProperty().set(false);reloaded.setMemory(2048,6144);
            ram.set(128*GIB);SettingsStore manual=SettingsStore.load(file,ram::get);require(manual.minMemoryMb()==2048&&manual.maxMemoryMb()==6144&&!manual.automaticMemoryProperty().get(),"Existing manual heap remains unchanged after upgrade");
            require(manual.memoryForLaunch().equals(new SettingsStore.HeapMemory(2048,6144)),"Manual launch uses chosen pair");
            Files.writeString(file,"{\"minMemoryMb\":2048,\"maxMemoryMb\":7168}");SettingsStore legacy=SettingsStore.load(file,ram::get);require(!legacy.automaticMemoryProperty().get()&&legacy.maxMemoryMb()==7168,"Legacy files without automatic flag preserve choices");
            Files.writeString(file,"{\"automaticMemory\":true,\"maxMemoryMb\":4096}");SettingsStore capped=SettingsStore.load(file,ram::get);require(capped.maxMemoryMb()==32768,"Old fixed 4 GiB value does not constrain automatic mode");
            JsonObject saved=JsonParser.parseString(Files.readString(file)).getAsJsonObject();require(saved.get("automaticMemory").getAsBoolean(),"Automatic choice remains stored");
        }finally{try(var entries=Files.walk(root)){for(Path p:entries.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(p);}}
        long bytes=MemoryPolicy.systemMemoryBytes();require(bytes>=0,"Host detection is nonnegative");
        System.out.println("PASS: "+checks+" proportional RAM, OS headroom, rounding, upgrade/reload and manual preservation checks");
        System.out.println("Detected total MiB="+bytes/1048576L+", recommended MiB="+MemoryPolicy.recommendedMemoryMb(bytes));
    }
}
