package com.bannerclaim;

import java.util.Locale;
import java.util.SplittableRandom;

/**
 * A deterministic, allocation-light fantasy dialogue renderer. The *facts* are
 * supplied by WorldChronicle; this class only chooses ways of telling them.
 * No fabricated battles, commanders, troop counts, settlements or predictions.
 * No language model, per-villager state, or server-side language generation.
 */
final class ChronicleDialogue {
    private ChronicleDialogue() {}

    record Fact(String theme, String actor, String other, String subject,
                String publicText, String trustedText, String culture,
                String primary, String secondary, String personality,
                int detail, long seed, String direction, boolean notice) {}

    private static final String[] OPENINGS = {
        "Listen, ", "You didn't hear it from me, but ", "Now, here's a thing: ",
        "I'll tell you what I've heard. ", "By the old stones, ",
        "Between you and me, ", "Word has reached us: ",
        "Mark my words, ", "Have you heard? ", "Well now, ",
        "If you have a moment, ", "There's talk along the road. ",
        "Pull up a stool. ", "A traveller brought word. ",
        "Funny times we're living in. ", "I was just telling someone, ",
        "I heard this while buying bread. ", "You meet all sorts on the road. ",
        "An old trader was telling me, ", "Now don't laugh, but ",
        "Here's something to chew over. ", "It's a strange old world. ",
        "I heard a good tale at the market. ", "You can ask the merchants if you doubt me. ",
        "This came up over supper. ", "I was speaking with a traveller. ",
        "A word for the curious: ", "The road has brought us a tale. ",
        "If you've time for gossip, ", "I wouldn't have believed it without the word from the road. ",
        "I was thinking on this just yesterday. ", "A person hears all sorts in a village. ",
        "Sit a moment and hear this. ", "I've a little news for you. ",
        "From one traveller to another, ", "Have a care where you wander. ",
        "Well, I suppose you ought to know. ", "Some news is worth sharing. ",
        "I've been meaning to tell someone. ", "Here's what I've learned. "
    };
    private static final String[] NOTICE_OPENINGS = {
        "News from the road: ", "Hear ye: ", "Word has arrived: ",
        "From the neighbouring lands: ", "Let it be known: ",
        "The latest word: ", "For all who would hear: ", "",
        "Village bulletin: ", "A report for travellers: ",
        "Notice of recent affairs: ", "From the public Chronicle: ",
        "For the attention of all residents: ", "An account received: ",
        "News entered in the village record: ", "From the latest reports: ",
        "Matters beyond the village: ", "A report worth reading: ",
        "The village has received word: ", "For those following the news: ",
        "Recorded in the Chronicle: ", "The public account reads: "};
    private static final String[] NOTICE_ENDINGS = {
        "", "The word has reached this village.", "So the news is carried.",
        "Travellers have brought the account here.",
        "Recorded for the attention of those passing through.",
        "This account is available to village readers.",
        "Entered among the reports of these lands.",
        "For the knowledge of travellers and residents alike.",
        "Further developments may be reported later.",
        "The village record preserves this account.",
        "The report is posted for public notice.",
        "This is the latest account received here."
    };
    private static final String[] WAR_REACTIONS = {
        "I pray the fighting stays far from our doors.",
        "Best keep a little grain laid by, I reckon.",
        "A war is easy to begin and hard to bury.",
        "The folk who pay for it seldom wear the crowns.",
        "There's never a good season for a war.",
        "May the roads stay safe for ordinary folk.",
        "My old bones have had enough of kings quarrelling.",
        "That's the sort of news that makes a mother worry."
    };
    private static final String[] PEACE_REACTIONS = {
        "Perhaps folk can sleep soundly again.",
        "I'll drink to a quiet road and an untroubled hearth.",
        "A little peace is worth more than a chest of silver.",
        "Let's hope the ink holds longer than the last quarrel.",
        "Good. The fields need hands more than the battlefields do.",
        "A peaceful market is a fine thing, I say.",
        "I hope it lasts.",
        "That's news worth warming your hands over."
    };
    private static final String[] HOLD_REACTIONS = {
        "Those old walls have seen more than their share of trouble.",
        "A holding may change hands, but the stones remember.",
        "There's always someone who says the land belongs to them.",
        "I wonder what the folk beneath those banners think.",
        "One more name for the chroniclers to scratch into their books.",
        "Borders never seem to stay where folk leave them.",
        "I wouldn't care to be the one minding those gates.",
        "That's how the maps get redrawn, isn't it?"
    };
    private static final String[] TRADE_REACTIONS = {
        "Merchants can smell an opportunity before dawn.",
        "Even kings must buy their bread somewhere.",
        "A bargain can cross a border faster than an army.",
        "I'd sooner count emeralds than casualties.",
        "That's the sort of news traders listen for.",
        "The markets never sleep, do they?",
        "One way or another, someone's purse will feel it.",
        "A good road is worth keeping peaceful."
    };
    private static final String[] WEATHER_REACTIONS = {
        "The sky has a mind of its own.",
        "Best keep a cloak to hand.",
        "I suppose the weather never asks what we'd prefer.",
        "There's always tomorrow, I reckon.",
        "Well, that's the sky for you."
    };
    private static final String[] LAND_REACTIONS = {
        "There's beauty in familiar ground.",
        "A person gets used to the land they call home.",
        "Every place has its own little wonders.",
        "I'd not trade every view for a king's palace.",
        "Perhaps you'll find your own favourite corner of it."
    };
    private static final String[] LOCAL_REACTIONS = {
        "Well, that's village life for you.",
        "Funny the things a person comes to treasure.",
        "A little thing, perhaps, but it matters to me.",
        "Anyway, I've kept you long enough.",
        "There's always another story if you've the time.",
        "Wouldn't trade every day of it for a crown.",
        "That's the way of things round here.",
        "Now, where was I?"
    };
    private static final String[] LANDMARK_REACTIONS = {
        "I wonder how many winters those stones have seen.",
        "There's a story there, if someone knows how to listen.",
        "I wouldn't go poking about alone, mind you.",
        "Old places make a person think.",
        "Perhaps one day I'll have the courage to see it for myself.",
        "The world was old before any of us came along."
    };
    private static final String[] EVERYDAY_REACTIONS = {
        "Strange world beyond the village, isn't it?",
        "Makes our little patch of earth seem quiet.",
        "You hear all manner of things when you keep your ears open.",
        "That's what the travellers have been talking about.",
        "I reckon there's a story behind every banner.",
        "There's more to a kingdom than the colour of its flag.",
        "A person could spend a lifetime learning these lands.",
        "Anyway, that's the word as it reached us.",
        "A person learns much by listening more than speaking.",
        "The road carries more than carts, that's certain.",
        "A good story can tell you more than a fine map.",
        "I wonder what folk in their halls say of us.",
        "Well, every realm has its own ways.",
        "I prefer hearing the tales to living through the battles.",
        "That's the sort of thing people remember over a meal.",
        "You'll hear stranger things before winter, I wager.",
        "Some folk pay good coin for news like that.",
        "You'd be surprised what a market stall can teach you.",
        "I'd sooner know my neighbours than fear them blindly.",
        "A crown doesn't make a person easy to understand.",
        "The more you travel, the less simple the world becomes.",
        "If I were a bard, I'd have a song for every one of them.",
        "That's one of those things you only learn by asking.",
        "Our little village hears more than you'd think.",
        "Funny how the deeds of lords reach a peasant's doorstep.",
        "The old roads have ears, or so it seems.",
        "There are worse things than knowing a little of the world.",
        "A name on a map tells only half the story.",
        "And that's why I keep an ear open at the market.",
        "A stranger could travel for years and still not hear it all.",
        "Well, that's a thing worth remembering."
    };
    private static final String[] KINGDOM_ASIDES = {
        "I'd be curious to hear what their own folk make of it.",
        "That's the kind of talk that fills an inn by nightfall.",
        "Makes you wonder what goes on behind those high walls.",
        "You learn more from a merchant than from a herald sometimes.",
        "I'd not presume to tell a ruler how to run a kingdom.",
        "There's a lesson in it, though I couldn't tell you which.",
        "The old road brings news of every sort, it seems.",
        "That's something to remember if you travel that way.",
        "You could fill a book with the ways of foreign courts.",
        "I never thought I'd care for politics, but here we are.",
        "My neighbour would talk your ear off about it.",
        "I only know what the road has brought us.",
        "You'll hear a hundred opinions about the same crown.",
        "I'd sooner learn these things over supper than on a battlefield.",
        "Perhaps one day I'll see those banners for myself.",
        "There's always more to a realm than its walls.",
        "Every crown has its burdens, or so they tell me.",
        "It takes a patient ear to learn how a kingdom truly lives.",
        "That's what comes of paying attention to the world.",
        "Anyway, I'd best get back to my chores."
    };

