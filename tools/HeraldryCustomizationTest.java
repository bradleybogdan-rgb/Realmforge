package com.bannerclaim;

import java.util.Arrays;

/** Run with: javac -d /tmp/realmforge-tests Heraldry.java HeraldryGlyphs.java
 * HeraldryCustomizationTest.java && java -cp /tmp/realmforge-tests
 * com.bannerclaim.HeraldryCustomizationTest
 */
public final class HeraldryCustomizationTest {
    private static void check(boolean value,String message){
        if(!value)throw new AssertionError(message);
    }
    public static void main(String[] args){
        check(Heraldry.IDS.length==56,"retained all original heraldry choices");
        for(String id:Heraldry.IDS){
            check(Heraldry.valid(id),"legacy ID valid: "+id);
            Heraldry.Design design=Heraldry.design(id);
            check(Arrays.asList(Heraldry.DEVICES).contains(design.device()),"legacy device resolved: "+id);
            check(Heraldry.valid(design.id()),"legacy can be edited: "+id);
        }
        String custom="custom:dragon:dark_blue:white:yellow:quartered";
        check(Heraldry.valid(custom),"full heraldry is valid");
        check(Heraldry.design(custom).id().equals(custom),"custom ID round-trips");
        check(Heraldry.design(custom).device().equals("dragon"),"charge retained");
        check(Heraldry.design(custom).layout().equals("quartered"),"field division retained");
        check(!Heraldry.valid("custom:dragon:evil:path:script:plain"),"arbitrary color/text rejected");
        check(!Heraldry.valid("custom:wolf:red:white:gold:unknown"),"unknown divisions rejected");
        check(!Heraldry.valid("custom:dragon:red:white:yellow"),"missing fields rejected");
        check(!Heraldry.valid("custom:lion:red:white:yellow:plain:extra"),"extra fields rejected");
        check(Heraldry.rgb("gold")==0xE5B85F,"legacy gold trim unchanged");
        check(HeraldryGlyphs.valid(),"all procedural charges are 9x9 bounded stencils");
        for(String device:Heraldry.DEVICES)
            check(HeraldryGlyphs.pixels(device).length==9,"charge available: "+device);
        System.out.println("Heraldry data and glyph validation passed");
    }
}
