package com.bannerclaim;
import java.util.List;
public final class HoldingMapVisibilityTest {
    public static void main(String[] args) {
        List<HoldingMapVisibility.Observer> own = List.of(
            new HoldingMapVisibility.Observer("minecraft:overworld",0,0,128),
            new HoldingMapVisibility.Observer("minecraft:the_nether",200,200,192),
            new HoldingMapVisibility.Observer("minecraft:overworld",1000,1000,256));
        check(HoldingMapVisibility.detects(own,"minecraft:overworld",120,0),"player detection");
        check(!HoldingMapVisibility.detects(own,"minecraft:overworld",129,0),"player radius outside");
        check(HoldingMapVisibility.detects(own,"minecraft:overworld",1100,1000),"regiment sight");
        check(!HoldingMapVisibility.detects(own,"minecraft:overworld",1900,1000),"no remote global reveal");
        check(!HoldingMapVisibility.detects(own,"minecraft:the_end",200,200),"dimension isolation");
        check(HoldingMapVisibility.detects(own,"minecraft:the_nether",200,390),"other dimension spotter");
        check(HoldingMapVisibility.detectsArea(own,"minecraft:overworld",110,260,-20,20),
            "wide claim discovered from its nearby edge");
        check(!HoldingMapVisibility.detectsArea(own,"minecraft:overworld",150,260,-20,20),
            "wide claim outside sight");
        check(!HoldingMapVisibility.detectsArea(own,"minecraft:the_end",-5,5,-5,5),
            "wide claim in another dimension stays hidden");
        check(!HoldingMapVisibility.detectsCurrentDimension(List.of(new int[]{0,0,128}),160,0),"NPC construction no fixed 512 radius");
        check(HoldingMapVisibility.detectsCurrentDimension(List.of(new int[]{0,0,128}),120,0),"NPC construction sight radius");
        System.out.println("Holding map visibility range and dimension tests passed");
    }
    private static void check(boolean result, String label) { if (!result) throw new AssertionError(label); }
}
