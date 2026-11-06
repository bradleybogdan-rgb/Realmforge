package com.bannerclaim;
import java.util.HashSet;
import java.util.Set;

public final class EverydayDialogueAudit {
    private static void require(boolean test,String description){
        if(!test)throw new AssertionError(description);
    }
    public static void main(String[] args){
        String[] kinds={"mob","animal","place","break","open","theft","villager"};
        Set<String> samples=new HashSet<>();
        for(String kind:kinds){
            Set<String> perKind=new HashSet<>();
            for(int i=0;i<500;i++){
                String line=VillageMomentPhrases.action(kind,"Azure Titan",i%10+1,false,i);
                require(!line.contains("{thing}")&&!line.contains("{lower}")&&!line.contains("{count}"),"unresolved placeholder "+kind);
                require(!line.isBlank(),"empty line "+kind);
                perKind.add(line);samples.add(line);
            }
            require(perKind.size()>=7,"too little variety "+kind+" "+perKind.size());
        }
        for(String kind:new String[]{"weapon","armor","item"}){
            Set<String> lines=new HashSet<>();
            for(int i=0;i<100;i++)lines.add(VillageMomentPhrases.equipment(kind,"Modded Sunblade",i,false));
            require(lines.size()>=7,"equipment variety "+kind);
            samples.addAll(lines);
        }
        for(String kind:new String[]{"biome","rain","storm","dry","cold","hot"}){
            Set<String> lines=new HashSet<>();
            for(int i=0;i<100;i++)lines.add(VillageMomentPhrases.environment(kind,"Redwood Highlands",i));
            require(lines.size()>=5,"environment variety "+kind);
            samples.addAll(lines);
        }
        for(int i=0;i<100;i++){
            String line=VillageMomentPhrases.carried("Moonstone Bricks",64+i,i);
            require(line.contains("moonstone bricks")||line.contains("Moonstone Bricks"),"modded item name lost");
            samples.add(line);
        }
        require(!VillageMomentPhrases.action("theft","chest",1,true,1).isBlank(),"theft response");
        System.out.println("PASS: "+samples.size()+" distinct grounded dialogue samples, modded names and placeholder checks");
    }
}
