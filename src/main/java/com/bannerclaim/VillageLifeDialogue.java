package com.bannerclaim;

import java.util.SplittableRandom;

/** Personal voices for local geography, weather, old places and daily life.
 * Every place mentioned must first be observed by VillageLifeLore. */
final class VillageLifeDialogue {
    private VillageLifeDialogue() {}
    private static String say(SplittableRandom r, String... lines) {
        return lines[r.nextInt(lines.length)];
    }

    static String core(String theme, SplittableRandom r) {
        return switch (theme) {
            case "village_biome_desert" -> say(r,
                "This desert heat will wring the water from your bones. Keep to the shade when you can.",
                "You learn to love a cool cup of water living among these sands.",
                "Sand in my boots, sand in my bread. One day I'll find a place with grass.",
                "The desert has a beauty to it, mind you. Just don't ask me to walk it at noon.",
                "Some folk dream of distant castles. I dream of a roof that keeps the sun off.",
                "I don't mind the heat so much. It's the dust getting into everything that bothers me.");
            case "village_biome_badlands" -> say(r,
                "These red hills look like the earth was baked in a great oven.",
                "You can see the colour of the badlands on every boot that comes through here.",
                "The old stone out here has more shades of red than a dyer's cupboard.",
                "I wonder what lies beneath all that hard red earth. Best leave digging to braver folk.",
                "There are days the badlands look like another world entirely.");
            case "village_biome_savanna" -> say(r,
                "That dry grass whispers all day when the wind comes through the savanna.",
                "There's a certain grace to the acacia trees out here, all crooked against the sky.",
                "The sun sits heavy over these grasslands. A little shade is worth a king's ransom.",
                "I like the wide views here. You can see trouble coming before it reaches the door.",
                "Give me a good breeze and a patch of shade, and I could live here forever.");
            case "village_biome_prairie" -> say(r,
                "The prairie rolls on so far I sometimes forget the world has walls and mountains.",
                "I'd not trade these open skies for a chest of emeralds.",
                "Out here the wind has all the room it wants, and takes full advantage.",
                "Some folk can't bear the emptiness of the prairie. I call it breathing room.",
                "There's something comforting about grass as far as you can see.",
                "If I had my way, I'd build a little home where the prairie meets the horizon.");
            case "village_biome_plains" -> say(r,
                "These open fields make a person think there's time for everything.",
                "I'd rather look out over the meadows than stare at a stone wall all day.",
                "A good patch of grass, a bit of sunlight, and a warm meal. What else is there?",
                "The wind rolls through the fields like it has somewhere important to be.",
                "If I ever leave this village, I'll miss the sight of the open land most.");
            case "village_biome_cherry" -> say(r,
                "The cherry blossoms make even an ordinary morning feel like a festival.",
                "Those pink petals get everywhere. I've stopped trying to sweep them all away.",
                "I sometimes think the cherry groves are too lovely to belong to this world.",
                "If I were a poet, I'd never lack for words among these blossoms.",
                "A quiet walk beneath the cherry trees can mend a sour mood.");
            case "village_biome_jungle" -> say(r,
                "In this jungle, even the trees seem to be climbing over one another.",
                "I can hardly tell where the vines end and the forest begins.",
                "The jungle air sticks to you like wet cloth. Still, there's life in every branch.",
                "I'd sooner lose a purse than lose my way in those green thickets.",
                "Every rustle in the jungle sounds important until you get used to it.");
            case "village_biome_swamp" -> say(r,
                "The marsh has a way of swallowing a good boot before you've had breakfast.",
                "I know the smell of swamp water better than I know my own cooking.",
                "Some people fear the mist over these wetlands. I just fear stepping into a deep puddle.",
                "A dry pair of socks is a luxury in these marshes.",
                "The swamp is peaceful enough if you don't mind the mud and the buzzing.");
            case "village_biome_snow" -> say(r,
                "The snow makes the world look clean, right up until you have to shovel it.",
                "I'd give a fine emerald for a warm hearth on a morning like this.",
                "Cold country teaches you two things: mend your coat and never waste firewood.",
                "The snowfields are lovely from a window. Less lovely when you're walking through them.",
                "Some nights the cold creeps under the door like an unwelcome guest.");
            case "village_biome_taiga" -> say(r,
                "Those spruce trees stand like old sentries. I wonder what they've watched over the years.",
                "I love the smell of the woods here, especially when the air is sharp and cold.",
                "A walk among the pines clears the head, so long as you know your way back.",
                "The spruce forest always seems to have another secret path.",
                "Give me a warm coat and a quiet trail through these woods.");
            case "village_biome_forest" -> say(r,
                "The woods are full of little paths that don't appear on any map.",
                "I used to think the forest was quiet. Then I started listening.",
                "If trees could tell stories, these woods would keep us here all winter.",
                "I like the shade beneath the branches. The roads out in the open feel too exposed.",
                "There's always a new patch of green to discover beyond the last tree.");
            case "village_biome_mountains" -> say(r,
                "These hills make you earn every step, but the view is worth the climb.",
                "I'd sooner carry a sack of wheat than climb that slope twice in one day.",
                "The mountains have a way of making a person feel very small.",
                "A mountain path is no place to hurry. Learned that lesson the hard way.",
                "There's a kind of peace in looking down from the high country.");
            case "village_biome_coast" -> say(r,
                "The sea air gets into everything. I don't think my clothes will ever smell of anything else.",
                "You can stand by the shore all day and never hear the same wave twice.",
                "The coast makes me dream of places beyond the water, though I'd rather sleep in my own bed.",
                "I like the sound of the waves. It's the thought of sailing that unsettles me.",
                "There's always something to watch where the land gives way to the sea.");
            case "village_biome_river" -> say(r,
                "The river never stops to listen, no matter how much a person has to say.",
                "I'd miss the sound of running water if I lived far from this river.",
                "Every road seems to find a river eventually. Trouble is, not every road finds a bridge.",
                "There's something restful about watching the water go by.",
                "If I had a whole day to waste, I'd spend it beside the river.");
            case "village_biome_sea" -> say(r,
                "All that water, and not a drop you'd want in your drinking cup.",
                "I could stare at the open sea until the sun went down.",
                "I wonder how many shores lie beyond the horizon. Enough for a lifetime of stories, I expect.",
                "The sea is a fine neighbour until the weather turns foul.");
            case "village_biome_mushroom" -> say(r,
                "Those giant mushrooms make a person feel as small as a beetle.",
                "I never thought I'd live somewhere the mushrooms were taller than a house.",
                "The mushroom fields are peculiar, but they've grown on me. Forgive the expression.",
                "I keep expecting the mushrooms to start telling stories of their own.");
            case "village_biome_nether" -> say(r,
                "A person must be made of sterner stuff to call these burning wastes home.",
                "I've seen enough of this red gloom to last me several lifetimes.",
                "If I ever find a patch of green grass again, I may never leave it.");
            case "village_biome_end" -> say(r,
                "The emptiness here makes even a whisper sound like a great declaration.",
                "I'd never thought I'd miss the ordinary noise of a village so much.",
                "There's a strange beauty in these lonely islands, though I wouldn't call them welcoming.");
            case "village_biome_countryside" -> say(r,
                "Funny how a place starts to feel like home after enough mornings in it.",
                "Every bit of land has its own character. You just have to spend time with it.",
                "I don't know what lies beyond the next hill, but I do know where my bed is.",
                "I reckon there's more to this countryside than any map can tell you.");
            case "village_nearby" -> say(r,
                "I've half a mind to move out toward the {h}. A change of scenery might do me good.",
                "Have you wandered as far as the {h}? I'd like to see those lands for myself.",
                "You can reach the {h} without wandering too far. Some days I think I'd rather wake up there.",
                "The land changes beyond our village, out toward the {h}. I find that comforting somehow.",
                "If I had the time, I'd walk out to the {h} and see what sort of home a person could make there.",
                "It's a wide world. The {h} lie close enough to tempt me, but home keeps calling.",
                "A traveller ought to see the {h} at least once, don't you think?");
            case "village_weather_rain" -> say(r,
                "Rain again! At least the fields won't be thirsty today.",
                "You can keep your adventures. I'd rather be under a roof until this rain passes.",
                "Hear that patter? That's the sound of a good excuse to stay indoors.",
                "A wet cloak is a miserable companion, I tell you.",
                "I don't mind a little rain. It's the muddy boots afterward that try my patience.",
                "Well, the sky's watering the land for us today.");
            case "village_weather_thunder" -> say(r,
                "By the old stones, that thunder has a voice like a giant's drum.",
                "I wouldn't stand beneath a lonely tree while the sky's carrying on like this.",
                "A storm like this makes even the stoutest roof feel a little thin.",
                "There's thunder overhead. I'll be keeping close to the hearth, thank you.",
                "The clouds are quarrelling louder than any two kings today.",
                "If the sky has a grievance, I wish it would settle it somewhere else.");
            case "village_weather_snow" -> say(r,
                "It's snowing out there. I hope you've a warm coat for the road.",
                "The sky's sending snow again. Best keep the hearth ready.",
                "Snow on the rooftops! Lovely to look at, less lovely to shovel.",
                "Those falling flakes make everything look softer than it is.",
                "If the snow keeps coming, I'll be staying close to home.");
            case "village_weather_dry" -> say(r,
                "There's foul weather beyond us, but not a drop is falling here.",
                "The wider sky looks troubled, yet the ground here stays dry.",
                "They've got rain in other parts, by the look of it. None for us just now.",
                "A storm may be abroad, but the clouds aren't giving us any rain.");
            case "village_weather_clear" -> say(r,
                "Fine clear skies at the moment. Makes a person want to wander.",
                "A sky like this is reason enough to step outside for a while.",
                "It's clear overhead just now. I hope it stays that way for the walk home.",
                "Not a storm above us at present. I'll take that small blessing.",
                "There's something cheerful about a clear sky, even on an ordinary day.");
            case "village_social_bread" -> say(r,
                "There's nothing in the world like warm bread after a long day.",
                "I always say a good meal can settle a quarrel faster than a judge.",
                "If I had an emerald for every time I've burned supper, I'd own a fine house by now.",
                "Do you ever find that bread tastes better when someone else made it?",
                "Some folk dream of gold. Me, I dream of a loaf that stays warm until evening.");
            case "village_social_home" -> say(r,
                "A little home and a dry roof. That's a kind of fortune kings forget about.",
                "I've thought of moving away, but then I remember how long it took to make this place feel like mine.",
                "You can travel a thousand roads and still miss the sound of your own door.",
                "One day I'll have a garden worth boasting about. For now, I'll settle for one that grows.",
                "People call it a small life. I call it a life I know how to live.");
            case "village_social_market" -> say(r,
                "Never buy the first thing you see at a market. That's how a purse grows light.",
                "I enjoy a good bargain almost as much as I enjoy telling someone about it.",
                "The price of a thing and the worth of it aren't always the same, you know.",
                "I'd sooner haggle over carrots than argue over kingdoms.",
                "If I could sell my opinions, I'd never want for emeralds.");
            case "village_social_road" -> say(r,
                "Every road promises something. Most of them promise sore feet.",
                "I've always wanted to see what's beyond the next bend. Never quite found the time.",
                "If you're travelling, take food and a spare pair of boots. That's all the wisdom I have.",
                "A road looks shorter when you're going somewhere you want to be.",
                "I reckon the world is made of roads and the stories folk bring back from them.");
            case "village_social_evening" -> say(r,
                "I like the hour when the work is done and the village grows quiet.",
                "There's a pleasure in sitting by the fire with nowhere else to be.",
                "If I could bottle the peace of a quiet evening, I'd never need another treasure.",
                "Some of the best tales begin after supper, when no one is in a hurry.",
                "I don't mind hard work. I just like knowing there's a warm bed waiting afterward.");
            case "village_social_chores" -> say(r,
                "There's always something that needs mending. That's how you know you're alive.",
                "I finished one chore and found three more waiting. They breed when no one's looking.",
                "One day I mean to sit still for an entire afternoon. One day.",
                "The trick to a good day's work is stopping before your back starts arguing.",
                "If you see me carrying another bucket, remind me I meant to rest today.");
            case "village_social_neighbours" -> say(r,
                "You learn a lot about people when you've shared a road with them for years.",
                "A kind word costs nothing, though some folk act as if it costs a fortune.",
                "I'd rather have a helpful neighbour than a rich one, given the choice.",
                "It's the little kindnesses that make a village worth coming home to.",
                "The trouble with living close together is everyone knows when you've burnt your supper.");
            case "village_social_travellers" -> say(r,
                "I like hearing travellers' tales. Saves me the trouble of getting blisters myself.",
                "Every traveller swears their road was the hardest. I expect they're all right in their own way.",
                "If you find a beautiful place out there, come back and tell me about it.",
                "The world must be terribly large, judging by how many stories people bring through.",
                "I've never been far, but I can listen to faraway tales all evening.");
            case "village_holding" -> say(r,
                "You know {h}? That's one of {a}'s holdings. I wonder what the folk inside its walls make of us.",
                "There's a place called {h} not far from here, flying {a}'s banner.",
                "Sometimes I think about the lives going on behind the walls at {h}.",
                "The holding at {h} belongs to {a}. A fine reminder that the wider world is never very far away.",
                "If you go by {h}, you'll be passing through land held by {a}.");
            case "landmark_ruined_portal" -> say(r,
                "That broken portal nearby gives me the shivers. Who built a doorway that leads nowhere now?",
                "I've wondered what the ruined portal looked like when it was whole. Perhaps best not to know.",
                "The old portal stones are still standing. I wouldn't care to guess what passed between them.",
                "Some ruins are merely old. That broken portal makes me wonder about stranger things.",
                "If those ruined portal stones could speak, I think I'd rather not hear their story.");
            case "landmark_desert_pyramid" -> say(r,
                "That old pyramid among the sands must have taken a great many hands to raise.",
                "I wonder whose name was once spoken inside the desert pyramid. The stones aren't telling.",
                "The pyramid stands there as if the desert itself had grown corners.",
                "Some places make you think of kings long forgotten. That pyramid is one of them.");
            case "landmark_jungle_temple" -> say(r,
                "There's a temple hidden among the jungle growth. I wonder what prayers its stones once heard.",
                "The jungle temple looks like the forest is trying to take it back.",
                "I'd be careful wandering those old temple halls. Old places have a habit of surprising people.",
                "Whoever raised that jungle temple knew how to build for the ages.");
            case "landmark_ancient_city" -> say(r,
                "The ancient city beneath these lands makes our village feel very young indeed.",
                "I wonder what voices once filled those deep city streets. There's no way to ask the stones.",
                "They call it an ancient city, and I believe them. The very thought makes my lantern feel small.",
                "There are old streets far below. I prefer the roads that still see daylight.");
            case "landmark_trail_ruins" -> say(r,
                "There are old ruins along the trail. Someone had a life there long before ours.",
                "I like to imagine who walked those ruined paths when the stones were new.",
                "The trail ruins make me wonder how many homes the earth has swallowed over time.",
                "Every broken wall on that old trail was once someone's whole world.");
            case "landmark_shipwreck" -> say(r,
                "There's a wrecked ship nearby. I wonder how far it sailed before the journey ended.",
                "That shipwreck has a story in every broken plank, if only wood could talk.",
                "I don't like to think of the weather that brought that vessel to ruin.",
                "A ship on the bottom is a sad sight. All those journeys that never reached their end.");
            case "landmark_mineshaft" -> say(r,
                "Those abandoned mine tunnels make me think of pickaxes and long, dark days.",
                "I wonder what the miners hoped to find when they first opened those shafts.",
                "There's an old mineshaft not far away. I'd sooner keep both feet above ground.",
                "The earth keeps its own history in those old tunnels.");
            case "landmark_pillager_outpost" -> say(r,
                "There's a pillager outpost in these parts. I don't like the look of it.",
                "An outpost flying pillager colours is no neighbour I'd invite to supper.",
                "I keep an eye on the road with that pillager tower nearby.",
                "I wouldn't go strolling toward the pillagers' outpost just for the scenery.");
            case "landmark_woodland_mansion" -> say(r,
                "That great mansion in the woods looks like it keeps more secrets than a royal court.",
                "I wonder who thought to build such a grand house so deep among the trees.",
                "There's a woodland mansion nearby. Too many dark windows for my taste.",
                "If that mansion has a tale to tell, I suspect it isn't a cheerful one.");
            case "landmark_stronghold" -> say(r,
                "There's an old stronghold beneath these lands. Imagine the hands that laid those stones.",
                "I wonder what the builders of that buried stronghold were trying to keep out.",
                "The old stronghold makes me think there are whole chapters of history under our feet.",
                "I'd like to hear the tale of that underground fortress. From a safe chair, mind you.");
            case "landmark_trial_chambers" -> say(r,
                "Those buried trial chambers sound like the sort of place where courage gets tested.",
                "I wonder who built the trial chambers and what they meant to prove.",
                "The trial chambers are old stone and unanswered questions. That's enough for me.",
                "If you visit those chambers, I'd advise keeping your wits close at hand.");
            case "landmark_igloo" -> say(r,
                "There's a little igloo out there. Makes you appreciate how clever a shelter can be.",
                "An igloo may be small, but I'd not turn down a roof in a snowstorm.",
                "I wonder who first thought to build a home from snow itself.",
                "That igloo makes the cold country seem a little more welcoming.");
            case "landmark_swamp_hut" -> say(r,
                "There's a hut out in the swamp. You'd have to be fond of solitude to live there.",
                "I wouldn't care to spend a night in that lonely swamp hut.",
                "That hut in the marsh looks like the start of a strange old tale.",
                "Some folk choose grand halls. Whoever built that swamp hut chose quiet and mud.");
            case "landmark_ocean_ruin" -> say(r,
                "There are ruins under the water nearby. I wonder what they looked like before the sea claimed them.",
                "The drowned stones make me think of streets no one walks anymore.",
                "I wouldn't mind seeing those ocean ruins, if only I could breathe underwater.",
                "There's a whole forgotten story beneath the waves, I expect.");
            case "landmark_ocean_monument" -> say(r,
                "That monument out at sea is a sight to make a person forget their supper.",
                "I wonder what sort of builders dreamed up a monument beneath the waves.",
                "There's a great ocean monument nearby. I'll admire it from dry land, thank you.",
                "The sea holds stranger architecture than any village I've seen.");
            case "landmark_bastion" -> say(r,
                "That ruined bastion looks like the sort of fortress even fire couldn't quite finish.",
                "I wonder what stories those broken bastion walls might tell.",
                "There's an old bastion in these parts. Best admire it from a safe distance.");
            case "landmark_fortress" -> say(r,
                "Those fortress walls have seen things I'd rather not imagine.",
                "I wonder who first laid the stones of that forbidding fortress.",
                "A fortress is a strange thing. Built for safety, yet it makes everyone think of danger.");
            case "landmark_end_city" -> say(r,
                "That strange city among the End islands looks like a dream someone forgot to wake from.",
                "I wonder who could call such a lonely city home.",
                "Those towers in the End make even a grand castle seem ordinary.");
            default -> "";
        };
    }
}
