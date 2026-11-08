package com.bannerclaim;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
/** Pure Java regression: casualties reduce actual slot footprint, unloads don't. */
public final class RegimentRosterMathTest {
    private static void check(boolean yes,String message){if(!yes)throw new AssertionError(message);}
    public static void main(String[] args){
        UUID a=new UUID(0,1),b=new UUID(0,2),c=new UUID(0,3),d=new UUID(0,4);
        List<UUID> original=List.of(a,b,c,d);
        var sorted=RegimentRosterMath.compact(original,Map.of(),Map.of(a,8,b,4,c,12,d,6),Set.of());
        check(sorted.equals(List.of(b,d,a,c)),"stable physical slot order");
        var alive=RegimentRosterMath.compact(original,Map.of(),Map.of(a,8,b,4,c,12,d,6),Set.of(b,c));
        check(alive.equals(List.of(d,a)),"confirmed casualties removed, survivors compact");
        check(RegimentRosterMath.compact(original,Map.of(),Map.of(),Set.of()).size()==4,
            "unloaded bodies aren't casualties");
        check(RegimentRosterMath.compact(List.of(a,b,d),Map.of(b,1,d,3,a,0),
                Map.of(),Set.of()).equals(List.of(a,b,d)),"old order restored");
        System.out.println("Regiment casualty-compaction tests passed");
    }
}
