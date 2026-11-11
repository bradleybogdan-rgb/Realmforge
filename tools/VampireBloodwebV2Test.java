import java.util.*;
import com.bannerclaim.ascendancy.progression.*;
public class VampireBloodwebV2Test {
  static int checks=0;
  static void yes(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
  static void buy(Progress p,String id){String reason=VampireGraph.check(p,id);yes(reason.isEmpty(),"Unexpected gate for "+id+": "+reason);p.unlocked.add(id);}
  static void denied(Progress p,String id,String expected){String why=VampireGraph.check(p,id);yes(why.contains(expected),"Expected "+expected+" for "+id+", got "+why);}
  public static void main(String[] argv){
    VampireGraph.validate();
    yes(VampireWebDesign.SKILLS.size()==30,"all skills");
    yes(VampireGraph.nodes().size()==840,"840 server nodes");
    yes(VampireGraph.nodes().stream().filter(n->n.kind()==VampireGraph.Kind.ABILITY).count()==15,"15 core skills");
    yes(VampireGraph.nodes().stream().filter(n->n.kind()==VampireGraph.Kind.ASCENDANCY).count()==15,"15 asc skills");
    yes(VampireGraph.nodes().stream().filter(n->n.kind()==VampireGraph.Kind.MODIFIER).count()==90,"90 modifiers");
    yes(VampireGraph.nodes().stream().filter(n->n.kind()==VampireGraph.Kind.TERTIARY).count()==720,"720 rank nodes");
    Progress p=new Progress();
    p.primary="vampire";
    p.points=50000;
    for(String branch:List.of("predation","domination","bloodcraft","monstrosity","shadow")){
      var choices=VampireWebDesign.SKILLS.stream().filter(s->s.archetype().isEmpty()&&s.branch().equals(branch)).toList();
      yes(choices.size()==3,"3 skills per branch");
      buy(p,choices.get(0).id());denied(p,choices.get(1).id(),"one skill");denied(p,choices.get(2).id(),"one skill");
    }
    yes(VampireGraph.sharedPowerCount(p.unlocked)==5,"five shared skill choices");
    var leap=VampireWebDesign.skill("predators_leap");
    buy(p,leap.modifiers().get(0).id());
    denied(p,leap.modifiers().get(1).id(),"one behavioral modifier");
    denied(p,leap.modifiers().get(2).id(),"one behavioral modifier");
    for(int f=0;f<2;f++)for(int rank=1;rank<=4;rank++)buy(p,VampireAugments.id(leap.id(),leap.tertiaries().get(f).id(),rank));
    yes(VampireGraph.selectedFamilies(p.unlocked,leap.id())==2,"two selected families");
    for(int f=2;f<6;f++)denied(p,VampireAugments.id(leap.id(),leap.tertiaries().get(f).id(),1),"already has two tertiary");
    yes(VampireAugments.level(p.unlocked,"predators_leap","tempo")==4,"four rank diamond");
    yes(VampireAugments.level(p.unlocked,"mesmerize","tempo")==0,"no global stat leakage");
    yes(VampireAugments.cooldown(p.unlocked,"predators_leap",100)==80,"20% per skill recovery");
    denied(p,"ns_no_witnesses","Requires Ascendancy");
    p.archetype="nightstalker";
    for(var s:VampireWebDesign.SKILLS)if(s.archetype().equals("nightstalker")){
       buy(p,s.id());buy(p,s.modifiers().get(0).id());
       buy(p,VampireAugments.id(s.id(),"control",1));buy(p,VampireAugments.id(s.id(),"force",1));
    }
    denied(p,"bs_covenant_2","Requires Ascendancy");
    for(var s:VampireWebDesign.SKILLS) {
      yes(s.modifiers().size()==3,s.id()+" three mods");yes(s.tertiaries().size()==6,s.id()+" six tertiaries");
      for(var m:s.modifiers())yes(!m.effect().trim().isEmpty(),m.id()+" authored description");
    }
    yes(VampireLegacyRefunds.cost("ns_no_witnesses")==5,"legacy accurate refund");
    yes(VampireLegacyRefunds.cost("aug_ns_no_witnesses__tempo_3")==1,"legacy rank refund");
    System.out.println("PASS: "+checks+" v2 topology / gating / independent tertiary / migration-cost assertions");
  }
}
