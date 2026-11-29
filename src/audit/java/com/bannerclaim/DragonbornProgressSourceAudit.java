package com.bannerclaim;

import java.nio.file.Files;
import java.nio.file.Path;

/** Source-contract audit: verifies optional discovery/cooldown persistence and gates. */
public final class DragonbornProgressSourceAudit {
    private static long assertions;
    private static void check(boolean ok,String name){
        assertions++;if(!ok)throw new AssertionError(name);
    }
    private static String read(String path)throws Exception{return Files.readString(Path.of(path));}
    public static void main(String[] args)throws Exception{
        String p=read("src/main/java/com/bannerclaim/ascendancy/progression/Progress.java");
        String r=read("src/main/java/com/bannerclaim/ascendancy/progression/DragonbornProgressRules.java");
        String g=read("src/main/java/com/bannerclaim/ascendancy/progression/DragonbornGraph.java");
        String build=read("build.gradle");
        check(p.contains("dragonDiscoveries"),"Progress discovery set");
        check(p.contains("lastDragonBreathTick"),"Progress breath tick");
        check(p.contains("DragonbornGraph.knownDiscovery(key)"),"known clue validation");
        check(p.contains("DragonbornProgressRules.canDiscover"),"discovery gate");
        check(p.contains("DragonbornProgressRules.rewardPoints"),"bounded points reward");
        check(p.contains("tag.getList(\"dragonDiscoveries\",8)"),"load list");
        check(p.contains("DragonbornProgressRules.MAX_DISCOVERIES"),"load/save cap");
        check(p.contains("DragonbornProgressRules.validStoredDiscovery(key)"),"load/save key bound");
        check(p.contains("tag.put(\"dragonDiscoveries\",dragonClues)"),"save list");
        check(p.contains("tag.putLong(\"lastDragonBreathTick\",lastDragonBreathTick)"),"save cooldown");
        check(p.contains("DragonbornProgressRules.canUnlockGenericSkill(primary)"),"purchase gate");
        check(p.contains("DragonbornProgressRules.canSelectArchetype(primary)"),"archetype gate");
        check(r.contains("MAX_DISCOVERIES = 64"),"rule capacity");
        check(r.contains("MAX_DISCOVERY_KEY_LENGTH = 64"),"rule key length");
        check(r.contains("MAX_POINTS = 100000"),"rule point cap");
        check(g.contains("knownDiscovery(String key)"),"graph discovery API");
        check(build.contains("auditDragonbornProgressRules"),"rules task wired");
        check(build.contains("auditDragonbornProgressSource"),"source task wired");
        check(build.contains("tasks.named('check')"),"check wiring");
        System.out.println("Dragonborn progress source audit passed: "+assertions+" assertions");
    }
}