    private static String choose(SplittableRandom random, String... options) {
        return options[random.nextInt(options.length)];
    }
    private static String lowerFirst(String text, Fact fact) {
        if (text.isEmpty() || (!fact.actor().isBlank() && text.startsWith(fact.actor()))
                || (!fact.other().isBlank() && text.startsWith(fact.other()))
                || (!fact.subject().isBlank() && text.startsWith(fact.subject()))
                || text.startsWith("I ") || text.startsWith("I'm")
                || text.startsWith("I've") || text.startsWith("I'd")) return text;
        return text.substring(0, 1).toLowerCase(Locale.ROOT) + text.substring(1);
    }
    private static String clean(String text) { return text == null ? "" : text; }
    private static String fill(String text, Fact f) {
        return text.replace("{a}", clean(f.actor()))
            .replace("{b}", clean(f.other()))
            .replace("{h}", clean(f.subject()));
    }
    private static String themeCore(Fact f, SplittableRandom r) {
        String t = f.theme();
        if(t.equals("hero_emerged"))return f.publicText()+" "+choose(r,
            "That name is on everyone's lips at the market.","Some say we shall hear much more of that soldier.",
            "My neighbour's lad serves in that regiment. He came back full of tales.",
            "A brave deed travels faster than a marching army.","People need someone to believe in during these wars.",
            "The soldiers have taken to telling the story around their campfires.",
            "I've heard the name whispered even here, so far from the fighting.",
            "Whether the tales grow in the telling, there was courage behind them.");
        if(t.equals("hero_victory"))return f.publicText()+" "+choose(r,
            "Another victory for the campfire stories.","I hope those soldiers get a quiet night to celebrate.",
            "The children have already begun pretending to march with that regiment.",
            "Merchants brought the tale before the soldiers came home.","Folk are beginning to remember that name.",
            "You can hear the pride in the voices of their countrymen.",
            "Victories make a legend, but I still wish the fighting would end.",
            "A traveller told it over supper. You should have seen everyone listening.");
        if (t.startsWith("history_"))
            return fill(ChronicleSocialDialogue.core(f,r).replace("{fact}",f.publicText()),f);
        if (t.startsWith("nature_"))
            return fill(VillageNatureDialogue.core(t,r),f);
        if (t.startsWith("village_sentiment_") || t.startsWith("village_opinion_"))
            return fill(ChronicleSocialDialogue.core(f,r),f);
        if (t.startsWith("village_") || t.startsWith("landmark_"))
            return fill(VillageLifeDialogue.core(t,r), f);
        if (t.startsWith("realm_") && !t.equals("realm_profile"))
            return fill(KingdomLoreDialogue.core(f,r), f);
        String result = switch (t) {
            case "war_declared" -> choose(r,
                "The peace has broken between {a} and {b}. The banners are at war.",
                "It's come to swords at last. {a} and {b} have gone to war.",
                "There's war between {a} and {b} now, sure as rain in autumn.",
                "Two realms have taken up arms: {a} and {b}.",
                "The quarrel between {a} and {b} has turned into open war.",
                "The lords of {a} and {b} have traded peace for battle.",
                "They say the truce of the road is over; {a} and {b} are at war.",
                "No more peaceful words between {a} and {b}. War has been declared.",
                "A dark turn for the borderlands: {a} and {b} are fighting.",
                "It's official now. {a} and {b} are enemies at war.");
            case "peace_made" -> choose(r,
                "At last, {a} and {b} have put an end to their war.",
                "The swords may rest a while. {a} and {b} have made peace.",
                "There's a treaty between {a} and {b} now. The fighting has ended.",
                "Good news for the road: {a} and {b} have agreed to peace.",
                "The lords of {a} and {b} have chosen words over swords.",
                "The war between {a} and {b} is over, at least by treaty.",
                "They've called an end to the fighting, {a} and {b} have.",
                "The border may grow quiet again. {a} and {b} have made peace.");
            case "conquest" -> choose(r,
                "The banners above {h} have changed. {a} took the holding from {b}.",
                "{h} has fallen to {a}. It was {b}'s holding before.",
                "There's a new master at {h}; {a} wrested it from {b}.",
                "Those gates at {h} belong to {a} now, not {b}.",
                "{b} has lost {h}, and {a} holds its walls.",
                "A hard day for {b}: {a} has captured {h}.",
                "The mapmakers will be busy. {a} has taken {h} from {b}.",
                "They've raised a different banner over {h}. {a} won it from {b}.",
                "{h} has changed hands in the fighting; {a} holds it now.",
                "One fortress less for {b}. {h} is in {a}'s hands.");
            case "holding_founded" -> choose(r,
                "There's a new holding called {h} beneath {a}'s banner.",
                "{a} has raised a new holding at {h}. The maps will need a mark.",
                "Another name for the roads: {h}, newly founded by {a}.",
                "They've laid claim to new ground, those folk of {a}. They call it {h}.",
                "A new outpost stands for {a}. Its name is {h}.",
                "{h} has joined the holdings of {a}, newly established.",
                "The border has another watchful place: {a} has founded {h}.",
                "A new banner flies at {h}, a holding established by {a}.");
            case "kingdom_founded" -> choose(r,
                "A new realm has risen. They call it {a}.",
                "There's a fresh name among the kingdoms: {a}.",
                "A kingdom has taken root in these lands, under the name {a}.",
                "New banners have been raised for {a}. A kingdom is born.",
                "The mapmakers have a new realm to draw: {a}.",
                "A new crown has entered the world's affairs: {a}.",
                "They've founded a kingdom called {a}. Remember that name.",
                "There's a new power in the world, and its name is {a}.");
            case "company_lost" -> choose(r,
                "One of {a}'s fighting regiments has been destroyed.",
                "Bad news for {a}. A whole regiment was lost in battle.",
                "Not every banner returns from the field. {a} has lost a regiment.",
                "A regiment marching under {a}'s colours was wiped out.",
                "The fighting cost {a} an entire regiment of soldiers.",
                "They've struck a regiment from {a}'s muster rolls after battle.",
                "A dark day for {a}'s soldiers: one regiment is gone.",
                "One less regiment stands beneath {a}'s banner after the fighting.");
            case "mobilization" -> choose(r,
                "{a} is mustering more regiments beneath its banners.",
                "There's been fresh recruiting in {a}; the army has grown.",
                "More soldiers have joined {a}'s regiments, so the word goes.",
                "The muster rolls of {a} have grown longer.",
                "{a} has raised new regiments. The soldiers won't lack for marching.",
                "New regiments have been called to serve {a}.",
                "They've been filling the ranks in {a}.",
                "The banners of {a} have gathered fresh fighting regiments.");
            case "trade_opened" -> choose(r,
                "The merchants of {a} and {b} have struck a new trading bargain.",
                "Emeralds will be changing hands between {a} and {b} again; a trade route has opened.",
                "The counting-houses of {a} and {b} have agreed to trade.",
                "A new trade agreement binds {a} and {b}.",
                "Those merchants never rest. {a} and {b} have opened trade.",
                "There's fresh business between {a} and {b}; the trading has begun.",
                "A bargain has been made between {a} and {b}, and traders are pleased.",
                "They've opened a trade route between {a} and {b}.");
            case "trade_ended" -> choose(r,
                "Trade between {a} and {b} has dried up.",
                "The merchants have lost their bargain between {a} and {b}.",
                "No more trading along that route between {a} and {b}; it's been closed.",
                "The counting-houses won't be pleased. Trade between {a} and {b} has ended.",
                "A trading agreement between {a} and {b} has fallen apart.",
                "There's one fewer way to make a living: {a} and {b} have stopped trading.",
                "The market has lost a link. The route between {a} and {b} is closed.",
                "Whatever their reasons, {a} and {b} have ended their trade route.");
            case "tribute" -> choose(r,
                "{a} has sent tribute to {b}. Even lords must sometimes pay for goodwill.",
                "Emeralds have passed from {a} to {b} as tribute.",
                "There's been a tribute payment from {a} to {b}.",
                "The court of {a} has paid tribute to {b}.",
                "{b} has received tribute from {a}, so the travellers say.",
                "A purse of tribute has gone from {a} to {b}.",
                "It's not all swords between kingdoms. {a} has paid tribute to {b}.",
                "The rulers of {a} have sent a tribute payment to {b}.");
            case "economic_distress" -> choose(r,
                "The counting-houses in {a} have cause to worry; their finances are strained.",
                "Merchants say the coffers of {a} are running thin.",
                "There's trouble with the money in {a}, and the treasurers know it.",
                "{a} is having a lean season for its treasury.",
                "They say {a} is spending more than it can comfortably afford.",
                "The purse-strings are tightening in {a}; times are hard for its treasury.",
                "Even the wealthy must mind their emeralds. {a} is in financial difficulty.",
                "The merchants have been muttering about {a}'s dwindling treasury.");
            case "wealth_rich" -> choose(r,
                "They say the emeralds in {a}'s treasury could make a miser weep.",
                "{a} has coffers deep enough to make a merchant stare.",
                "There's real wealth in {a}. Their treasury is heavy with emeralds.",
                "If you want to hear about rich kingdoms, ask about {a}.",
                "The counting-houses of {a} have plenty of emeralds to count.",
                "{a}'s treasury is in a prosperous state, by all accounts.",
                "There's no shortage of emeralds in {a}'s royal coffers.",
                "Some folk dream of the wealth held in {a}'s treasury.",
                "They talk of {a}'s riches like a tale told beside the fire.",
                "A full purse is a comforting sound, and {a}'s treasury is full indeed.");
            case "wealth_steady" -> choose(r,
                "{a}'s coffers are holding their own, so the merchants say.",
                "The treasury in {a} is neither a beggar's purse nor a dragon's hoard.",
                "{a} has emeralds put by, though no one calls it boundlessly rich.",
                "There's money in {a}'s treasury, enough to keep the counters busy.",
                "The counting-houses of {a} have a respectable sum on their books.",
                "The treasury of {a} holds a respectable sum.",
                "{a} has a modest store of emeralds to draw upon.",
                "Not every realm is made of gold. {a} has a working treasury.");
            case "wealth_low" -> choose(r,
                "The royal purse in {a} is looking rather thin.",
                "{a}'s treasurers must count their emeralds carefully these days.",
                "There's little to spare in {a}'s coffers.",
                "The merchants say {a}'s treasury is running low.",
                "If {a}'s purse had a voice, it would ask for mercy.",
                "Lean times for the treasury of {a}.",
                "The counting-house in {a} hasn't much to boast about.",
                "{a} has fewer emeralds in reserve than a kingdom might wish.");
            case "weariness_war_high" -> choose(r,
                "The war has worn {a} down badly. Even the strongest realm can tire.",
                "There are weary hearts beneath {a}'s banners; the fighting has taken its toll.",
                "{a} is deep in war-weariness. Its people have borne a heavy burden.",
                "I don't know how much longer the folk of {a} can stand this war.",
                "The fighting has gone hard on {a}. There's little appetite for another campaign.",
                "They say {a} has had its fill of war, though the battles aren't over.",
                "War still grips {a}, and the kingdom is badly worn by it.",
                "The banners still stand, but {a} is weary of the fighting.",
                "In {a}, the cost of war is weighing heavily on the realm.");
            case "weariness_war" -> choose(r,
                "The fighting is beginning to wear on {a}.",
                "War is taking a toll on {a}, though the realm still stands.",
                "{a} has grown weary from its campaigns.",
                "There's only so much fighting a kingdom can bear, and {a} is beginning to feel it.",
                "The folk of {a} have reason to wish the war would end.",
                "There's war-weariness in {a}; each loss leaves its mark.",
                "{a} is feeling the strain of its fighting.",
                "The war has not been without cost to {a}.",
                "{a} has borne losses enough to feel the weight of war.");
            case "weariness_peace_high" -> choose(r,
                "{a} is at peace now, but the last war still weighs heavily on the realm.",
                "The swords are quiet in {a}; the weariness of war has not yet passed.",
                "{a} has peace, though its old wounds are slow to mend.",
                "No war grips {a} now, but the realm is still deeply weary.",
                "The fighting has stopped for {a}, yet the burden remains.",
                "{a}'s banners are at rest. Its war-weariness is not.");
            case "weariness_peace" -> choose(r,
                "{a} is recovering from the burden of earlier fighting.",
                "Peace has given {a} time to shake off its war-weariness.",
                "The realm of {a} is mending after war.",
                "{a} is at peace, though the memory of its losses lingers.",
                "The war-weariness of {a} is slowly fading in peacetime.",
                "The swords are quiet in {a}, and the realm is recovering.");
            case "relations_hostile" -> choose(r,
                "There's no love lost between {a} and {b}.",
                "The courts of {a} and {b} can scarcely stand one another.",
                "Ask about {a} and {b} in the same breath and you'll hear of bad blood.",
                "The friendship between {a} and {b} is a thing no one has seen.",
                "{a} and {b} are bitter neighbours in spirit, whether or not they share a border.",
                "There's a deep quarrel between {a} and {b}, and no easy warmth in it.",
                "{a} and {b} hold each other in very poor regard.",
                "You'd have better luck getting a stone to smile than warming relations between {a} and {b}.");
            case "relations_wary" -> choose(r,
                "{a} and {b} aren't on friendly terms, by any account.",
                "There's unease between {a} and {b}.",
                "The courts of {a} and {b} have little trust to spare.",
                "{a} and {b} keep their goodwill close, and not for one another.",
                "Things are strained between {a} and {b}.",
                "You won't hear much praise for {b} in the halls of {a}.");
            case "relations_friendly" -> choose(r,
                "There's goodwill between {a} and {b} these days.",
                "The courts of {a} and {b} are on warm terms.",
                "{a} and {b} seem to have found reason to get along.",
                "Not every border breeds a quarrel. {a} and {b} enjoy friendly relations.",
                "They speak well of one another, {a} and {b}.",
                "Relations between {a} and {b} are looking rather cordial.",
                "There's more friendship than friction between {a} and {b}.");
            case "forces_many" -> choose(r,
                "{a} commands a great many fighting regiments.",
                "There's no shortage of soldiers serving beneath {a}'s banners.",
                "The muster rolls of {a} run long these days.",
                "{a} has assembled a considerable standing force.",
                "A sizeable host serves {a}; the realm has many regiments in arms.",
                "You wouldn't call {a} short of regiments, that's certain.",
                "The banners of {a} are backed by a sizeable army.");
            case "forces_few" -> choose(r,
                "{a} has only a few fighting regiments to call upon.",
                "The muster rolls of {a} are rather short.",
                "{a} has a small standing force at present.",
                "There aren't many regiments beneath {a}'s banners these days.",
                "The army of {a} is small enough to give its neighbours pause.",
                "{a} keeps only a handful of regiments in the field.");
            case "forces_some" -> choose(r,
                "{a} has a respectable number of regiments under arms.",
                "There are fighting regiments serving {a}, though not an endless host.",
                "The muster rolls of {a} are neither empty nor overflowing.",
                "{a} has soldiers enough to make a proper show of banners.",
                "The regiments of {a} remain a force to reckon with.",
                "{a} keeps a standing body of regiments in service.");
            case "homeland_occupied" -> choose(r,
                "Those walls at {h} were first raised for {a}. {b} holds them now.",
                "{a} founded {h}, but the banners over it belong to {b} today.",
                "There's old history in the stones of {h}: built by {a}, held by {b}.",
                "They say {a} still has a claim of memory to {h}. {b} rules it now.",
                "{h} has changed hands since its founding. {a} built it; {b} possesses it.",
                "A place doesn't forget its first banner. {h} was founded by {a} and is held by {b}.",
                "{b} may have the keys to {h}, but {a} laid its first stones.",
                "Once {a}'s holding, {h} now stands beneath {b}'s banner.");
            case "culture_profile" -> cultureCore(f, r);
            case "ruler_profile" -> rulerCore(f, r);
            case "government_profile" -> governmentCore(f, r);
            case "secondary_profile" -> secondaryCore(f, r);
            case "realm_profile" -> choose(r,
                "There's a whole kingdom beyond these roads called {a}.",
                "{a} is no little camp; it's a realm with holdings of its own.",
                "The banners of {a} mark an established kingdom.",
                "You've heard of {a}, surely? A kingdom in its own right.",
                "The realm of {a} has its own lords, lands and ways.",
                "{a} is one of the kingdoms shaping these lands.");
            default -> clean(f.publicText());
        };
        return fill(result, f);
    }

