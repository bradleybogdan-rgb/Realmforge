package com.bannerclaim;

import com.google.gson.JsonObject;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

/** Instrumented text drawing for Realmforge native screens. */
public final class LedgerUiStudioDraw {
    private LedgerUiStudioDraw(){}
    private static final LedgerUiLiveEditor EDITOR=LedgerUiLiveEditor.shared();
    private static String current(String id,String original){
        JsonObject o=EDITOR.properties(id);
        return LedgerUiLiveEditor.s(o,"label",original);
    }
    private static int render(GuiGraphics g,String site,Font font,String text,int x,int y,int tint,boolean shadow,Object original){
        if(!LedgerUiLiveEditor.supports(net.minecraft.client.Minecraft.getInstance().screen)){
            if(original instanceof Component c)return g.drawString(font,c,x,y,tint,shadow);
            if(original instanceof FormattedCharSequence seq)return g.drawString(font,seq,x,y,tint,shadow);
            return g.drawString(font,text,x,y,tint,shadow);
        }
        String id=EDITOR.textId(site);
        JsonObject o=EDITOR.registerText(id,text,x,y,font.width(text),9);
        String shown=current(id,text);
        int tx=x+number(o,"dx",0),ty=y+number(o,"dy",0);
        int color=number(o,"color",tint),scale=Math.max(50,Math.min(400,number(o,"scale",100)));
        String face=LedgerUiLiveEditor.s(o,"font","minecraft:default");
        boolean changed=!shown.equals(text)||!face.equals("minecraft:default");
        int layer=Math.max(-20,Math.min(20,number(o,"z",0)));
        if(scale!=100||layer!=0){g.pose().pushPose();g.pose().translate(tx,ty,layer*8f);g.pose().scale(scale/100f,scale/100f,1);tx=0;ty=0;}
        int result;
        if(changed){
            ResourceLocation fontId=ResourceLocation.tryParse(face);
            Component styled=Component.literal(shown);
            if(fontId!=null)styled=styled.copy().withStyle(s->s.withFont(fontId));
            result=g.drawString(font,styled,tx,ty,color,shadow);
        }else if(original instanceof Component c)result=g.drawString(font,c,tx,ty,color,shadow);
        else if(original instanceof FormattedCharSequence seq)result=g.drawString(font,seq,tx,ty,color,shadow);
        else result=g.drawString(font,shown,tx,ty,color,shadow);
        if(scale!=100||layer!=0)g.pose().popPose();
        return result;
    }
    private static int number(JsonObject o,String key,int fallback){try{return o.has(key)?o.get(key).getAsInt():fallback;}catch(Exception ex){return fallback;}}
    public static int drawString(GuiGraphics g,String site,Font f,String text,int x,int y,int color,boolean shadow){
        return render(g,site,f,text,x,y,color,shadow,text);
    }
    public static int drawString(GuiGraphics g,String site,Font f,Component text,int x,int y,int color,boolean shadow){
        return render(g,site,f,text.getString(),x,y,color,shadow,text);
    }
    public static int drawString(GuiGraphics g,String site,Font f,FormattedCharSequence text,int x,int y,int color,boolean shadow){
        // Formatting stays intact until a user explicitly replaces the text.
        return render(g,site,f,plain(text),x,y,color,shadow,text);
    }
    private static String plain(FormattedCharSequence text){
        StringBuilder sb=new StringBuilder();text.accept((index,style,cp)->{sb.appendCodePoint(cp);return true;});return sb.toString();
    }
    public static void drawCenteredString(GuiGraphics g,String site,Font f,String text,int x,int y,int color){
        drawString(g,site,f,text,x-f.width(text)/2,y,color,false);
    }
    public static void drawCenteredString(GuiGraphics g,String site,Font f,Component text,int x,int y,int color){
        drawString(g,site,f,text,x-f.width(text)/2,y,color,false);
    }
    public static void drawCenteredString(GuiGraphics g,String site,Font f,FormattedCharSequence text,int x,int y,int color){
        drawString(g,site,f,text,x-f.width(text)/2,y,color,false);
    }
}
