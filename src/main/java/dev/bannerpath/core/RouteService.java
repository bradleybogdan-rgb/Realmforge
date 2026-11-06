package dev.bannerpath.core;

import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;
import static dev.bannerpath.core.Grid.Pos;

/** Server-thread API with bounded workers/queue; all callbacks run in drain() on server thread. */
public final class RouteService implements AutoCloseable {
    /** revision MUST change when sampled terrain changes; region identifies a specific immutable snapshot area. */
    public record Key(String dimension, String region, long revision, Pos start, Pos goal, int step, int drop, int budget) {}
    public record Result(Key key, RouteFinder.Route route) {}
    private final ThreadPoolExecutor executor;
    private final ConcurrentLinkedQueue<Runnable> completions=new ConcurrentLinkedQueue<>();
    private final Map<Key,List<Consumer<Result>>> pending=new HashMap<>(); // server thread only
    private final LinkedHashMap<Key,Result> cache=new LinkedHashMap<>(128,0.75f,true){
        @Override protected boolean removeEldestEntry(Map.Entry<Key,Result> eldest){return size()>256;}
    };
    private long rejected, submitted, cacheHits, coalesced;
    public RouteService(int threads,int queueLimit){
        executor=new ThreadPoolExecutor(Math.max(1,Math.min(4,threads)),Math.max(1,Math.min(4,threads)),0,TimeUnit.MILLISECONDS,
            new ArrayBlockingQueue<>(Math.max(1,queueLimit)),r->{Thread t=new Thread(r,"BannerPath-route");t.setDaemon(true);return t;},new ThreadPoolExecutor.AbortPolicy());
    }
    /** Returns false on overload: caller may retry later. Never touches live world state. */
    public boolean request(Key key,Grid snapshot,Consumer<Result> callback){
        Result hit=cache.get(key);if(hit!=null){cacheHits++;callback.accept(hit);return true;}
        List<Consumer<Result>> callbacks=pending.get(key);
        if(callbacks!=null){callbacks.add(callback);coalesced++;return true;}
        pending.put(key,new ArrayList<>(List.of(callback)));
        try {
            executor.execute(()->{
                RouteFinder.Route route=null;
                try{route=RouteFinder.find(snapshot,key.start(),key.goal(),key.budget(),key.step(),key.drop());}
                catch(Throwable ignored) { /* failed request will be retried by the owner */ }
                RouteFinder.Route completed=route;
                completions.add(()->{
                    List<Consumer<Result>> waiting=pending.remove(key);
                    if(completed==null||waiting==null)return;
                    Result result=new Result(key,completed);
                    // Don't cache a failed or partial route: terrain may be incomplete.
                    if(completed.reached())cache.put(key,result);
                    for(Consumer<Result> cb:waiting)cb.accept(result);
                });
            });
            submitted++;return true;
        }catch(RejectedExecutionException ex){pending.remove(key);rejected++;return false;}
    }
    public void drain(int max){for(int i=0;i<max;i++){Runnable r=completions.poll();if(r==null)break;r.run();}}
    public Stats stats(){return new Stats(submitted,cacheHits,coalesced,rejected,executor.getQueue().size(),pending.size(),cache.size());}
    public record Stats(long submitted,long cacheHits,long coalesced,long rejected,int queued,int pending,int cached){}
    public void invalidate(){cache.clear();}
    @Override public void close(){executor.shutdownNow();completions.clear();pending.clear();cache.clear();}
}
