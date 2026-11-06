package com.bannerclaim;

/** Titles affect personal reception, without rewriting treaties or declaring wars. */
final class TitleReputationRules {
    static String reach(int renown,int notoriety){
        int fame=Math.max(renown,notoriety);
        return fame>=70?"Global":fame>=30?"Kingdom":"Local";
    }
    static int severityCap(java.util.Map<String,DeedTitles.Progress> deeds){
        long innocents=deeds.getOrDefault("civilian",new DeedTitles.Progress(0,"")).count();
        long theft=deeds.getOrDefault("theft",new DeedTitles.Progress(0,"")).count();
        long destruction=deeds.getOrDefault("vandalism",new DeedTitles.Progress(0,"")).count();
        long organized=Math.max(theft,destruction);
        long cruelty=innocents+deeds.getOrDefault("pet",new DeedTitles.Progress(0,"")).count()/2L
            +deeds.getOrDefault("golem",new DeedTitles.Progress(0,"")).count()/2L;
        return cruelty>=100||organized>=100000?100:cruelty>=25||organized>=25000?89:cruelty>=10||organized>=10000?69:cruelty>=5||organized>=1024?49:cruelty>0||organized>=256?29:14;
    }
    static DeedTitles.Title identity(int renown,int notoriety,boolean ruler,boolean cruel){
        int fame=Math.max(renown,notoriety);if(reach(renown,notoriety).equals("Local"))return null;
        int tier=fame>=90?4:fame>=70?3:fame>=50?2:1;
        String key,name;boolean criminal=notoriety>=30;
        if(renown>=30&&notoriety>=30){key="hybrid";name=fame>=70?"Dread Legend":"Dread Champion";}
        else if(criminal){key="infamy";name=fame>=90?"Terror of the Age":fame>=70?(cruel?"Dark Lord":"Crime Lord"):fame>=50?"Public Enemy":"Feared Outlaw";}
        else{key="hero";name=fame>=90?"Living Legend":fame>=70?(ruler&&notoriety<15?"Bright King":"Hero of the Age"):fame>=50?"Champion of the People":"Proven Champion";}
        return new DeedTitles.Title("legend:"+key,name,tier,400,criminal);
    }
    static int incidentReward(String criterion,int amount,long qualifyingUnits){
        if(qualifyingUnits<=0)return 0;
        return switch(criterion){case "civilian" -> 3;case "pet","golem" -> 2;case "theft" -> amount>=64?3:amount>=16?2:1;default -> 1;};
    }
    private TitleReputationRules() {}
}

