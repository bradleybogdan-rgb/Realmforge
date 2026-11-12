package com.bannerclaim.ascendancy.lich;

import com.google.gson.Gson;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

public final class LichDesign {
    public record Choice(String title,String description) {}
    public record Skill(String id,String title,String description,String path,List<Choice> modulations,List<Choice> tertiaries) {
        public String key(){return "lich_"+id;}
    }
    public record Path(String id,String title,String description,List<String> skills) {}
    public record Finish(String id,String title,String color) {}
    public record Catalogue(List<Skill> skills,List<Path> paths,List<Finish> finishes) {}
    public static final Catalogue CATALOGUE=load();
    private static final Map<String,Skill> SKILLS=CATALOGUE.skills().stream()
            .collect(Collectors.toUnmodifiableMap(Skill::id,Function.identity()));

    private static Catalogue load(){
        try(var stream=LichDesign.class.getResourceAsStream("/assets/bannerclaim/lich/design.json")){
            if(stream==null)throw new IllegalStateException("Lich catalogue missing");
            return new Gson().fromJson(new InputStreamReader(stream,StandardCharsets.UTF_8),Catalogue.class);
        }catch(java.io.IOException e){throw new IllegalStateException("Unable to load Lich catalogue",e);}
    }
    public static Skill skill(String id){return SKILLS.get(id);}
    private LichDesign(){}
}
