package com.bannerclaim;

import java.util.Locale;

/**
 * Pure text renderer for ordinary, observed village moments. These are NOT
 * renown feats, diplomacy changes, Chronicle discoveries, or invented events.
 * Names come from the actual registered blocks, entities and item stacks.
 */
final class VillageMomentPhrases {
    private VillageMomentPhrases() {}

    private static String pick(long seed, String... options) {
        return options[(int)Math.floorMod(mix(seed),options.length)];
    }
    private static long mix(long x) {
        x^=x>>>30;x*=0xbf58476d1ce4e5b9L;
        x^=x>>>27;x*=0x94d049bb133111ebL;
        return x^(x>>>31);
    }
    private static String clean(String name) {
        if(name==null||name.isBlank())return "that";
        String s=name.replace('\n',' ').replace('\r',' ').trim();
        return s.length()>75?s.substring(0,75):s;
    }
    private static String lower(String name) {return clean(name).toLowerCase(Locale.ROOT);}
    private static String fill(String line,String thing,int count) {
        return line.replace("{thing}",clean(thing))
            .replace("{lower}",lower(thing))
            .replace("{count}",Integer.toString(count));
    }

    static String action(String kind,String name,int count,boolean hostile,long seed) {
        String line=switch(kind) {
            case "mob" -> pick(seed,
                "I saw you deal with that {lower}. Thank you for keeping it away from our homes.",
                "That {lower} didn't last long once you arrived, did it?",
                "I heard the fighting outside. Was that a {lower} you brought down?",
                "Good riddance to that {lower}. I'd rather not have it wandering our streets.",
                "You handled that {lower} well. I was keeping my distance.",
                "Someone said you fought a {lower} nearby. I believe them now.",
                "I don't envy you having to face a {lower}. Glad it wasn't me.",
                "The village is a little quieter without that {lower} about.",
                "I saw the {lower} fall. That's one less danger on the road.",
                "You were quick with that {lower}. I barely had time to get indoors.",
                "I hope that's the last {lower} we see around here today.",
                "Well fought. A {lower} is not the sort of neighbour anyone wants.");
            case "animal" -> pick(seed,
                "I noticed you hunting {lower} nearby. Did you need provisions?",
                "Was that a {lower} you brought down? I hope none of it goes to waste.",
                "You were after a {lower}, I see. There's always something to find in these parts.",
                "That {lower} was just here a moment ago. Nature moves quickly.",
                "Hunting {lower}, are you? I hope the day's been worth the effort.",
                "I saw you take down a {lower}. That's a practical sort of work.",
                "A {lower} today? You certainly keep busy outside the village.",
                "Not everyone has the stomach for hunting. I saw what happened to that {lower}.");
            case "place" -> pick(seed,
                "You've been putting down {lower} nearby. Building something?",
                "I noticed all that {lower} going up. Is there a plan behind it?",
                "More {lower}? You've certainly been busy with your building.",
                "I keep seeing you place {lower}. Is it a house, or something grander?",
                "That's quite a bit of work you've done with {lower}.",
                "Are you planning to change the whole street with that {lower}?",
                "You have a builder's patience, I'll give you that. All that {lower} takes time.",
                "I saw you setting {lower} in place. I wonder what it'll look like finished.",
                "You've been building with {lower}, haven't you? The neighbours have noticed.",
                "If that's the start of a tower, I hope you brought enough {lower}.");
            case "break" -> pick(seed,
                "I saw you taking apart that {lower}. Everything all right?",
                "You've been breaking {lower} nearby. Making room for something new?",
                "What happened to the {lower} over there? I saw you working on it.",
                "That's a fair bit of {lower} you've pulled up.",
                "I hope you know what you're doing with that {lower}.",
                "You're changing the place one bit of {lower} at a time, aren't you?",
                "You were removing {lower} earlier. Renovations, perhaps?",
                "I noticed you clearing away {lower}. What are you making space for?");
            case "open" -> pick(seed,
                "Looking through a chest, were you? Hope you found what you needed.",
                "I noticed you checking that container. Looking for something in particular?",
                "A lot of folk keep their belongings close. Best be mindful of that chest.",
                "That chest caught your eye, did it?",
                "Were you looking for supplies in there?",
                "I saw you open that chest. I'd be careful with other people's things.",
                "There's a difference between looking and taking, you know.",
                "Not everything in a village chest is free for the taking.");
            case "theft" -> pick(seed,
                "I saw you take things from that chest. Those weren't yours.",
                "You can't just help yourself to what people keep in their chests!",
                "I noticed what you took. Don't expect everyone here to forget it.",
                "That was somebody's property. I saw you walk away with it.",
                "Put yourself in our place. How would you like a stranger emptying your chest?",
                "I was standing right here when you took those supplies.",
                "Taking from the village stores? That's a poor way to make friends.",
                "I hope you intend to make good on what you took.");
            case "villager" -> pick(seed,
                "I saw what you did. That was one of our own!",
                "Someone from this village is dead because of you.",
                "Stay away from us. I saw you strike down a villager.",
                "There are families here. How could you do that?",
                "You killed one of our neighbours. Don't expect a friendly word from me.",
                "I won't forget what happened here. None of us will.",
                "You brought violence into our own streets.",
                "You expect us to carry on talking after what you did?");
            default -> "";
        };
        if(hostile && (kind.equals("mob")||kind.equals("place")||kind.equals("break"))) {
            line=switch(kind) {
                case "mob" -> pick(seed^47L,
                    "I saw you fight that {lower}. Don't mistake my noticing for friendship.",
                    "That {lower} was dangerous. So are you, from what I've heard.",
                    "You killed a {lower} near here. That changes nothing between our banners.");
                case "place" -> pick(seed^49L,
                    "You've been placing {lower} in our streets. What are you planning?",
                    "I saw you building with {lower}. Don't think nobody's watching.",
                    "Keep your {lower} away from our homes, if you please.");
                default -> pick(seed^51L,
                    "I saw you breaking {lower}. You'd best have a reason.",
                    "Leave our {lower} alone. We have enough trouble already.",
                    "You think you can just pull up {lower} in our village?");
            };
        }
        if(count>=5 && kind.equals("mob") && !hostile)
            line=pick(seed^0xDEADBEEFL,
                "You've fought {lower} {count} times around here lately. That must have been exhausting.",
                "That's {count} encounters with {lower} near the village. People have noticed.",
                "I've counted {count} fights involving {lower} nearby. Thank you for helping.",
                "The road's safer after those {count} encounters with {lower}.");
        if(count>=5 && kind.equals("break"))
            line=hostile ? pick(seed^0xAB12L,
                "You've torn out {count} blocks of {lower} here. People are getting worried.",
                "That's {count} pieces of {lower} broken. Are you trying to leave us with nothing?")
                : pick(seed^0xAB13L,
                "You've cleared {count} pieces of {lower} around here. That's quite a renovation.",
                "I've watched you remove {lower} over and over. {count} blocks already!");
        if(count>=4 && kind.equals("open"))
            line=pick(seed^0xAB14L,
                "You've looked in that sort of container {count} times lately. Searching for something?",
                "Back to the chests again? That's {count} visits I've noticed.");
        if(count>=3 && kind.equals("theft"))
            line=pick(seed^0xAB15L,
                "We've seen you taking from stores {count} times. People are keeping count.",
                "That's {count} times you've helped yourself to our belongings. Enough!");
        if(count>=8 && kind.equals("place") && !hostile)
            line=pick(seed^0xBEEFL,
                "You've set down {count} blocks of {lower} around here. That's a proper project.",
                "{count} bits of {lower} placed already? You'll have a whole building before supper.",
                "That's {count} blocks of {lower} you've placed. What are you making?",
                "I keep seeing {lower} going up. {count} blocks so far, is it?");
        return fill(line,name,count);
    }

