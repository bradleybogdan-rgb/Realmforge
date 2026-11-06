package com.bannerclaim;

import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Presentation only: identity keys used for ownership and relations stay unchanged. */
final class KingdomNames {
    private static final Pattern INTERNAL=Pattern.compile("(?<![A-Za-z0-9_])(?:bc_[0-9a-fA-F]{12}|npc:[A-Za-z0-9_-]+)(?![A-Za-z0-9_])");
    static String rewrite(String text,Function<String,String> lookup){
        Matcher matcher=INTERNAL.matcher(text);StringBuilder result=new StringBuilder();
        while(matcher.find())matcher.appendReplacement(result,Matcher.quoteReplacement(lookup.apply(matcher.group())));
        matcher.appendTail(result);return result.toString();
    }
    static String playerName(Function<String,String> scoreboardName,String key,java.util.Map<String,String> remembered){
        String name=scoreboardName.apply(key);
        if(name!=null){remembered.put(key,name);return name;}
        return remembered.get(key);
    }
    private KingdomNames() {}
}
