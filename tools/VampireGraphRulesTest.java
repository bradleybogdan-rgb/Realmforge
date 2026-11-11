package com.bannerclaim.ascendancy.progression;

import java.util.List;

/** Bloodweb II topology and exclusivity smoke test (not the old 2,650-node Pass10 test).
 * The more extensive 212-case suite is in tools/VampireBloodwebV2Test.java.
 */
public final class VampireGraphRulesTest {
  private static int checks;
  private static void require(boolean yes,String reason){checks++;if(!yes)throw new AssertionError(reason);}
  private static Progress vampire(String path,String... skills){
    Progress p=new Progress();p.primary="vampire";p.archetype=path;p.points=200;p.unlocked.addAll(List.of(skills));return p;
  }
  public static void main(String[] args){
    VampireGraph.validate();
    require(VampireGraph.nodes().size()==840,"exactly 840 purchasable ranks and nodes");
    Progress p=vampire("nightstalker");
    require(VampireGraph.check(p,"predators_leap").isEmpty(),"leap accessible");
    p.unlocked.add("predators_leap");
    require(!VampireGraph.check(p,"hunt_mark").isEmpty(),"rival skill sealed");
    require(VampireGraph.check(p,"mod_predators_leap__wall_latch").isEmpty(),"wall latch accessible");
    p.unlocked.add("mod_predators_leap__wall_latch");
    require(!VampireGraph.check(p,"mod_predators_leap__target_pounce").isEmpty(),"only one modifier");
    require(VampireGraph.check(p,"aug_predators_leap__duration_1").isEmpty(),"tertiary diamond rank one");
    require(!VampireGraph.check(p,"aug_predators_leap__duration_2").isEmpty(),"sequential upgrade required");
    require(!VampireGraph.check(p,"bs_throne_of_veins").isEmpty(),"foreign Ascendancy locked");
    require(VampireGraph.check(p,"ns_no_witnesses").isEmpty(),"all three own Ascendancy paths reachable");
    System.out.println("PASS: "+checks+" Bloodweb II progression smoke assertions");
  }
}
