package com.bannerclaim;

/** An immutable company observation, never a live tracking subscription. */
public record SpyPosition(String name,String dimension,int x,int y,int z) {
    private static final java.util.regex.Pattern LEGACY=java.util.regex.Pattern.compile(
        "^(.+?): ([a-z0-9_.-]+:[a-z0-9/._-]+) at (-?\\d+), (-?\\d+)(?: \\([^\\r\\n]*\\))?; \\d+ soldiers;.*$");
    /** Recover only archived company observations, never holding locations or fresh world data. */
    static java.util.List<SpyPosition> legacy(java.util.List<String> lines){
        java.util.List<SpyPosition> result=new java.util.ArrayList<>();
        for(String line:lines){
            var match=LEGACY.matcher(line);if(!match.matches())continue;
            try{
                int x=Integer.parseInt(match.group(3)),z=Integer.parseInt(match.group(4));
                if(Math.abs((long)x)>30000000||Math.abs((long)z)>30000000)continue;
                result.add(new SpyPosition(SpyRules.limited(match.group(1),120),match.group(2),x,64,z));
                if(result.size()>=256)break;
            }catch(NumberFormatException ignored){}
        }
        return java.util.List.copyOf(result);
    }
}
