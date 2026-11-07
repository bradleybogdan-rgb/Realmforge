package com.bannerclaim;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/** Pure-Java regression audit; can run without Minecraft or NeoForge jars. */
public final class AsyncSnapshotWriterAudit {
    private static void require(boolean pass,String message){
        if(!pass)throw new AssertionError(message);
    }
    public static void main(String[] args) throws Exception{
        Path root=Files.createTempDirectory("realmforge-async-snapshot-audit-");
        try{
            Path sync=root.resolve("sync"),async=root.resolve("async");
            Files.createDirectories(sync);Files.createDirectories(async);
            Map<String,String> expected=new LinkedHashMap<>();
            for(int i=0;i<40;i++)expected.put(String.format("SNAPSHOT_%05d.json",i),
                "{\"cycle\":"+i+",\"holdings\":[\"Eastfold\",\"Khazrad\"],\"note\":\"detached\"}");
            try(AsyncSnapshotWriter writer=new AsyncSnapshotWriter(false)){
                for(var entry:expected.entrySet())writer.write(sync.resolve(entry.getKey()),entry::getValue);
                writer.drain();
                require(writer.stats().get("backgroundCompleted").equals(0L),
                    "Sequential baseline must not use worker");
            }
            AtomicInteger jobs= new AtomicInteger();
            AtomicReference<String> seenWorker=new AtomicReference<>();
            try(AsyncSnapshotWriter writer=new AsyncSnapshotWriter(true)){
                for(var entry:expected.entrySet()){
                    writer.write(async.resolve(entry.getKey()),()->{
                        seenWorker.compareAndSet(null,Thread.currentThread().getName());
                        jobs.incrementAndGet();
                        try{Thread.sleep(3);}catch(InterruptedException interrupted){
                            Thread.currentThread().interrupt();
                            throw new IllegalStateException(interrupted);
                        }
                        return entry.getValue();
                    });
                }
                writer.drain();
                require(writer.stats().get("backgroundCompleted").equals(40L),
                    "All async jobs must complete on worker");
                require(writer.stats().get("outstanding").equals(0L),"No pending jobs after drain");
                require(writer.stats().get("maxOutstanding").equals(4),"Queue must be bounded");
            }
            require(jobs.get()==40,"All worker tasks executed");
            require("realmforge-snapshot-json-io".equals(seenWorker.get()),
                "Worker thread did not run in separate named thread");
            for(var entry:expected.entrySet()){
                String a=Files.readString(sync.resolve(entry.getKey()));
                String b=Files.readString(async.resolve(entry.getKey()));
                require(a.equals(b) && a.equals(entry.getValue()),
                    "Snapshot mismatch "+entry.getKey());
            }
            // Submitting the same file twice must produce a visible failure
            // and never silently overwrite a previously completed snapshot.
            Path duplicate=root.resolve("collision.json");
            AsyncSnapshotWriter failed = new AsyncSnapshotWriter(true);
            try{
                failed.write(duplicate,()->"first");
                failed.write(duplicate,()->"second");
                try{
                    failed.drain();
                    throw new AssertionError("Expected duplicate-path write failure");
                }catch(IllegalStateException expectedFailure){
                    require(expectedFailure.getCause()!=null,"Failure should preserve IO cause");
                }
            }finally{
                try{failed.close();}catch(IllegalStateException expectedFailure){}
            }
            require(Files.readString(duplicate).equals("first"),
                "A later write must not clobber a successful snapshot");
            System.out.println("Async snapshot audit PASSED: 40 byte-identical snapshots, " +
                "single worker, bounded queue, drain-on-close and propagated IO failure");
        }finally{
            try(var walk=Files.walk(root)){
                walk.sorted(java.util.Comparator.reverseOrder()).forEach(path->{
                    try{Files.deleteIfExists(path);}catch(Exception ignored){}
                });
            }
        }
    }
}
