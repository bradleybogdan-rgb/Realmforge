package com.bannerclaim;

/** Stable heraldic IDs retained for saved kingdom identities and banner-pattern data. */
final class Heraldry {
    private Heraldry() {}
    static final String[] DEVICES={"lion","tower","falcon","stag","sun","moon","oak","sword","dragon","crown","wolf","star"};
    static final String[] FIELDS={"crimson","azure","verdant","sable"};
    static final String[] QUICKSTART={"saharim","greenwarden","eastfold","grukmar","khazrad","aeloria","mournhollow","ashenreach"};
    static final String[] IDS=new String[56];
    static {
        int i=0;for(String device:DEVICES)for(String field:FIELDS)IDS[i++]=field+"_"+device;
        for(String name:QUICKSTART)IDS[i++]=name;
    }
    static boolean valid(String id){for(String choice:IDS)if(choice.equals(id))return true;return false;}
    static String defaultFor(String kingdom){
        String normalized=kingdom.toLowerCase(java.util.Locale.ROOT).replaceFirst("^npc:","");
        for(String name:QUICKSTART)if(name.equals(normalized))return name;
        return IDS[Math.floorMod(kingdom.hashCode(),DEVICES.length*FIELDS.length)];
    }
    static String name(String id){if(!valid(id))return "Unknown heraldry";
        int idx=id.indexOf('_');
        if(idx<0)return Character.toUpperCase(id.charAt(0))+id.substring(1);
        String a=id.substring(0,idx),b=id.substring(idx+1);
        return Character.toUpperCase(a.charAt(0))+a.substring(1)+" "+Character.toUpperCase(b.charAt(0))+b.substring(1);
    }
}