    private static String cultureCore(Fact f, SplittableRandom r) {
        return switch (f.culture()) {
            case "undead" -> choose(r,
                "The banners of {a} belong to an undead realm. I get cold just thinking of it.",
                "They speak of {a} as a kingdom of the undead. Not a place I'd visit after dusk.",
                "There's an undead kingdom called {a}. Even its name gives me shivers.",
                "The folk of {a} follow the ways of an undead realm. That's strange regiment for the living.",
                "An undead realm, {a} is. The sort of place to set tongues wagging.");
            case "dwarven" -> choose(r,
                "{a} is a dwarven kingdom. I wonder what tales its stone halls could tell.",
                "The dwarven folk of {a} have a realm of their own.",
                "They call {a} a dwarven realm. Strong stone and old tales come to mind.",
                "There's a dwarven kingdom called {a}. I should like to see its halls someday.");
            case "orcish" -> choose(r,
                "{a} is an orcish kingdom. I'd rather meet its merchants than its warbands.",
                "The orcs have a realm called {a}. That's a name worth knowing.",
                "They say {a} follows orcish ways. I'd keep my wits about me on those roads.",
                "An orcish realm, {a} is. There's a tale in every one of its banners.");
            case "desert_sultanate" -> choose(r,
                "{a} is a desert sultanate. Even the name calls to mind far roads and hot sands.",
                "The people of {a} live under the banner of a desert sultanate.",
                "There's a sultanate called {a} beyond these parts, a realm of desert traditions.",
                "{a} follows the customs of a desert sultanate. A different world from our fields.");
            case "woodland_ranger" -> choose(r,
                "{a} is a woodland ranger realm. I'd wager its folk know the forest paths well.",
                "The woodland folk of {a} keep their own kingdom.",
                "There's a ranger kingdom called {a}, with the ways of the deep woods.",
                "{a} follows woodland traditions. I'd sooner have one of its rangers guiding me through a forest.");
            case "rohan" -> choose(r,
                "{a} is a horse-lord realm, proud of its riding traditions.",
                "The people of {a} follow the ways of the horse-lords.",
                "There's a realm of riders called {a}. I'd love to hear the sound of its hooves.",
                "{a} is known for its horse-lord culture. A fine thing to hear of on the road.");
            case "elvish" -> choose(r,
                "{a} is an elvish realm. I'd dearly like to hear the songs of its people.",
                "The elves have a kingdom called {a}.",
                "There's an elvish kingdom called {a}. A place for old songs and older tales, I'd imagine.",
                "{a} follows elvish traditions. The name alone sounds like a story.");
            case "demon" -> choose(r,
                "{a} is a demonic realm. That's a name to make the hearthfire feel welcome.",
                "They speak of {a} as a kingdom of demons. I'd not seek its roads lightly.",
                "There's a demonic kingdom called {a}. Strange times indeed.",
                "{a} follows demonic ways. That news will trouble some folk, I'm sure.");
            default -> "There's a kingdom called {a}, with customs of its own.";
        };
    }

