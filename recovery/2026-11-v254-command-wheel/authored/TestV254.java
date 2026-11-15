import java.util.*;
import com.bannerclaim.V254TargetRules;
import com.bannerclaim.V251WheelLayout;
import com.bannerclaim.PatrolManager;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.nbt.CompoundTag;
public class TestV254 {
  public static void main(String[]args) {
    if(!V254TargetRules.classify("minecraft:creeper",MobCategory.MONSTER).equals("hostile"))throw new AssertionError();
    if(!V254TargetRules.classify("minecraft:wolf",MobCategory.CREATURE).equals("neutral"))throw new AssertionError();
    if(!V254TargetRules.classify("minecraft:cow",MobCategory.CREATURE).equals("peaceful"))throw new AssertionError();
    if(!V254TargetRules.defaultRule("hostile").equals("offensive"))throw new AssertionError();
    if(!V254TargetRules.defaultRule("neutral").equals("defensive"))throw new AssertionError();
    if(!V254TargetRules.defaultRule("peaceful").equals("ignore"))throw new AssertionError();
    PatrolManager.Patrol a=new PatrolManager.Patrol();a.v254TargetMode="custom";a.v254TargetRules=new CompoundTag();a.v254TargetRules.putString("minecraft:zombie","d");
    CompoundTag t=new CompoundTag();V254TargetRules.save(a,t);
    PatrolManager.Patrol b=new PatrolManager.Patrol();V254TargetRules.load(b,t);
    if(!b.v254TargetMode.equals("custom")||!b.v254TargetRules.getString("minecraft:zombie").equals("d"))throw new AssertionError("NBT round trip");
    if(V251WheelLayout.hoverCount("main")!=5||V251WheelLayout.sector("main")!=72||!V251WheelLayout.base("main").equals("base_5"))throw new AssertionError("5-way layout");
    if(V251WheelLayout.hoverCount("formation")!=8||V251WheelLayout.sector("formation")!=45)throw new AssertionError("submenus");
    System.out.println("PASS 12 profile categorization, NBT persistence and 5-way/submenu layout tests");
  }
}
