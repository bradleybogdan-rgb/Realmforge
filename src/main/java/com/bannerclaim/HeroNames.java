package com.bannerclaim;

import java.util.*;
import net.minecraft.util.RandomSource;

/** Fantasy name traditions for all primary kingdom identities. */
final class HeroNames {
    private record Pool(String[] first,String[] last){}
    private static Pool pool(String first,String last){return new Pool(first.split(" "),last.split(" "));}
    private static final Map<String,Pool> POOLS=Map.ofEntries(
        Map.entry("merchant_republic",pool("Samira Idris Amara Zahir Nadia Khalil Leyla Farid Yasmin Azra","Almar Nadir Sahir Farzan Rimal Zahari Daryan Veyran")),
        Map.entry("military_dictatorship",pool("Varek Draven Katerin Soren Rask Mira Torik Branna Doran Veska","Ironhand Steelward Blackhelm Grimwatch Harrow Voss Hardwick Redshield")),
        Map.entry("feudal_monarchy",pool("Aldric Elira Cedric Brenna Rowan Isolde Gareth Edric Tessa Elaine","Ashford Hartwell Westbrook Thornfield Oakheart Merrick Briarwood Stoneward")),
        Map.entry("imperial_dominion",pool("Darius Valeria Cassian Lucia Marcus Aurelia Titus Sabina Nerva Livia","Valerius Corvin Marcellus Aurelius Severin Varro Flavian Varric")),
        Map.entry("warrior_confederacy",pool("Eira Torven Astrid Rurik Freya Hakon Sigrid Sten Yrsa Bjorn","Wolfsson Frostborn Stormhelm Ravenholt Bearclaw Northwind Stonefist Ironbough")),
        Map.entry("theocracy",pool("Seren Elias Amity Solan Celene Ruel Miriel Avelin Tarian Ilyra","Dawnward Lightwell Suncrest Whitethorn Gracewood Goldveil Everlight Brightwater")),
        Map.entry("aristocratic_oligarchy",pool("Lucien Eveline Octavian Rosalin Alaric Vivienne Bastian Celestine Emric Adeline","Vaelmont Silvermere Ashcourt Delacrest Rosewick Goldmere Highcourt Ravenscourt")),
        Map.entry("tribal_coalition",pool("Kael Yara Fenna Torra Bran Orin Runa Nala Eirik Kora","Oakfang Reedwalker Elkborn Riverstone Mossclaw Ashroot Flintbrow Wildwood")),
        Map.entry("free_cities_league",pool("Maren Tomas Lenna Ansel Petra Davin Marta Loren Elin Joren","Bridgewell Greenmarket Fairbrook Crosswater Bellwright Northgate Copperfield Brookmere")),
        Map.entry("militant_order",pool("Galen Maera Osric Elowen Trist Bram Ysra Roland Alis Godric","Oathward Shieldhart Steelcross Ironvigil Wardstone Graymantle Valorcrest Truehelm")),
        Map.entry("expansionist_empire",pool("Aurelian Vesta Decian Nerissa Caius Talia Maxen Drusa Lucan Vesna","Dawnmarch Redcrown Stormbanner Farreach Sunblade Ironmarch Eaglecrest Flameward")),
        Map.entry("isolationist_realm",pool("Eldrin Nerys Thalen Sylva Faelan Ivara Arlen Lyra Oren Sella","Stillwater Deepwood Mistvale Hiddenbrook Frostmere Hollowhill Quietpine Moonveil"))
    );
    private static final Set<String> USED=new HashSet<>();
    static void remember(String name){if(!name.isBlank())USED.add(name);}
    static void clear(){USED.clear();}
    static String generate(String type,RandomSource random){
        Pool p=POOLS.getOrDefault(type,POOLS.get("feudal_monarchy"));
        String name="";
        for(int i=0;i<256;i++){
            name=p.first[random.nextInt(p.first.length)]+" "+p.last[random.nextInt(p.last.length)];
            if(USED.add(name))return name;
        }
        for(int suffix=2;;suffix++)if(USED.add(name+" "+suffix))return name+" "+suffix;
    }
    private HeroNames(){}
}
