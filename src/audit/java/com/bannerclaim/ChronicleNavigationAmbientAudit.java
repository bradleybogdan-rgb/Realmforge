package com.bannerclaim;

import java.util.HashSet;
import java.util.Set;

/** Standalone checks for natural ambient variety; no Minecraft dependencies. */
public final class ChronicleNavigationAmbientAudit {
    public static void main(String[] args) {
        Set<String> lines=new HashSet<>();
        int referencesToPlayer=0;
        for(int i=0;i<3000;i++){
            String text=VillageSocialRules.ambientChatter(0,0,0,false,true,
                (long)i*0x9E3779B97F4A7C15L);
            lines.add(text);
            String lower=text.toLowerCase(java.util.Locale.ROOT);
            if(lower.contains("traveller")||lower.contains("visitor")||lower.contains("new face")
                ||lower.contains("newcomer")||lower.contains("recognize that"))referencesToPlayer++;
        }
        if(lines.size()<55)throw new AssertionError("Ambient dialogue too repetitive: "+lines.size());
        if(referencesToPlayer>500)throw new AssertionError("Ambient chatter too player-centric: "+referencesToPlayer);
        System.out.println("Ambient dialogue audit passed: "+lines.size()+
            " unique lines, "+referencesToPlayer+" / 3000 player-familiarity references");
    }
}
