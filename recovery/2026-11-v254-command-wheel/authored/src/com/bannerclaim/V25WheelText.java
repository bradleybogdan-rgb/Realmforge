package com.bannerclaim;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/** Consistent text layout in normal GUI pixels, not 2048px texture pixels. */
public final class V25WheelText {
    private V25WheelText() {}

    private static void centered(GuiGraphics g,Font font,String text,int x,int y,int color,float maxWidth) {
        if(text==null || text.isEmpty())return;
        int width=font.width(text);
        float scale=width>maxWidth && width>0 ? maxWidth/width : 1f;
        PoseStack pose=g.pose();
        pose.pushPose();
        pose.translate(x,y,0);
        pose.scale(scale,scale,1f);
        g.drawCenteredString(font,text,0,-4,color);
        pose.popPose();
    }

    public static void entry(GuiGraphics g,Font f,String label,int x,int y,int cx,int cy,int color,float px) {
        double dx=x-cx,dy=y-cy;
        double radius=Math.hypot(dx,dy);
        if(radius>229*px) {
            double angle=Math.toDegrees(Math.atan2(dy,dx));
            float maxArc=Math.max(30f,(float)(2*radius*Math.sin(Math.toRadians(18))*.86));
            arc(g,f,label,cx,cy,(float)radius,angle,color,maxArc);
        } else {
            inner(g,f,label,x,y,color,Math.max(25f,112f*px));
        }
    }

    public static void heading(GuiGraphics g,Font f,String label,int x,int y,int cx,int cy,int color,float px) {
        float max=Math.abs(y-cy)<64*px?142f*px:Math.max(142f,590f*px);
        centered(g,f,label,x,y,color,max);
    }

    /** For inner commands, attempt two balanced lines, then shrink-to-fit. */
    public static void inner(GuiGraphics g,Font f,String text,int x,int y,int color,float maxWidth) {
        if(text==null)return;
        int width=f.width(text);
        if(width<=maxWidth){centered(g,f,text,x,y,color,maxWidth);return;}
        int split=balancedSplit(f,text);
        if(split<=0){centered(g,f,text,x,y,color,maxWidth);return;}
        String a=text.substring(0,split),b=text.substring(split+1);
        centered(g,f,a,x,y-6,color,maxWidth);
        centered(g,f,b,x,y+6,color,maxWidth);
    }
    private static int balancedSplit(Font f,String txt){
        int best=-1;int score=Integer.MAX_VALUE;
        for(int i=1;i<txt.length()-1;i++)if(txt.charAt(i)==' '){
            int imbalance=Math.abs(f.width(txt.substring(0,i))-f.width(txt.substring(i+1)));
            if(imbalance<score){score=imbalance;best=i;}
        }
        return best;
    }

    /**
     * Gold button lettering follows a true text arc at the button radius. Rotations flip
     * their reading direction on the lower half of the wheel, so no glyph is upside down.
     */
    public static void arc(GuiGraphics g,Font f,String label,int centerX,int centerY,
                           float radius,double angleDeg,int color,float availableArc) {
        if(label==null || label.isEmpty() || radius<8)return;
        int total=f.width(label);
        if(total<=0)return;
        float scale=total>availableArc ? availableArc/total:1f;
        double rad=Math.toRadians(angleDeg);
        double tangent=angleDeg+90;
        tangent=((tangent+180)%360+360)%360-180;
        boolean reversed=tangent>90 || tangent < -90;
        double uprightTangent=reversed ? tangent+(tangent>90?-180:180):tangent;
        double sign=reversed?-1:1;
        int advance=0;
        for(int i=0;i<label.length();i++) {
            String ch=label.substring(i,i+1);
            int w=f.width(ch); if(w<=0)continue;
            double offset=(advance+w*0.5-total*0.5)*scale/radius;
            double at=rad+sign*offset;
            int x=(int)Math.round(centerX+radius*Math.cos(at));
            int y=(int)Math.round(centerY+radius*Math.sin(at));
            // Positive GuiGraphics Z rotation points down on the right, matching screen-space arcs.
            double orientation=uprightTangent+Math.toDegrees(sign*offset);
            PoseStack pose=g.pose();pose.pushPose();
            pose.translate(x,y,0);
            pose.mulPose(Axis.ZP.rotationDegrees((float)orientation));
            pose.scale(scale,scale,1f);
            g.drawCenteredString(f,ch,0,-4,color);
            pose.popPose();
            advance+=w;
        }
    }
}