    private static String governmentCore(Fact f, SplittableRandom r) {
        String order = switch (f.primary()) {
            case "merchant_republic" -> choose(r, "merchant councils", "the judgement of trading houses", "a council of merchants");
            case "military_dictatorship" -> choose(r, "the command of its generals", "a military ruler", "the authority of the army");
            case "feudal_monarchy" -> choose(r, "hereditary lords", "the old rule of noble houses", "a feudal crown");
            case "imperial_dominion" -> choose(r, "imperial officials and administrators", "a far-reaching imperial bureaucracy", "an imperial court");
            case "warrior_confederacy" -> choose(r, "a gathering of warrior clans", "independent warbands in confederacy", "a council of fighting houses");
            case "theocracy" -> choose(r, "a religious ruling order", "the authority of its faith", "a zealous theocratic court");
            case "aristocratic_oligarchy" -> choose(r, "a circle of wealthy nobles", "the influence of noble families", "an aristocratic council");
            case "tribal_coalition" -> choose(r, "an alliance of tribes", "a coalition of clan leaders", "the bonds between its tribes");
            case "free_cities_league" -> choose(r, "a league of independent cities", "the councils of its free cities", "a union of city rulers");
            case "militant_order" -> choose(r, "a sworn military brotherhood", "the discipline of a militant order", "an order of warriors");
            case "expansionist_empire" -> choose(r, "an empire bent on expansion", "an imperial throne with an eye on new land", "a conquering imperial court");
            case "isolationist_realm" -> choose(r, "a court that favours its own borders", "an inward-looking ruling house", "the traditions of an isolationist realm");
            default -> "a court with customs of its own";
        };
        return choose(r,
            "{a} is governed by " + order + ".",
            "The laws of {a} are kept under " + order + ".",
            "If you want to understand {a}, begin with its rulers: " + order + ".",
            "There's a reason {a} is ruled as it is: " + order + ".");
    }
    private static String secondaryCore(Fact f, SplittableRandom r) {
        if (f.secondary().equals("necromancers")) return choose(r,
            "There's talk of necromancers in {a}. I wouldn't go asking after their secrets.",
            "They say {a} makes room for necromancers. That's enough to send a chill down my back.",
            "Necromancers, in the court of {a}! I wonder what they whisper about after dark.",
            "You know {a}? They keep necromancers among their powers. I'd sooner keep my distance.",
            "The necromancers of {a} have a place in that realm. Strange regiment for a king.",
            "I'd heard that {a} employs necromancers. Makes the night seem a little longer, doesn't it?",
            "If you ask about {a}, you'll hear of necromancers. I shan't pretend to know their arts.",
            "Some rulers seek soldiers, some seek merchants. {a} has made a place for necromancers.");
        if (f.secondary().equals("warlords")) return choose(r,
            "{a} is a realm of warlords. Those chiefs put great stock in a hard attack.",
            "They say the warlords of {a} favour the charge over the counting-house.",
            "Warlords have influence in {a}. I'd not care to quarrel with their regiments.",
            "The court of {a} has warlords among its powers. Not a gentle sort of regiment.");
        if (f.secondary().equals("free_traders")) return choose(r,
            "{a} gives free traders a place of honour. A merchant might find a friend there.",
            "The free traders of {a} have made their own way in the world.",
            "There's a trading spirit in {a}; free traders hold influence there.",
            "If you like bargaining, ask after the free traders of {a}.");
        String people = switch (f.secondary()) {
            case "oathbreakers" -> choose(r, "oathbreakers who serve new masters", "exiled fighting orders", "warriors with old oaths behind them");
            case "conquerors" -> choose(r, "veteran conquerors", "soldiers who prize the taking of holdings", "campaigners with a taste for conquest");
            case "merchant_princes" -> choose(r, "powerful merchant princes", "trading princes with deep interests", "the great merchants of its court");
            case "iron_legion" -> choose(r, "a drilled iron legion", "professional soldiers of the iron legion", "an iron legion trained for battle");
            case "marauders" -> choose(r, "swift marauding warbands", "raiders who live by swift strikes", "marauders who prize plunder");
            case "stonewardens" -> choose(r, "stonewardens skilled in defending fortresses", "keepers of strong walls", "stonewardens who favour stout defences");
            case "nomads" -> choose(r, "nomadic regiments", "roaming warbands", "fighters who know the long road");
            case "zealots" -> choose(r, "zealots who bear war's hardships", "fanatical soldiers", "warriors driven by fierce conviction");
            case "diplomats" -> choose(r, "envoys skilled in making friends", "diplomats who prize an agreement", "courtly negotiators");
            case "isolationists" -> choose(r, "folk wary of foreign influence", "isolationists who keep their own counsel", "an inward-looking faction");
            case "necromancers" -> choose(r, "necromancers", "a court that makes room for necromancers", "those who study forbidden arts of death");
            case "imperial_bureaucrats" -> choose(r, "imperial tax administrators", "clerks who count every emerald", "a formidable bureaucracy");
            case "warlords" -> choose(r, "warlords who favour the charge", "fighting chieftains", "commanders who prize the hard attack");
            case "shadow_court" -> choose(r, "a secretive shadow court", "courtiers who favour intrigue", "a court fond of quiet influence");
            case "free_traders" -> choose(r, "independent free traders", "merchants who cross borders for profit", "trading houses with an independent streak");
            case "frontier_clans" -> choose(r, "frontier clans", "border families who know how to hold a wall", "clans accustomed to frontier life");
            default -> "factions with customs of their own";
        };
        return choose(r,
            "There's talk of " + people + " among the powers of {a}.",
            "The court of {a} is known for " + people + ".",
            "One thing about {a}: its ranks include " + people + ".",
            "They say {a} draws strength from " + people + ".");
    }

