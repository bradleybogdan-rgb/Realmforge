package com.bannerclaim;

import java.util.Arrays;
import java.util.Locale;
import java.util.Set;

/**
 * One canonical heraldic identity for a kingdom's diplomacy, physical regiment
 * markers and placeable standard. Existing legacy identifiers are NOT migrated:
 * they continue loading with the same stable names. New editor choices are
 * validated compact values, not arbitrary client-side texture paths.
 */
final class Heraldry {
    private Heraldry() {}
    static final String[] DEVICES={"lion","tower","falcon","stag","sun","moon","oak","sword",
        "dragon","crown","wolf","star"};
    static final String[] FIELDS={"crimson","azure","verdant","sable"};
    static final String[] QUICKSTART={"saharim","greenwarden","eastfold","grukmar","khazrad",
        "aeloria","mournhollow","ashenreach"};
    static final String[] IDS=new String[56];
    static final String[] COLORS={"white","orange","magenta","light_blue","yellow","lime",
        "pink","gray","light_gray","cyan","purple","blue","brown","green","red","black"};
    static final String[] LAYOUTS={"plain","split","quartered","cross","diagonal","chevron"};
    static {
        int i=0;for(String device:DEVICES)for(String field:FIELDS)IDS[i++]=field+"_"+device;
        for(String name:QUICKSTART)IDS[i++]=name;
    }

    record Design(String device,String field,String charge,String trim,String layout){
        String id(){return "custom:"+device+":"+field+":"+charge+":"+trim+":"+layout;}
    }
    static boolean contains(String[] options,String value){return Arrays.asList(options).contains(value);}
    static boolean valid(String id){
        if(id==null)return false;
        if(HeraldryStudioRecipe.isStudioId(id))return HeraldryStudioRecipe.decode(id)!=null;
        for(String choice:IDS)if(choice.equals(id))return true;
        return parseCustom(id)!=null;
    }
    private static Design parseCustom(String id){
        if(!id.startsWith("custom:")||id.length()>120)return null;
        String[] parts=id.split(":",-1);
        if(parts.length!=6||!contains(DEVICES,parts[1])||!contains(COLORS,parts[2])
            ||!contains(COLORS,parts[3])
            ||(!"none".equals(parts[4])&&!"gold".equals(parts[4])
                &&!contains(COLORS,parts[4]))
            ||!contains(LAYOUTS,parts[5]))return null;
        return new Design(parts[1],parts[2],parts[3],parts[4],parts[5]);
    }
    static Design design(String id){
        if(id!=null&&HeraldryStudioRecipe.isStudioId(id)){
            HeraldryStudioRecipe.Recipe r=HeraldryStudioRecipe.decode(id);
            if(r!=null){
                String symbol="lion";
                int color=0xFFFFFF;
                for(HeraldryStudioRecipe.Layer layer:r.layers())if(layer.kind()==HeraldryStudioRecipe.STAMP){
                    if(contains(DEVICES,layer.asset())){symbol=layer.asset();color=layer.color();break;}
                }
                return new Design(symbol,nearestColor(r.fieldColor()),nearestColor(color),
                    "none".equals(r.trim())?"none":nearestColor(r.trimColor()),"plain");
            }
        }
        Design custom=id==null?null:parseCustom(id);
        if(custom!=null)return custom;
        if(valid(id)){
            int pos=id.indexOf('_');
            if(pos>0){
                String field=switch(id.substring(0,pos)){
                    case "crimson"->"red";
                    case "azure"->"blue";
                    case "verdant"->"green";
                    default->"black";
                };
                return new Design(id.substring(pos+1),field,"white","gold","plain");
            }
            int index=Arrays.asList(QUICKSTART).indexOf(id);
            String device=DEVICES[Math.floorMod(index*3+2,DEVICES.length)];
            String field=new String[]{"red","green","blue","black","purple","cyan","white","gray"}[Math.floorMod(index,8)];
            return new Design(device,field,"white","gold","plain");
        }
        return new Design("lion","red","white","gold","plain");
    }
    static String defaultFor(String kingdom){
        String normalized=kingdom.toLowerCase(Locale.ROOT).replaceFirst("^npc:","");
        for(String name:QUICKSTART)if(name.equals(normalized))return name;
        return IDS[Math.floorMod(kingdom.hashCode(),DEVICES.length*FIELDS.length)];
    }
    static String name(String id){
        if(!valid(id))return "Unknown heraldry";
        if(HeraldryStudioRecipe.isStudioId(id))return "Custom layered standard";
        Design d=design(id);
        return pretty(d.field())+" "+pretty(d.device())
            +("plain".equals(d.layout())?"":" / "+pretty(d.layout()));
    }
    static String pretty(String s){return Character.toUpperCase(s.charAt(0))
        +s.substring(1).replace('_',' ');}
    /** Closest vanilla dye for the compatibility banner when given 24-bit colors. */
    private static String nearestColor(int rgb){
        String closest="white";long best=Long.MAX_VALUE;
        for(String name:COLORS){
            int value=rgb(name);int dr=((rgb>>16)&255)-((value>>16)&255);
            int dg=((rgb>>8)&255)-((value>>8)&255),db=(rgb&255)-(value&255);
            long d=dr*dr*3L+dg*dg*4L+db*db*2L;
            if(d<best){best=d;closest=name;}
        }
        return closest;
    }
    /** Stable sRGB palette usable by both banner renderer and preview code. */
    static int rgb(String color){
        return switch(color){
            case "white"->0xF9FFFE;case "orange"->0xF9801D;
            case "magenta"->0xC74EBD;case "light_blue"->0x3AB3DA;
            case "yellow"->0xFED83D;case "lime"->0x80C71F;
            case "pink"->0xF38BAA;case "gray"->0x474F52;
            case "light_gray"->0x9D9D97;case "cyan"->0x169C9C;
            case "purple"->0x8932B8;case "blue"->0x3C44AA;
            case "brown"->0x835432;case "green"->0x5E7C16;
            case "red"->0xB02E26;case "black"->0x1D1D21;
            case "gold"->0xE5B85F;
            default->0xFFFFFF;
        };
    }
}