    static String carried(String name,int count,long seed) {
        return fill(pick(seed,
            "Are you trying to build a tower to the clouds with all that {lower}?",
            "{count} of {lower}? That's quite a load to carry around.",
            "What have you got planned for all that {lower}?",
            "I wouldn't want to carry {count} of {lower} all the way down the road.",
            "Is all that {lower} for a building, or are you trading it?",
            "You must have a use for {count} of {lower}. I won't pry.",
            "I've seen merchants travel with less {lower} than that.",
            "With {count} of {lower} in your pack, I hope you're not walking far.",
            "That's a remarkable amount of {lower}. Did you gather it yourself?",
            "You seem prepared for something, carrying {count} of {lower}.",
            "I hope you've a strong back, carrying all that {lower}.",
            "You could keep a market stall stocked with that much {lower}.",
            "If you're selling {lower}, you seem to have plenty to spare.",
            "I've never needed {count} of {lower} at once. What are you up to?",
            "Are you moving house? That would explain all the {lower}.",
            "I'd lose track of my belongings if I carried {count} of {lower}."),name,count);
    }
    static String equipment(String kind,String name,long seed,boolean hostile) {
        String line=switch(kind) {
            case "weapon" -> hostile ? pick(seed,
                "I see that {thing} in your hand. Keep it away from our people.",
                "That {thing} looks like trouble. Don't give us a reason to worry.",
                "You came armed with {thing}. I noticed.") : pick(seed,
                "That's an interesting {thing} you're carrying. Where did you find it?",
                "Is that {thing} your usual weapon, or something new?",
                "I've not seen many travellers carrying {thing} around here.",
                "That {thing} has seen some travelling, I imagine.",
                "Do you prefer that {thing} to other weapons?",
                "I hope you won't need to use that {thing} in the village.",
                "There's a story behind that {thing}, I expect.",
                "Is that {thing} for the road? Sensible to be prepared.",
                "I couldn't tell you much about {thing}, but it caught my eye.",
                "You seem comfortable carrying that {thing}.",
                "That's not something I see in every traveller's hands: {thing}.",
                "I've heard of all sorts of weapons, but it's different seeing {thing} up close.");
            case "armor" -> pick(seed,
                "That's a fine-looking bit of equipment, that {thing}.",
                "Does that {thing} get heavy after a day's walking?",
                "I've always wondered how comfortable {thing} is on a long road.",
                "You seem well prepared in that {thing}.",
                "Not everyone comes through here wearing {thing}.",
                "Is that {thing} something you found on your travels?",
                "That {thing} certainly caught my attention.",
                "I hope your {thing} serves you well out there.",
                "How long have you been wearing that {thing}?",
                "I imagine you've travelled far in that {thing}.");
            default -> pick(seed,
                "I noticed the {thing} you've got with you. What's it for?",
                "That {thing} caught my eye. Did you make it yourself?",
                "Is that {thing} something you use often?",
                "I've seen plenty of travellers, but not everyone carries {thing}.",
                "Where did you get that {thing}, if you don't mind my asking?",
                "I wonder what sort of work you do with {thing}.",
                "That {thing} looks interesting. Does it have a story?",
                "You seem to know your way around that {thing}.");
        };
        return fill(line,name,1);
    }
    static String environment(String kind,String detail,long seed) {
        String line=switch(kind) {
            case "storm" -> pick(seed,
                "That thunder's enough to rattle the shutters.",
                "A storm like this makes me glad to have a roof.",
                "I wouldn't take the long road while the thunder's rolling.",
                "The sky's making quite a racket today.",
                "I hope the lightning stays clear of the rooftops.",
                "Not much point hanging washing out in weather like this.",
                "I wonder how the travellers are managing in this storm.",
                "That thunder always makes the animals restless.");
            case "rain" -> pick(seed,
                "The rain's making a proper mess of the paths.",
                "I like the sound of rain, provided I'm indoors.",
                "I hope you've a dry place to stay while it's raining.",
                "Rain like this is good for some things, less good for a walk.",
                "Every roof tells you where its leaks are when it rains.",
                "I was going to go out, but this rain changed my mind.",
                "I don't mind wet weather. It's the muddy boots afterward.",
                "The fields won't complain about a little rain.");
            case "dry" -> pick(seed,
                "It's dry enough out for a walk at the moment.",
                "At least we're not getting soaked right now.",
                "I might get a few chores done outside while the weather allows.",
                "A day without rain makes the road a little kinder.",
                "The sky may change later. Best make use of the dry spell.",
                "If the weather stays this way, I might wander beyond the village.",
                "It's a good time to get outside, while things are dry.",
                "I ought to finish the outdoor work before the weather turns.");
            case "cold" -> pick(seed,
                "It gets cold in this country. I never go far without something warm.",
                "The cold here can creep into your bones if you're careless.",
                "These are the sort of lands where a warm hearth matters.",
                "You learn to appreciate thick walls in a cold place like this.",
                "I'd rather face a long walk than a night without shelter in this cold country.",
                "I hope you've brought something warm for travelling these parts.");
            case "hot" -> pick(seed,
                "This is warm country. A traveller ought to carry plenty of water.",
                "I don't envy anyone walking all day through this heat.",
                "Shade is worth a great deal in these parts.",
                "The warm air makes the afternoon feel twice as long.",
                "You learn to plan your journeys around the heat here.",
                "I'd take a cool drink over an emerald on a hot day.");
            default -> pick(seed,
                "I've always thought the {lower} has its own kind of beauty.",
                "What do you make of the {lower} around here?",
                "You can walk a long way through the {lower} and still find something new.",
                "The {lower} looks different depending on the time of day.",
                "I've spent years near this {lower}, and I still like the view.",
                "I wonder what someone from far away would think of our {lower}.",
                "There's a certain comfort in knowing the {lower} so well.",
                "The {lower} can be beautiful, but I wouldn't wander it carelessly.",
                "I like hearing what travellers have to say about the {lower}.",
                "No two walks through the {lower} ever feel quite the same.",
                "Do you ever stop to admire the {lower}, or are you always in a hurry?",
                "I've heard folk complain about the {lower}. I rather like living here.");
        };
        return fill(line,detail,1);
    }
}