    private static String rulerCore(Fact f, SplittableRandom r) {
        String a = f.actor();
        String trait = switch (f.personality()) {
            case "aggressive" -> choose(r, "quick to seize an opening for war", "willing to fight on thinner odds", "a ruler who favours the bold attack");
            case "cautious" -> choose(r, "careful about the odds before marching", "one to weigh a war before beginning it", "a ruler who thinks twice before risking soldiers");
            case "opportunistic" -> choose(r, "always watching for a weak flank", "quick to notice an exposed holding", "a ruler with an eye for a favourable moment");
            case "mercantile" -> choose(r, "more mindful of trade than most", "a ruler who values a profitable bargain", "one to count the cost before emptying the treasury");
            case "expansionist" -> choose(r, "eager to enlarge the realm", "one to look beyond the old borders", "a ruler who likes to see new banners raised");
            case "isolationist" -> choose(r, "wary of foreign entanglements", "more concerned with its own lands than distant quarrels", "one to keep strangers at arm's length");
            case "diplomatic" -> choose(r, "fond of the treaty table", "one to favour envoys and agreements", "a ruler who sees value in peace and goodwill");
            case "militarist" -> choose(r, "determined to keep a large standing army", "one who likes a full muster roll", "a ruler who puts great store in soldiers");
            case "frugal" -> choose(r, "careful with every emerald", "one to keep a tight hold on the treasury", "a ruler who dislikes paying for idle armies");
            case "vengeful" -> choose(r, "slow to forgive a hostile neighbour", "one who remembers an old grievance", "a ruler with a long memory for wrongs");
            case "pragmatic" -> choose(r, "willing to cut losses when the battle turns", "one to choose survival over pride", "a ruler who knows when to call a campaign off");
            case "stubborn" -> choose(r, "hard to turn aside once committed", "one who holds fast to a chosen course", "a ruler who does not easily abandon a campaign");
            case "ambitious" -> choose(r, "hungry for a greater realm", "one to dream of wider borders", "a ruler who seldom thinks the present holdings enough");
            case "protective" -> choose(r, "careful with the lives of its own soldiers", "one who prizes the defence of home", "a ruler who watches over threatened regiments");
            case "treacherous" -> choose(r, "less sentimental about old trading partners", "one who puts conquest ahead of an inconvenient bargain", "a ruler whose trade agreements do not guarantee friendship");
            case "patient" -> choose(r, "one to gather resources before making a move", "content to wait for the right season", "a ruler who keeps a careful reserve");
            default -> "a ruler with ways of its own";
        };
        return choose(r,
            "The ruler of " + a + " is said to be " + trait + ".",
            "There's something to know about " + a + ": its ruler is " + trait + ".",
            "From what I hear, the ruler of " + a + " is " + trait + ".",
            "The court of " + a + " is led by " + trait + ".");
    }

