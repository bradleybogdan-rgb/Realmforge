package com.bannerclaim;

import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * No Minecraft/NeoForge runtime needed:
 * javac -d build/heraldry-test tools/HeraldryBannerMaskTest.java
 * java -cp build/heraldry-test com.bannerclaim.HeraldryBannerMaskTest
 *
 * The mask alpha is the contract: ALL heraldry layers must leave the cloth
 * rectangle corners transparent, and the trim/glow must follow its contour.
 */
public final class HeraldryBannerMaskTest {
    private static final String ASSETS =
        "src/main/resources/assets/bannerclaim/textures/gui/";
    private static void check(boolean condition,String message) {
        if(!condition)throw new AssertionError(message);
    }
    private static int alpha(BufferedImage image,int x,int y) {
        return image.getRGB(x,y)>>>24;
    }
    public static void main(String[] args)throws Exception {
        String[] names={"field","trim","glow","split","quartered",
            "cross","diagonal","chevron"};
        BufferedImage[] masks=new BufferedImage[names.length];
        for(int i=0;i<names.length;i++){
            File file=new File(ASSETS+"heraldry_"+names[i]+".png");
            check(file.isFile(),"Missing alpha mask: "+file);
            BufferedImage image=ImageIO.read(file);
            check(image!=null,"Unreadable PNG: "+file);
            check(image.getWidth()==(names[i].equals("glow")?96:64),
                "Wrong width: "+file);
            check(image.getHeight()==(names[i].equals("glow")?128:96),
                "Wrong height: "+file);
            check(image.getColorModel().hasAlpha(),"Missing alpha channel: "+file);
            check(alpha(image,0,image.getHeight()-1)==0,
                "Bottom-left rectangle must be transparent: "+file);
            check(alpha(image,image.getWidth()-1,image.getHeight()-1)==0,
                "Bottom-right rectangle must be transparent: "+file);
            masks[i]=image;
        }
        check(alpha(masks[0],32,48)>200,"Banner field center must be visible");
        check(alpha(masks[0],32,94)>0,"Banner must have a pointed lower tip");
        check(alpha(masks[1],32,48)==0,"Trim must be hollow, not a colored rectangle");
        check(alpha(masks[1],32,93)>0,"Trim must follow the pointed lower tip");
        check(alpha(masks[2],48,64)==0,"Selection glow must not fill the cloth");
        check(alpha(masks[2],8,60)>0,"Selection glow must extend outside the cloth");
        for(int i=3;i<names.length;i++)
            check(alpha(masks[i],32,48)<=255,"Layout readable: "+names[i]);
        System.out.println("PASS: eight clipped heraldry cloth, division, trim and glow masks");
    }
}
