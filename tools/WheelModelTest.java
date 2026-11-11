package com.bannerclaim.ascendancy.client;

import java.util.List;

/** Pure Java smoke test; run with javac/java 21 without Minecraft runtime. */
public final class WheelModelTest {
    private static void test(boolean b,String msg) {if(!b)throw new AssertionError(msg);}
    public static void main(String[] args) {
        WheelModel vampire=new WheelModel();
        vampire.initialize(true,List.of("irons_spellbooks:fireball","irons_spellbooks:fire_breath"));
        test("class:feed".equals(vampire.at(0)),"Vampire skill default");
        test(WheelModel.VAMPIRE_POWERS.size()>24,"advanced powers remain available in slot editor");
        test("spell:irons_spellbooks:fireball".equals(vampire.at(8)),"Iron spells fill after Vampire defaults");
        test(!WheelModel.unlocked("class:heart_rupture","vampire",List.of()),"locked ability never active");
        test(WheelModel.unlocked("class:feed","vampire",List.of()),"feeding is baseline");
        test(WheelModel.unlocked("class:heart_rupture","vampire",List.of("heart_rupture")),"server unlock snapshot");
        test(!WheelModel.unlocked("class:feed","warlord",List.of()),"class restriction");
        test(!WheelModel.valid("spell:../../escape"),"invalid profile entry");
        vampire.cycle(8,List.of("class:feed","spell:irons_spellbooks:fireball"),1);
        test("empty".equals(vampire.at(8)),"slot edit cycles to deliberate empty");
        vampire.fillSpells(List.of("irons_spellbooks:fireball"));
        test("empty".equals(vampire.at(8)),"deliberately empty slot not autofilled");
        vampire.switchLoadout();test(WheelModel.TRAVEL.equals(vampire.activeLoadout()),"travel loadout");
        vampire.select("class:feed");test("class:feed".equals(vampire.selected()),"selected class");
        vampire.select("spell:irons_spellbooks:fireball");test("spell:irons_spellbooks:fireball".equals(vampire.selected()),"selected iron spell");
        test(vampire.at(25)==null,"out-of-bounds safe");
        test(WheelModel.valid("class:living_crucible"),"new advanced blood art accepted");
        test(WheelModel.valid("class:royal_tribute"),"new transfer blood art accepted");
        test(!WheelModel.unlocked("class:apex_pursuit","vampire",List.of()),"unowned specialization never quick-casts");
        WheelModel late=new WheelModel();late.initialize(false,List.of("irons_spellbooks:lightning_bolt"));
        test(late.at(0).startsWith("spell:"),"non-vampire gets Iron spells");
        late.initialize(true,List.of("irons_spellbooks:lightning_bolt"));
        test(late.vampireDefaultsAdded(),"late Vampire awakening populates class slots");
        test("spell:irons_spellbooks:lightning_bolt".equals(late.at(0)),"existing spell not overwritten");
        System.out.println("Ability wheel and Iron spell slots: tests passed");
    }
}