    static String tell(Fact f) {
        SplittableRandom r = new SplittableRandom(f.seed());
        String core = themeCore(f, r);
        if (core.isBlank()) core = clean(f.publicText());
        StringBuilder result = new StringBuilder(320);
        if (f.notice()) {
            if (f.theme().startsWith("nature_") || f.theme().startsWith("village_")
                    || f.theme().startsWith("landmark_"))
                result.append(choose(r, "From our village: ", "A local word: ",
                    "Of these parts: ", "A note from the locals: "));
            else result.append(choose(r, NOTICE_OPENINGS));
            result.append(core);
            if (!f.theme().startsWith("nature_") && !f.theme().startsWith("village_")
                    && !f.theme().startsWith("landmark_")
                    && r.nextInt(5) == 0) {
                String end = choose(r, NOTICE_ENDINGS);
                if (!end.isEmpty()) result.append(' ').append(end);
            }
        } else {
            // Choose the delivery style without looking up or simulating any
            // villagers. Each line is a deterministic rendering of a real fact.
            int opening = r.nextInt(12);
            if (opening != 0) {
                String pre = f.theme().startsWith("nature_")
                    ? VillageNatureDialogue.opening(r)
                    : opening <= 4 ? choose(r, OPENINGS)
                    : ChronicleNarrativeVoices.opening(f.theme(), r);
                result.append(pre).append((pre.endsWith(", ") || pre.endsWith("but "))
                    ? lowerFirst(core, f) : core);
            } else result.append(core);

            // One primary response: an observation tied to this exact topic,
            // an established reaction, or a short conversational aside.
            // Do not pile up multiple interchangeable generic reactions.
            int response = r.nextInt(10);
            if (response < 6) {
                result.append(' ').append(f.theme().startsWith("nature_")
                    ? VillageNatureDialogue.reflection(r)
                    : ChronicleNarrativeVoices.reflection(f.theme(), r));
            } else if (response < 8) {
                String[] reactions = f.theme().startsWith("nature_") ? LAND_REACTIONS
                    : f.theme().startsWith("history_") ? HOLD_REACTIONS
                    : f.theme().startsWith("landmark_") ? LANDMARK_REACTIONS
                    : f.theme().startsWith("village_weather_") ? WEATHER_REACTIONS
                    : f.theme().startsWith("village_biome_") || f.theme().equals("village_nearby")
                        ? LAND_REACTIONS
                    : f.theme().startsWith("village_") ? LOCAL_REACTIONS
                    : switch (f.theme()) {
                    case "war_declared", "company_lost", "mobilization", "weariness_war", "weariness_war_high" -> WAR_REACTIONS;
                    case "peace_made", "weariness_peace", "weariness_peace_high" -> PEACE_REACTIONS;
                    case "conquest", "holding_founded", "homeland_occupied" -> HOLD_REACTIONS;
                    case "trade_opened", "trade_ended", "tribute", "wealth_rich", "wealth_low", "wealth_steady", "economic_distress" -> TRADE_REACTIONS;
                    default -> EVERYDAY_REACTIONS;
                };
                result.append(' ').append(choose(r, reactions));
            } else if (response == 8 && !f.theme().startsWith("nature_")
                    && !f.theme().startsWith("village_")
                    && !f.theme().startsWith("landmark_")) {
                result.append(' ').append(choose(r, KINGDOM_ASIDES));
            }
            // One optional final thought expands the narrator's personality,
            // not the facts. It never claims a second battle or economic event.
            if (r.nextInt(3) == 0)
                result.append(' ').append(f.theme().startsWith("nature_")
                    ? VillageNatureDialogue.reflection(r)
                    : ChronicleNarrativeVoices.secondThought(r));
        }
        // Detail never makes the first account less true. Only a trusted listener
        // receives the exact, event-time figures from the saved factual report.
        if (f.detail() == 0 && !f.direction().isBlank() && !f.notice()
                && r.nextInt(4) == 0
                && switch (f.theme()) {
                    case "conquest", "holding_founded", "company_lost", "mobilization" -> true;
                    default -> false;
                }) {
            result.append(" The word came from ").append(f.direction()).append('.');
        }
        if (f.detail() >= 2 && !f.trustedText().isBlank()
                && !f.trustedText().equals(f.publicText())) {
            result.append(f.notice() ? " Details: " :
                f.theme().startsWith("realm_") ? choose(r,
                    " And if you're one for the particulars, ",
                    " The counting-house has a little more to say: ",
                    " I can tell you what the records say. ",
                    " There's more to the tale, mind you. ",
                    " Here is what the latest reckoning says. ") :
                " If you want the particulars: ")
                .append(f.trustedText());
        } else if (f.detail() >= 1 && !f.direction().isBlank()
                && switch (f.theme()) {
                    case "conquest", "holding_founded", "company_lost", "mobilization", "kingdom_founded" -> true;
                    default -> false;
                }) {
            result.append(" The word comes from ").append(f.direction()).append('.');
        }
        return result.toString();
    }
}
