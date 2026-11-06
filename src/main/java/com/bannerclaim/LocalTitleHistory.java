package com.bannerclaim;
import java.util.*;
import net.minecraft.nbt.*;

/** Local case records, separate from preserved lifetime deeds and world notoriety. */
final class LocalTitleHistory {
    static final long FADE_DAYS=180;
    static final class Mark {
        String criterion,realm,village,subject;int count;long last;
        Mark(String c,String r,String v,String s,int n,long d){criterion=c;realm=r;village=v;subject=s;count=n;last=d;}
    }
    record Pardon(long version,int notoriety) {}
    final Map<String,Mark> marks=new LinkedHashMap<>();
    final Map<String,Long> versions=new HashMap<>(),serviceDay=new HashMap<>();
    final Map<String,Integer> service=new HashMap<>(),serviceUsed=new HashMap<>();
    final Map<String,Pardon> pardons=new HashMap<>();
    static String place(String realm,String village){return realm+"@"+village;}
    static String key(String criterion,String realm,String village){return criterion+"|"+place(realm,village);}
    void record(String criterion,String realm,String village,String subject,int amount,long today){
        if(criterion.startsWith("boss:")||amount<=0)return;
        String key=key(criterion,realm,village);Mark mark=marks.get(key);if(mark==null){if(marks.size()>=512)return;mark=new Mark(criterion,realm,village,subject,0,today);marks.put(key,mark);}
        if(DeedTitles.criminalCriterion(criterion))mark.count=effective(mark,today).count();
        mark.count=(int)Math.min(Integer.MAX_VALUE,(long)mark.count+amount);mark.subject=subject;mark.last=today;
        if(DeedTitles.criminalCriterion(criterion)){String place=place(realm,village);versions.put(place,versions.getOrDefault(place,0L)+1);}
    }
    DeedTitles.Progress effective(Mark mark,long today){
        var progress=new DeedTitles.Progress(mark.count,mark.subject);var title=DeedTitles.earned(mark.criterion,progress);
        if(title==null)return DeedTitles.criminalCriterion(mark.criterion)&&today-mark.last>=FADE_DAYS?new DeedTitles.Progress(0,mark.subject):progress;
        if(!title.criminal())return progress;
        int faded=(int)Math.min(6,Math.max(0,today-mark.last)/FADE_DAYS);int rank=Math.max(0,title.rank()-faded);
        return faded==0?progress:DeedTitles.progressAtRank(mark.criterion,mark.subject,rank);
    }
    boolean pardoned(String realm,String village,int notoriety){
        String place=place(realm,village);Pardon pardon=pardons.get(place);
        return pardon!=null&&pardon.version==versions.getOrDefault(place,0L)&&notoriety<=pardon.notoriety;
    }
    void clear(String realm,String village,int notoriety){
        String place=place(realm,village);
        marks.values().stream().filter(m->m.realm.equals(realm)&&m.village.equals(village)&&DeedTitles.criminalCriterion(m.criterion)).forEach(m->m.count=0);
        if(!pardons.containsKey(place)&&pardons.size()>=512)pardons.remove(pardons.keySet().iterator().next());
        pardons.put(place,new Pardon(versions.getOrDefault(place,0L),notoriety));service.put(place,0);
    }
    boolean serve(String realm,String village,long today,int required){
        if(required<0)return false;String place=place(realm,village);if(!service.containsKey(place)&&service.size()>=512)return false;
        if(serviceDay.getOrDefault(place,Long.MIN_VALUE)!=today){serviceDay.put(place,today);serviceUsed.put(place,0);}
        int used=serviceUsed.getOrDefault(place,0);if(used>=5)return false;
        serviceUsed.put(place,used+1);service.put(place,required>0?Math.min(1000,service.getOrDefault(place,0)+1):0);return true;
    }
    CompoundTag save(){
        CompoundTag tag=new CompoundTag();ListTag records=new ListTag();
        for(Mark mark:marks.values()){CompoundTag n=new CompoundTag();n.putString("criterion",mark.criterion);n.putString("realm",mark.realm);n.putString("village",mark.village);n.putString("subject",mark.subject);n.putInt("count",mark.count);n.putLong("last",mark.last);records.add(n);}tag.put("marks",records);
        ListTag places=new ListTag();Set<String> keys=new HashSet<>(versions.keySet());keys.addAll(service.keySet());keys.addAll(pardons.keySet());
        for(String key:keys){CompoundTag n=new CompoundTag();n.putString("place",key);n.putLong("version",versions.getOrDefault(key,0L));n.putInt("service",service.getOrDefault(key,0));n.putLong("serviceDay",serviceDay.getOrDefault(key,Long.MIN_VALUE));n.putInt("serviceUsed",serviceUsed.getOrDefault(key,0));Pardon pardon=pardons.get(key);if(pardon!=null){n.putLong("pardonVersion",pardon.version);n.putInt("pardonNotoriety",pardon.notoriety);}places.add(n);}tag.put("places",places);return tag;
    }
    static LocalTitleHistory load(CompoundTag tag){
        LocalTitleHistory result=new LocalTitleHistory();for(Tag raw:tag.getList("marks",Tag.TAG_COMPOUND)){
            if(result.marks.size()>=512)break;CompoundTag n=(CompoundTag)raw;Mark mark=new Mark(n.getString("criterion"),n.getString("realm"),n.getString("village"),n.getString("subject"),Math.max(0,n.getInt("count")),n.getLong("last"));result.marks.put(key(mark.criterion,mark.realm,mark.village),mark);
        }
        for(Tag raw:tag.getList("places",Tag.TAG_COMPOUND)){
            if(result.versions.size()>=512)break;CompoundTag n=(CompoundTag)raw;String key=n.getString("place");result.versions.put(key,n.getLong("version"));result.service.put(key,Math.max(0,Math.min(1000,n.getInt("service"))));result.serviceDay.put(key,n.getLong("serviceDay"));result.serviceUsed.put(key,Math.max(0,Math.min(5,n.getInt("serviceUsed"))));if(n.contains("pardonVersion"))result.pardons.put(key,new Pardon(n.getLong("pardonVersion"),Math.max(0,Math.min(100,n.getInt("pardonNotoriety")))));
        }return result;
    }
}
