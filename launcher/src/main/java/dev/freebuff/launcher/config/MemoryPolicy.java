package dev.freebuff.launcher.config;

import java.lang.management.ManagementFactory;

/** Heap recommendations use total system RAM, never the launcher's own heap or free-memory fluctuations. */
public final class MemoryPolicy {
    public static final int MINIMUM_MB=1024, STEP_MB=512, RECOMMENDED_PERCENT=25;
    private static final long MIB=1024L*1024L;
    private MemoryPolicy(){}
    public static long systemMemoryBytes(){
        try{
            var os=ManagementFactory.getOperatingSystemMXBean();
            if(os instanceof com.sun.management.OperatingSystemMXBean memory)return Math.max(0,memory.getTotalMemorySize());
        }catch(RuntimeException|LinkageError unavailable){/* Unknown memory uses the minimum heap. */}
        return 0;
    }
    public static int maximumMemoryMb(long bytes){
        long mb=Math.max(0,bytes)/MIB,rounded=mb/STEP_MB*STEP_MB;
        return (int)Math.max(MINIMUM_MB,Math.min((long)Integer.MAX_VALUE/STEP_MB*STEP_MB,rounded));
    }
    public static int recommendedMemoryMb(long bytes){
        long total=Math.max(0,bytes)/MIB;
        long quarter=Math.round(total*(RECOMMENDED_PERCENT/100D)/STEP_MB)*STEP_MB;
        // Leave at least 2 GiB to the OS when the machine has at least 3 GiB.
        long reserve=Math.min(2048,Math.max(0,total-MINIMUM_MB));
        long safeMaximum=Math.max(MINIMUM_MB,(total-reserve)/STEP_MB*STEP_MB);
        return (int)Math.max(MINIMUM_MB,Math.min(quarter,Math.min(safeMaximum,maximumMemoryMb(bytes))));
    }
}
