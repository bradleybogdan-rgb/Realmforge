package com.bannerclaim;

import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/** Independent pure-Java golden test; no Minecraft runtime necessary. */
public final class HeraldryStudioRecipeTest {
    private static void check(boolean okay,String message){if(!okay)throw new AssertionError(message);}
    public static void main(String[] args){
        HeraldryStudioRecipe.Recipe lion=HeraldryStudioRecipe.starter();
        String id=HeraldryStudioRecipe.encode(lion);
        check(id.equals(HeraldryStudioRecipe.encode(HeraldryStudioRecipe.decode(id))),"canonical round-trip");
        check(Heraldry.valid(id),"new IDs supported in legacy identity flow");
        check(HeraldryStudioRecipe.decode(id).layers().getFirst().asset().equals("atelier_moonwolf"),"first layer persists");
        check(HeraldryStudioRecipe.decode(id).fieldColor()==0x8D1931,"24-bit RGB persisted");
        check(Heraldry.design(id).device().equals("lion"),"vanilla standard compatibility fallback");
        check(HeraldryStudioRecipe.decode(id.substring(0,id.length()-1))==null,"truncated code rejected");
        check(HeraldryStudioRecipe.decode(id+"!")==null,"invalid alphabet rejected");
        check(HeraldryStudioRecipe.decode("studio1:"+Base64.getUrlEncoder().withoutPadding()
            .encodeToString(new byte[]{2,0,0,0,0,0,0,0,0,0,0}))==null,"future version rejected");
        check(HeraldryStudioRecipe.decode("studio1:..") == null,"invalid base64 rejected");
        check(HeraldryStudioRecipe.decode("studio1:"+"x".repeat(4097))==null,"oversized code rejected");
        check(HeraldryStudioRecipe.fromHeraldry("crimson_lion").layers().size()==1,"legacy auto-upgrade");
        check(HeraldryStudioRecipe.fromHeraldry("custom:dragon:blue:white:gold:quartered")
            .layers().size()==2,"legacy division preserved");
        List<HeraldryStudioRecipe.Layer> all=new ArrayList<>();
        for(int i=0;i<HeraldryStudioRecipe.MAX_LAYERS;i++)all.add(new HeraldryStudioRecipe.Layer(
            i%2, i%2==0?HeraldryStudioRecipe.STAMPS[i]:HeraldryStudioRecipe.DRAWINGS[i%16],
            500,500,700,500,i*7-70,i*8192,true,false));
        HeraldryStudioRecipe.Recipe heavy=new HeraldryStudioRecipe.Recipe("swallowtail","brocade","gothic",0x123456,0xFEDCBA,all);
        String code=HeraldryStudioRecipe.encode(heavy);
        check(code.length()<1000,"24 layers remain compact");
        check(heavy.equals(HeraldryStudioRecipe.decode(code)),"24-layer full-fidelity roundtrip");
        // Old studio1 IDs remain identical; hardware is opt-in and canonical studio2.
        check(code.startsWith("studio1:"),"unmodified design retains legacy studio1 ID");
        HeraldryStudioRecipe.Hardware hardware=new HeraldryStudioRecipe.Hardware(
            "bronze","dragon","chains",0x745C3D,0xE5CBA7,140);
        HeraldryStudioRecipe.Recipe decorated=heavy.withHardware(hardware);
        String decoratedId=HeraldryStudioRecipe.encode(decorated);
        check(decoratedId.startsWith("studio2:"),"decorated design uses version 2");
        check(decorated.equals(HeraldryStudioRecipe.decode(decoratedId)),"hardware choices, scale, RGB persist");
        check(Heraldry.valid(decoratedId),"new hardware design participates in kingdom validation");
        check(Heraldry.design(decoratedId).device().equals("lion")
            || Heraldry.design(decoratedId).device().equals("dragon"),"new design has vanilla fallback");
        check(HeraldryStudioRecipe.decode(decoratedId.substring(0,decoratedId.length()-1))==null,
            "truncated hardware rejected");
        boolean invalidHardware=false;
        try{new HeraldryStudioRecipe.Hardware("script","dragon","loops",0,0,100);}
        catch(IllegalArgumentException expected){invalidHardware=true;}
        check(invalidHardware,"no arbitrary hardware asset paths");
        invalidHardware=false;
        try{new HeraldryStudioRecipe.Hardware("oak","dragon","loops",0,0,255);}
        catch(IllegalArgumentException expected){invalidHardware=true;}
        check(invalidHardware,"topper size limits enforced");
        boolean rejected=false;
        try{new HeraldryStudioRecipe.Layer(HeraldryStudioRecipe.STAMP,"../../script",500,500,400,400,0,0,true,false);}
        catch(IllegalArgumentException yes){rejected=true;}
        check(rejected,"arbitrary paths rejected");
        rejected=false;
        try{new HeraldryStudioRecipe.Recipe("square","linen","royal",0,0,
            new java.util.ArrayList<>(java.util.Collections.nCopies(25,all.getFirst())));}
        catch(IllegalArgumentException yes){rejected=true;}
        check(rejected,"layer count bounded");
        // V4: original index order is a wire-format compatibility guarantee.
        String[] oldStamps={"lion","dragon","wolf","stag","falcon","crown","sword","tower",
            "oak","sun","moon","star","raven","serpent","skull","axe","shield","fleur_de_lis",
            "laurel","rune","knotwork","rose","flame","anchor","hammer","spear","trident",
            "chalice","key","wing","griffin","horse","bear","phoenix","crown_spires","compass"};
        for(int i=0;i<oldStamps.length;i++)check(HeraldryStudioRecipe.STAMPS[i].equals(oldStamps[i]),
            "original encoded registry index preserved: "+oldStamps[i]);
        check(HeraldryStudioRecipe.APPROVED_STAMPS.length==40,"40 approved faction sigils");
        for(String approved:HeraldryStudioRecipe.APPROVED_STAMPS){
            check(HeraldryStudioRecipe.contains(HeraldryStudioRecipe.STAMPS,approved),"approved stamp registered: "+approved);
            HeraldryStudioRecipe.Layer layer=new HeraldryStudioRecipe.Layer(0,approved,500,470,700,600,0,0xF3D0A0,true,false);
            HeraldryStudioRecipe.Recipe next=lion.withLayers(List.of(layer));
            check(HeraldryStudioRecipe.approvedDesign(next),"approved design accepted: "+approved);
            check(HeraldryStudioRecipe.decode(HeraldryStudioRecipe.encode(next)).equals(next),"premium recipe roundtrip: "+approved);
        }
        check(!HeraldryStudioRecipe.approvedDesign(lion.withLayers(List.of(
            new HeraldryStudioRecipe.Layer(0,"sword",500,480,600,600,0,0xFFFFFF,true,false)))),
            "unreviewed legacy texture rejected for new kingdom save");
        System.out.println("Heraldry V7 audit: forty approved curated sigils, original wire indexes, premium-only save gate passed");
        System.out.println("Heraldry Studio recipe: legacy, exact RGB, layering, bounds and malicious ID audit passed");
    }
}
