package com.bannerclaim;
public class FormationRulesTest{
 static void eq(double got,double expected,String label){if(Math.abs(got-expected)>0.0001)throw new AssertionError(label+" got="+got);}
 public static void main(String[] args){
  eq(RegimentFormationRules.incoming("shield_wall",true,false,true,false,true),.1,"shield wall projectiles");
  eq(RegimentFormationRules.incoming("shield_wall",false,true,true,false,true),.1,"shield wall explosion");
  eq(RegimentFormationRules.incoming("shield_wall",true,false,true,false,false),1,"unqualified wall");
  eq(RegimentFormationRules.incoming("pike_hedge",false,false,true,false,true),.6,"pike front");
  eq(RegimentFormationRules.incoming("schiltron",false,false,false,true,true),.7,"schiltron");
  eq(RegimentFormationRules.incoming("loose_order",false,true,false,false,true),.6,"loose blast");
  eq(RegimentFormationRules.outgoing("wedge",false,false,true),1.25,"wedge charge");
  eq(RegimentFormationRules.outgoing("volley_line",true,false,false),1.2,"volley ranged");
  eq(RegimentFormationRules.speed("shield_wall"),.65,"shield speed");
  System.out.println("PASS: formation combat and movement modifiers");
 }
}
