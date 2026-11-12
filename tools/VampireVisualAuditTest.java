import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javax.imageio.ImageIO;

/**
 * Pure JDK / no NeoForge dependencies. Runs as part of 'gradlew check' and fails
 * if a sprite atlas is missing, a frame is blank, or a core skill loses its art.
 */
public final class VampireVisualAuditTest {
    private static int checks;
    private static void require(boolean condition,String message) {
        checks++;
        if(!condition)throw new AssertionError(message);
    }
    private static String text(String file)throws Exception {
        return Files.readString(Path.of(file));
    }
    private static BufferedImage atlas(String file,int width,int height,int frames)throws Exception {
        Path path=Path.of(file);
        require(Files.isRegularFile(path),"Missing texture atlas: "+file);
        BufferedImage image=ImageIO.read(path.toFile());
        require(image!=null && image.getWidth()==width && image.getHeight()==height,
                "Wrong texture atlas dimensions: "+file);
        int step=width/frames;
        for(int frame=0;frame<frames;frame++) {
            int visible=0;
            for(int y=0;y<height;y++)for(int x=frame*step;x<(frame+1)*step;x++)
                if(((image.getRGB(x,y)>>>24)&255)>=48)visible++;
            require(visible>=16,"Empty frame "+frame+" in "+file);
        }
        return image;
    }
    public static void main(String[] args)throws Exception {
        String art="src/main/java/com/bannerclaim/ascendancy/ability/VampireArtFx.java";
        String fx=text(art);
        List<String> skills=List.of("predators_leap","hunt_mark","mesmerize","borrowed_face",
                "body_possession","blood_drain","blood_sigils","heart_rupture",
                "monstrous_strength","bloodrush","mist_form","shadow_anchor");
        for(String skill:skills)
            require(fx.contains("\""+skill+"\""),"Missing art dispatch for "+skill);
        require(fx.contains("Math.min(12")||fx.contains("Math.max(3"),"Bound tether density");
        String bloodweb=text("src/main/java/com/bannerclaim/ascendancy/ability/VampireBloodwebRuntime.java");
        require(bloodweb.contains("foesNear(player,before"),"Shadow Anchor departure modifiers regressed");
        require(bloodweb.contains("VampireArtFx.mark("),"Hunt Brand must visibly persist");
        String advanced=text("src/main/java/com/bannerclaim/ascendancy/ability/VampireAdvanced.java");
        String maneuvers=text("src/main/java/com/bannerclaim/ascendancy/ability/VampireManeuvers.java");
        require(advanced.contains("VampireManeuvers.Art.SIGIL")&&maneuvers.contains("VampireArtFx.sigil("),
                "Blood Sigil target must retain its mobile rune");
        String abilities=text("src/main/java/com/bannerclaim/ascendancy/ability/VampireAbilities.java");
        require(abilities.contains("MIST_FORMS.put(")&&abilities.contains("VampireArtFx.mist("),
                "Mist Form must leave a visible moving trail");
        String effects=text("src/main/java/com/bannerclaim/ascendancy/client/VampireEffectsClient.java");
        require(effects.contains("RenderLevelStageEvent")&&effects.contains("ATLAS"),
                "FX atlas must be drawn in world space");
        atlas("src/main/resources/assets/bannerclaim/textures/entity/vampire_bat_swarm.png",256,64,4);
        atlas("src/main/resources/assets/bannerclaim/textures/entity/vampire_vfx_atlas.png",512,64,8);
        atlas("src/main/resources/assets/bannerclaim/textures/entity/vampire_techniques.png",512,64,8);
        System.out.println("Vampire visual audit passed: "+checks+
                " independent checks, 12 core arts, 20 transparent sprite frames.");
    }
}
