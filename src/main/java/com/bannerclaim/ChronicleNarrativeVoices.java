package com.bannerclaim;

import java.util.SplittableRandom;

/**
 * Pure phrase palettes for factual Chronicle stories. The event, numbers, names,
 * allegiances and histories ALWAYS come from WorldChronicle, never from here.
 * All variation is selected by the existing story seed. No per-villager state,
 * no allocations for palette construction, and no world or entity lookups.
 */
final class ChronicleNarrativeVoices {
    private ChronicleNarrativeVoices() {}
    private static String pick(SplittableRandom r, String[] options) {
        return options[r.nextInt(options.length)];
    }
    private static String category(String theme) {
        if (theme.startsWith("history_")) return "HISTORY";
        if (theme.startsWith("village_weather_")) return "WEATHER";
        if (theme.equals("village_sentiment_exhausted")
                || theme.equals("village_sentiment_warweary")
                || theme.equals("village_sentiment_wartime")) return "MILITARY";
        if (theme.equals("village_sentiment_recovering")) return "PEACE";
        if (theme.equals("village_sentiment_lean")) return "TRADE";
        if (theme.equals("village_holding")) return "HOLD";
        if (theme.startsWith("village_biome_") || theme.startsWith("landmark_")
                || theme.equals("village_nearby")) return "LAND";
        if (theme.startsWith("village_") && !theme.startsWith("village_opinion_")) return "LOCAL";
        if (theme.startsWith("village_opinion_") || theme.startsWith("relations_")
                || theme.startsWith("realm_relations_")) return "RELATIONS";
        if (theme.equals("peace_made") || theme.startsWith("weariness_peace")) return "PEACE";
        if (theme.equals("conquest") || theme.equals("holding_founded")
                || theme.equals("homeland_occupied") || theme.startsWith("realm_holding")
                || theme.startsWith("realm_old_claim") || theme.startsWith("realm_border")) return "HOLD";
        if (theme.startsWith("trade_") || theme.equals("tribute") || theme.startsWith("wealth_")
                || theme.equals("economic_distress") || theme.startsWith("realm_cash_")
                || theme.startsWith("realm_income_") || theme.startsWith("realm_upkeep_")
                || theme.startsWith("realm_purse_") || theme.startsWith("realm_trade_")) return "TRADE";
        if (theme.equals("war_declared") || theme.equals("company_lost")
                || theme.equals("mobilization") || theme.startsWith("weariness_war")
                || theme.startsWith("forces_") || theme.startsWith("realm_forces_")
                || theme.startsWith("realm_military_") || theme.startsWith("realm_garrisons_")
                || theme.startsWith("realm_posture_") || theme.startsWith("realm_recovery_")) return "MILITARY";
        return "COURT";
    }
    private static final String[] GENERAL_OPENINGS = {
        "Here's the word as it reached our village. ",
        "I have something worth passing along. ",
        "Well, you seem the curious sort. ",
        "It's a curious thing, the news that travels. ",
        "I don't often trouble folk with such matters, but listen. ",
        "This is what people have been discussing. ",
        "If you care for a bit of news, listen to this. ",
        "Now here's a tale worth hearing. ",
        "There's something I've been turning over in my head. ",
        "The talk of the road has turned to this. ",
        "It's not often I have something to tell a traveller. ",
        "I've heard a thing or two worth repeating. ",
        "A person hears plenty by keeping quiet and listening. ",
        "Here's a matter you may find interesting. ",
        "I suppose you haven't heard the latest. ",
        "Before you go, there's something you should hear. ",
        "The world never runs out of things to talk about. ",
        "This came up in conversation not long ago. ",
        "I've been wanting to ask someone what they make of this. ",
        "I wouldn't have brought it up, except it's worth knowing. ",
        "Now there's a matter I've been thinking about. ",
        "Let me put it the way I heard it. ",
        "If you'll lend me an ear, I've got a story. ",
        "Some news stays with you longer than you'd think. ",
        "This is the sort of thing you learn by listening. ",
        "I was wondering whether word had reached you. ",
        "Here, let me tell you what I know. ",
        "One bit of news before you take the road. ",
        "The latest talk has been rather interesting. ",
        "I've a thought to share, if you're willing. ",
        "Perhaps this is old news to you, but hear me out. ",
        "There's a little more to the world than the road ahead. ",
        "I like to keep track of what goes on beyond our doors. ",
        "If you've a moment, there's a matter to discuss. ",
        "Well, this certainly caught my attention. ",
        "It's remarkable what a little listening can teach you. ",
        "I wonder if the news has travelled as far as you have. ",
        "I've been following this with some interest. ",
        "There's a story going around, and it goes like this. ",
        "Let me give you the account as I understand it. ",
        "It's worth knowing what's happening in these lands. ",
        "A traveller ought to know more than the names on a map. ",
        "I've heard something you might want to remember. ",
        "You never know what news will matter until later. ",
        "You look as though you have time for a word. ",
        "I can't say I know everything, but I know this much. ",
        "Listen a moment before you carry on. ",
        "The more I hear, the more questions I have. ",
        "There are all sorts of stories passing through these parts. ",
        "A little news never hurt anyone willing to listen. ",
        "This is something the road has brought to our ears. ",
        "If it's the wider world you're curious about, listen. ",
        "I heard something that made me stop and think. ",
        "I've got a small piece of a much larger story. ",
        "It's funny what becomes important once you hear of it. ",
        "I can spare you a moment for the latest word. ",
        "There's something I reckon you ought to know. ",
        "I find myself thinking about this more than I expected. ",
        "A few words, and then I'll let you on your way. ",
        "This may interest someone who travels as much as you. "
    };
    private static final String[] GENERAL_REFLECTIONS = {
        "That's how the account reached us, anyway.",
        "There's always more to a story than one telling.",
        "I'll be interested to hear what comes of it.",
        "It's something to remember on your travels.",
        "I suppose the world will have more to say about it.",
        "That's one more thing for the chroniclers to remember.",
        "Perhaps we'll understand it better with time.",
        "I wonder how the story will sound a year from now.",
        "It gives a person something to think about.",
        "I don't pretend to know what tomorrow brings.",
        "The next bit of news may change how we see it.",
        "A single report can tell you a great deal.",
        "That's the way the matter stands, as far as I know.",
        "Someone travelling farther than me may know more.",
        "I'll be listening for what happens next.",
        "It'll make an interesting page in the Chronicle.",
        "That's worth keeping in mind when you travel.",
        "The world has a habit of surprising us.",
        "I've heard enough to know it matters.",
        "I suppose everyone will have their own opinion.",
        "There may be another side to it, of course.",
        "Time has a way of putting such things in perspective.",
        "You can make of it what you will.",
        "I'd be curious to hear your thoughts on it.",
        "The next traveller may bring another chapter.",
        "A good listener always learns something.",
        "I wonder what the folk closer to it would say.",
        "The roads carry the news, but not always the answers.",
        "That is what I've heard, no more and no less.",
        "At least we know a little more than we did yesterday."
    };
    private static final String[] SECOND_THOUGHTS = {
        "I'd like to know how you see it.",
        "I suppose time will tell us more.",
        "That's worth remembering.",
        "You can draw your own conclusions.",
        "I won't claim to have every answer.",
        "There's always another perspective.",
        "I wonder what tomorrow's news will bring.",
        "It's a thought, at any rate.",
        "I'll keep my ears open.",
        "There are always more questions.",
        "A traveller may hear a different telling.",
        "That's the part that stays with me.",
        "I'd be interested to hear more.",
        "It's not the whole world, but it's a piece of it.",
        "I expect the Chronicle will have more to say.",
        "I think I'll remember that one.",
        "It certainly gives us something to discuss.",
        "I don't suppose this is the end of the story.",
        "Someone else may see it differently.",
        "I hope we'll hear more soon.",
        "I'll be thinking on that.",
        "There's always more to learn.",
        "That's what makes the world interesting.",
        "I'll leave you to make sense of it.",
        "It'll be interesting to look back on this.",
        "I suppose the next report will tell us more.",
        "A little knowledge is better than none.",
        "I don't think we've heard the last of it.",
        "You never know what the next day will teach you.",
        "Perhaps you'll hear another side on the road."
    };
    private static final String[] MILITARY_OPENINGS = {
        "I've been thinking about the muster rolls. ",
        "There are always stories wherever soldiers gather. ",
        "The business of armies is never far from the talk of kings. ",
        "One cannot ignore news of soldiers for long. ",
        "A banner in the field can change many lives. ",
        "The road has brought word of military affairs. ",
        "You can learn a lot from the state of a kingdom's forces. ",
        "The sound of marching feet travels far in people's thoughts. ",
        "I've been paying attention to the armies lately. ",
        "Soldiers make for more than tales of bravery. ",
        "There's news for anyone who follows the fighting men. ",
        "I wouldn't envy the folk keeping the muster books. ",
        "It's worth knowing where the banners are gathering. ",
        "Here's what I know about the affairs of soldiers. ",
        "The affairs of armies have caught my ear. ",
        "A kingdom's strength is not just its walls. ",
        "I heard something about the regiments under arms. ",
        "Some news comes dressed in armour. ",
        "Those who watch the banners have been talking. ",
        "If you follow the fortunes of soldiers, listen. "
    };
    private static final String[] MILITARY_REFLECTIONS = {
        "I wonder what the soldiers themselves would make of that.",
        "A muster roll can tell a story of its own.",
        "It takes more than a bright banner to keep an army together.",
        "I wouldn't want to be the one counting the losses.",
        "The cost of an army is not always counted in emeralds.",
        "A soldier's road is seldom an easy one.",
        "It's the folk carrying shields who feel these decisions first.",
        "A ruler may give an order, but the regiments must live with it.",
        "There's always someone waiting for a soldier to come home.",
        "A quiet muster yard is not necessarily an empty one.",
        "A kingdom's banners are only as steady as the people beneath them.",
        "I would sooner hear the news than march through it.",
        "Even the proudest army has to mind its supplies.",
        "There are few easy choices when soldiers are involved.",
        "I hope the captains have considered what comes next.",
        "The next campaign may tell us more than the last.",
        "It takes patience to keep a fighting force ready.",
        "There's a difference between raising a regiment and keeping it safe.",
        "You can hear the weight of military decisions even here.",
        "Every kingdom has to decide how many soldiers it can support.",
        "I wouldn't judge a realm by its loudest war horn alone.",
        "The road is full of stories about the folk under arms.",
        "A good commander knows a regiment is more than a number.",
        "I reckon the captains will be discussing it.",
        "Military strength has a way of shaping other kingdoms' opinions.",
        "I'd rather watch the banners from a safe distance.",
        "The old soldiers would have opinions on that, I'm sure.",
        "War and preparation alike make a kingdom show its priorities.",
        "A sword on a wall and a sword in the field are different matters.",
        "There's no hiding the cost of a long campaign forever."
    };
    private static final String[] PEACE_OPENINGS = {
        "A peaceful word is always welcome. ",
        "I've heard something about the quieter side of politics. ",
        "Not every important story needs a battle. ",
        "There's news of swords being put aside. ",
        "I've been listening for a change in the quarrels. ",
        "The talk of peace is worth a moment. ",
        "If you prefer quiet roads, you'll want to hear this. ",
        "Even the loudest war must leave room for words. ",
        "The envoys have given us something to discuss. ",
        "Some news is better heard without a war horn. ",
        "I like hearing of peace more than I like hearing of fighting. ",
        "Here's something for those tired of quarrels. "
    };
    private static final String[] PEACE_REFLECTIONS = {
        "Peace is easier to announce than to preserve.",
        "I hope the roads stay quiet long enough for folk to recover.",
        "A treaty can be a small mercy to a great many people.",
        "Even a brief respite gives ordinary folk room to breathe.",
        "I'd sooner hear a market bell than a battle horn.",
        "The hard part may be keeping the peace.",
        "A kingdom cannot mend every wound in a day.",
        "There are times when putting down a sword takes courage.",
        "I hope the rulers remember why they agreed to stop.",
        "It would be good to hear fewer names added to the losses.",
        "The roads have enough troubles without another war.",
        "A peaceful border is a blessing to everyone crossing it.",
        "Some old grievances take longer to fade than the fighting.",
        "A quiet season is worth making the most of.",
        "There is much to rebuild after a quarrel ends.",
        "I would count that among the better kinds of news.",
        "The folk on either side of a border deserve some rest.",
        "I'd like the next chapter to be a gentler one.",
        "It takes two courts to make peace and many people to live with it.",
        "Let's hope the next news isn't another declaration of war."
    };
    private static final String[] HOLD_OPENINGS = {
        "I've been looking at the borders in my mind. ",
        "There's a story in the changing maps. ",
        "The fate of a holding is never just a mark on parchment. ",
        "The banners above the old walls are worth watching. ",
        "A little news from the borderlands. ",
        "I've heard something about the places kingdoms claim. ",
        "The mapmakers will have something to think about. ",
        "There are old stones and new banners in this story. ",
        "The affairs of fortresses have caught my attention. ",
        "Borders have a way of becoming everyone's business. ",
        "If you follow the changing holdings, listen. ",
        "The road brings news of walls and banners. ",
        "Some places seem to attract more history than others. ",
        "I've been wondering about the fortunes of the frontier. ",
        "There's more to a holding than its name on a map. ",
        "I heard something about the fate of a stronghold. ",
        "Land and loyalty make a complicated tale. ",
        "Here's what I've heard about the realm's holdings. "
    };
    private static final String[] HOLD_REFLECTIONS = {
        "The people living beneath those banners will have their own opinions.",
        "A map can change faster than a person's sense of home.",
        "A wall may stand longer than the kingdom that built it.",
        "The stones will remember whatever the rulers forget.",
        "The border never seems quite finished, does it?",
        "I wonder what the next map will look like.",
        "You can claim a place on parchment, but you still have to hold it.",
        "A fortress is only as secure as those who defend it.",
        "There is always someone who remembers an older banner.",
        "Old claims make for long arguments.",
        "I wouldn't care to decide who deserves every stone.",
        "A holding can carry a century's worth of quarrels.",
        "The folk in the houses nearby must grow used to uncertainty.",
        "Even a small holding can matter to a great kingdom.",
        "A watchtower is a promise someone must keep.",
        "The maps tell you who rules, not always how the people feel.",
        "I wonder how the founder would feel about it now.",
        "Walls can keep danger out, but not every argument.",
        "A place is more than the banner over its gate.",
        "The frontier makes historians of ordinary folk.",
        "I've heard enough about borders to know they never stay simple.",
        "The same stones can belong to many stories.",
        "I hope the people there find some peace with the matter.",
        "There'll be another mark for the chroniclers to consider.",
        "Some disputes begin with a line drawn on a map.",
        "A new banner doesn't erase the old stories.",
        "I wonder who will be watching those gates tomorrow.",
        "You could spend a lifetime tracing the histories of holdings.",
        "There are few easy answers when land is concerned.",
        "A kingdom is remembered by what it builds as well as what it takes."
    };
    private static final String[] TRADE_OPENINGS = {
        "The merchants have given us something to discuss. ",
        "I keep half an ear on the counting-houses. ",
        "There are stories in the ledgers as well as the chronicles. ",
        "An emerald can tell you something about a kingdom. ",
        "Here's a little news for anyone who watches the markets. ",
        "I heard something about the fortunes of the realm. ",
        "The traders always have something to say. ",
        "I've been thinking about the business of coin. ",
        "Not every kingdom's trouble begins on a battlefield. ",
        "The price of a decision isn't always obvious. ",
        "There's news from the counting tables. ",
        "A kingdom's purse makes for interesting conversation. ",
        "If you follow the flow of emeralds, listen. ",
        "The affairs of merchants have reached our ears. ",
        "Even rulers have to balance their accounts. ",
        "Here's what I've heard of trade and treasury. ",
        "A full purse and an empty one tell different stories. ",
        "The markets have a way of revealing a realm's fortunes. ",
        "It's worth knowing how the royal accounts are faring. ",
        "A merchant's ledger can be as telling as a battlefield. "
    };
    private static final String[] TRADE_REFLECTIONS = {
        "A kingdom can't spend the same emerald twice.",
        "The counting-houses will have plenty to discuss.",
        "There's a difference between having wealth and keeping it.",
        "I wonder what the merchants make of those numbers.",
        "A good bargain can mean more than a proud speech.",
        "Coin has a way of making rulers reveal their priorities.",
        "Even the richest crown must mind its expenses.",
        "I wouldn't envy the treasurer who has to explain it.",
        "A kingdom's fortunes can turn without a sword being drawn.",
        "Merchants are quick to notice changes in the royal purse.",
        "A ledger may be dull, but it rarely lacks a story.",
        "I would sooner count coins than fallen soldiers.",
        "The roads matter as much to merchants as they do to armies.",
        "A wise ruler keeps one eye on the balance of the books.",
        "There's more to prosperity than a single chest of emeralds.",
        "I hope the folk making the decisions can count.",
        "Money moves quietly, but its effects are hard to ignore.",
        "The market hears news before some royal courts do.",
        "A trader can forgive many things, but seldom a bad bargain.",
        "The treasury tells you what a kingdom can afford to attempt.",
        "An empty promise is worth less than an honest account.",
        "Even a modest purse needs careful tending.",
        "Some kingdoms grow by trade, others spend their fortunes on war.",
        "A good road is a valuable thing when goods must travel.",
        "I'd be interested to see how the accounts look next season.",
        "There are few secrets in a ledger once someone reads it.",
        "I wonder what the next reckoning will show.",
        "Emeralds don't settle every quarrel, but they settle plenty of bills.",
        "The merchants will be watching closely.",
        "A change in trade can change the talk of a whole realm."
    };
    private static final String[] COURT_OPENINGS = {
        "I've been trying to understand the courts of these lands. ",
        "Every realm has its own way of doing things. ",
        "The ways of rulers make for endless conversation. ",
        "There's something worth knowing about that kingdom. ",
        "A banner tells you less than you'd think about its people. ",
        "I've heard an interesting thing about the royal court. ",
        "Some kingdoms are stranger than their names suggest. ",
        "The character of a realm is worth learning. ",
        "If you like hearing how other folk are governed, listen. ",
        "The affairs of the court have caught my ear. ",
        "There's more to a ruler than a title. ",
        "A kingdom's customs can surprise a traveller. ",
        "I've been thinking about the people behind the banners. ",
        "The old kingdoms have all sorts of habits. ",
        "Not every crown is worn in the same fashion. ",
        "Here's something about the ways of another realm. ",
        "I wonder how much a ruler's temperament shapes a kingdom. ",
        "The courts are never short of stories. ",
        "It's worth learning how different kingdoms think. ",
        "A little knowledge of another court can go a long way. "
    };
    private static final String[] COURT_REFLECTIONS = {
        "You cannot know a kingdom from the colour of its banner.",
        "A ruler's habits can shape an entire realm.",
        "I'd like to hear how the people of that kingdom tell the story.",
        "Every court has its own ideas about good government.",
        "The crown is only one part of the kingdom.",
        "It's worth remembering that people are more than their rulers.",
        "Customs can be strange until you learn why they matter.",
        "I wonder how the neighbouring courts regard them.",
        "One realm's wisdom is another realm's folly, I suppose.",
        "A traveller should listen before judging foreign ways.",
        "Even a familiar culture can produce an unexpected ruler.",
        "The more kingdoms I hear of, the less alike they seem.",
        "A kingdom's character shows itself in its choices.",
        "It's hard to guess a ruler's mind from afar.",
        "I'd sooner learn about a court over supper than at swordpoint.",
        "There's more to politics than crowns and ceremonies.",
        "The people of that realm may see things differently.",
        "A ruler's reputation can travel farther than an army.",
        "Every court likes to think its own ways are best.",
        "I wonder what the next generation will think of those customs.",
        "A little patience goes a long way when learning foreign traditions.",
        "It would be dull if every kingdom were the same.",
        "The world is richer for all its different ways of living.",
        "Some rulers are easier to understand than others.",
        "You can learn much about a realm by asking what it values.",
        "The old sayings don't always fit the people you meet.",
        "A crown can hide a surprisingly ordinary mind.",
        "I'd be curious to meet someone from that court.",
        "The ways of a kingdom are never quite as simple as the rumours.",
        "It's good to remember that every banner flies over real people."
    };
    private static final String[] RELATIONS_OPENINGS = {
        "I've been listening to the talk between the courts. ",
        "Diplomacy can be as tangled as a forest path. ",
        "The envoys have given us a subject for conversation. ",
        "Not all the battles between kingdoms use swords. ",
        "The rulers have been measuring their words again. ",
        "There are interesting things happening between the banners. ",
        "A kingdom's friends can matter as much as its army. ",
        "I keep an ear open for news of alliances and quarrels. ",
        "Here's something about how the courts regard each other. ",
        "The politics of the road are never straightforward. ",
        "The tone of an envoy's words can tell you plenty. ",
        "I've heard a little about the standing between kingdoms. ",
        "If you travel across borders, you'll want to know this. ",
        "There are old feelings behind some royal decisions. ",
        "Sometimes the important news is how rulers speak of each other. ",
        "Goodwill and grievance make for curious stories. ",
        "It's worth knowing which banners are welcome together. ",
        "I wonder what the diplomats are saying behind closed doors. "
    };
    private static final String[] RELATIONS_REFLECTIONS = {
        "A kind word between courts can open many doors.",
        "Old grievances can be harder to mend than broken walls.",
        "I wouldn't presume to know what every envoy thinks.",
        "A ruler's friends today may not be the same tomorrow.",
        "A treaty is only as useful as the trust behind it.",
        "It's easier to offend a neighbour than to win one back.",
        "The road between two courts can feel very long.",
        "There are times when a polite word is worth more than a sword.",
        "Even good neighbours have their disagreements.",
        "I wonder whether the merchants feel the same way as the rulers.",
        "A border is easier to cross when the courts are friendly.",
        "It's hard to travel when every banner is suspicious of the next.",
        "Diplomacy has its own battles, and no one sees every move.",
        "Some quarrels survive long after everyone forgets how they began.",
        "A wise traveller keeps track of which rulers get along.",
        "I hope the envoys know how much their words matter.",
        "An alliance may be made at court, but ordinary folk live with it.",
        "A little goodwill can make the roads seem shorter.",
        "A bad relationship can spoil a perfectly good trade route.",
        "I wonder if their opinions will change with the next season.",
        "The strongest walls cannot keep out every grievance.",
        "I have seen enough arguments to value a civil conversation.",
        "It's never wise to assume yesterday's friendship lasts forever.",
        "A kingdom has to live beside its neighbours, like it or not.",
        "There's a lot to learn from who trusts whom.",
        "Even a small insult can echo through a court.",
        "I wouldn't want to be the envoy carrying unwelcome news.",
        "A friendship between kingdoms is worth keeping.",
        "One good deed can change the tone of a long quarrel.",
        "The courts may speak softly while their soldiers watch the border."
    };
    private static final String[] HISTORY_OPENINGS = {
        "There is a longer story behind the latest news. ",
        "The old reports make for interesting reading. ",
        "I've been piecing together what happened before. ",
        "Some stories take more than one day to tell. ",
        "The past has a way of returning to the conversation. ",
        "The Chronicle remembers things that folk forget. ",
        "I've heard enough to see a pattern in the reports. ",
        "It's worth hearing the whole sequence, not just the ending. ",
        "This isn't the first chapter of that story. ",
        "A single event doesn't tell you how matters came to this. ",
        "I've been comparing the older news with the newer. ",
        "There's a history here that deserves telling. ",
        "The story makes more sense when you remember what came before. ",
        "The old accounts have something to say about it. ",
        "One piece of news led me back to another. ",
        "Here's a story that stretches across more than one report. ",
        "The chroniclers have been keeping track of this. ",
        "Some troubles leave a trail through the years. "
    };
    private static final String[] HISTORY_REFLECTIONS = {
        "The older stories can change how we hear the latest one.",
        "History is made of more than the last banner raised.",
        "It's strange how often the same names return to the Chronicle.",
        "You can learn much by comparing one report with another.",
        "I wonder how the next chapter will change the tale.",
        "A long story is seldom as simple as its ending.",
        "The past has a habit of leaving unfinished business.",
        "There are patterns you only notice after several reports.",
        "Even old news can be important when you know what followed.",
        "I wouldn't want to forget the people caught in those events.",
        "A chronicler has to remember the quiet days as well as the loud ones.",
        "The first account and the latest can sound like different worlds.",
        "I suppose every history looks different from the other side.",
        "It's worth remembering how things began.",
        "I wonder which parts people will still speak of years from now.",
        "A series of small changes can make a great story.",
        "The Chronicle can hold more than a single day's news.",
        "Some events only reveal their meaning after time has passed.",
        "A good historian asks what happened before as well as what happened next.",
        "There is more than one chapter to every feud.",
        "I hope the next entry brings better news.",
        "The old reports remind us how quickly fortunes can change.",
        "A story told over many days is a different kind of tale.",
        "You don't have to invent legends when the records are this interesting.",
        "The truth of a long tale is in the details.",
        "Every chapter leaves something for the next.",
        "I'd like to see how a historian makes sense of it all.",
        "There's no need to guess when the Chronicle has the record.",
        "Some names keep finding their way back onto the page.",
        "I wonder what people who lived through it would remember most."
    };
    private static final String[] LAND_OPENINGS = {
        "There's more to the countryside than people give it credit for. ",
        "I've been thinking about the land around us. ",
        "Every stretch of country has its own story. ",
        "The world beyond the village is worth knowing. ",
        "If you enjoy wandering, here's a little something. ",
        "The land itself gives us plenty to talk about. ",
        "I like hearing about the places people find. ",
        "A traveller ought to know something of the country. ",
        "There's a bit of local geography worth mentioning. ",
        "Not every interesting tale involves a king. ",
        "The world is a broad place, even near home. ",
        "I've heard something about the places beyond our doors. ",
        "A map doesn't tell you what it feels like to stand somewhere. ",
        "Sometimes the land makes a better story than its rulers. ",
        "I've a soft spot for the places that make our home different. ",
        "There's a little more to this landscape than meets the eye. ",
        "If you take the road, keep an eye on the country. ",
        "A person can learn much from familiar ground. "
    };
    private static final String[] LAND_REFLECTIONS = {
        "A landscape can make a person feel at home.",
        "There's always another corner of the world to discover.",
        "I'd like to see it with my own eyes someday.",
        "The land has a way of outlasting all our arguments.",
        "A traveller's map is only the beginning of the story.",
        "There's beauty in knowing the country around you.",
        "I wouldn't trade every familiar view for a royal hall.",
        "Some places are worth visiting just to stand and look.",
        "The countryside keeps its own kind of history.",
        "I wonder what it looks like in a different season.",
        "Every road has a view that stays with you.",
        "There's more wonder in the world than people remember.",
        "The land doesn't care which banner is flying today.",
        "I find it comforting that some things are bigger than kingdoms.",
        "A quiet view can tell you as much as a loud story.",
        "It's good to know where the roads might lead.",
        "I hope you have time to enjoy the journey as well as the destination.",
        "A person never quite finishes learning the land.",
        "There's no shortage of places to wonder about.",
        "I like a good story about the world beneath our feet.",
        "Some sights make all the walking worthwhile.",
        "I'd be curious to hear what you've seen out there.",
        "The world is generous with places to explore.",
        "A village is only a small part of the landscape.",
        "It's easy to forget how far the roads can reach.",
        "I'd sooner learn the paths than be lost among them.",
        "There are places that make a person want to linger.",
        "A familiar hill can feel different every morning.",
        "I wonder what stories the land will inspire next.",
        "A little knowledge of the country never goes to waste."
    };
    private static final String[] WEATHER_OPENINGS = {
        "The sky has been giving us something to talk about. ",
        "Here's a word about the weather. ",
        "You can always count on the sky to start a conversation. ",
        "I've been watching the clouds. ",
        "If you're taking the road, mind the weather. ",
        "A little talk of the skies before you go. ",
        "I wonder what the weather has in store for us. ",
        "There's something to say about the air today. ",
        "Not every bit of news comes from a messenger. ",
        "The sky has its own way of making an announcement. ",
        "I've been looking up more than usual. ",
        "It's worth checking the weather before a journey. "
    };
    private static final String[] WEATHER_REFLECTIONS = {
        "The sky rarely asks what we'd prefer.",
        "I hope your cloak is suited to the road.",
        "A roof is a fine thing when the weather turns.",
        "There's always something to watch overhead.",
        "I wouldn't wager a single emerald on tomorrow's skies.",
        "The weather keeps even the proudest ruler humble.",
        "Some days are best spent close to the hearth.",
        "The sky can change its mind faster than a merchant.",
        "I suppose we'll see what the next hour brings.",
        "A little weather talk never goes out of fashion.",
        "Best keep your boots ready for whatever comes.",
        "It's a good thing clouds don't answer to kings.",
        "A traveller learns to respect the weather.",
        "The sky has more moods than an old innkeeper.",
        "I hope the roads treat you kindly today.",
        "The world looks different under every sort of sky.",
        "One can only dress for the weather one has.",
        "I like knowing what sort of day I'm stepping into.",
        "The sky has a tale of its own, it seems.",
        "I wonder what the birds make of it."
    };
    private static final String[] LOCAL_OPENINGS = {
        "There are stories even in a quiet village. ",
        "A little word from around home. ",
        "The small things are worth talking about too. ",
        "Not every tale needs a kingdom in it. ",
        "I've been thinking about the ordinary days. ",
        "A village has its own sort of wisdom. ",
        "Here, something from the life we know. ",
        "A little talk of home, if you've the time. ",
        "The roads bring grand news, but I like the little things. ",
        "Sometimes the best stories are close to home. ",
        "I suppose you might enjoy a little village talk. ",
        "There's always something to say about daily life. ",
        "Not all wisdom comes from a royal court. ",
        "I have a thought about living in a place like this. ",
        "It's the ordinary things I remember best. ",
        "A bit of conversation to pass the time. ",
        "Even a small settlement has a hundred stories. ",
        "Here's a little thing I've been thinking about. "
    };
    private static final String[] LOCAL_REFLECTIONS = {
        "It's the little things that make a place feel like home.",
        "A village is built from ordinary days like this.",
        "I'd rather have a quiet hearth than a troublesome crown.",
        "A good neighbour is worth more than a grand title.",
        "There are worse things than a simple life.",
        "I hope you've found a place that feels like home.",
        "The days pass quickly when there's work to do.",
        "A little conversation makes the chores easier.",
        "I wouldn't trade all our ordinary moments for a throne.",
        "Some days the small pleasures are enough.",
        "There's always something waiting to be done around here.",
        "A village is only as welcoming as the people in it.",
        "I wonder what the neighbours would say about that.",
        "A little kindness goes a long way in a small place.",
        "Life doesn't need to be grand to be interesting.",
        "I like to think we know how to enjoy a quiet day.",
        "A familiar face can make a long day shorter.",
        "The world may be large, but home is a small and precious thing.",
        "I should probably get back to my chores.",
        "You learn a great deal by staying in one place long enough.",
        "A little humour helps with the hard work.",
        "A good meal and a kind word can improve most days.",
        "Some stories are too small for kings and just right for us.",
        "I reckon that's enough philosophy for one afternoon.",
        "The village will still be here when the next traveller comes.",
        "I suppose everyone has their own way of making a living.",
        "It's funny how much there is to say about an ordinary day.",
        "I like the sound of a village going about its business.",
        "A warm fire is a fine audience for a story.",
        "Well, I've enjoyed the conversation."
    };

    private static String[] themedOpenings(String category) {
        return switch (category) {
            case "MILITARY" -> MILITARY_OPENINGS;
            case "PEACE" -> PEACE_OPENINGS;
            case "HOLD" -> HOLD_OPENINGS;
            case "TRADE" -> TRADE_OPENINGS;
            case "COURT" -> COURT_OPENINGS;
            case "RELATIONS" -> RELATIONS_OPENINGS;
            case "HISTORY" -> HISTORY_OPENINGS;
            case "LAND" -> LAND_OPENINGS;
            case "WEATHER" -> WEATHER_OPENINGS;
            case "LOCAL" -> LOCAL_OPENINGS;
            default -> COURT_OPENINGS;
        };
    }
    private static String[] themedReflections(String category) {
        return switch (category) {
            case "MILITARY" -> MILITARY_REFLECTIONS;
            case "PEACE" -> PEACE_REFLECTIONS;
            case "HOLD" -> HOLD_REFLECTIONS;
            case "TRADE" -> TRADE_REFLECTIONS;
            case "COURT" -> COURT_REFLECTIONS;
            case "RELATIONS" -> RELATIONS_REFLECTIONS;
            case "HISTORY" -> HISTORY_REFLECTIONS;
            case "LAND" -> LAND_REFLECTIONS;
            case "WEATHER" -> WEATHER_REFLECTIONS;
            case "LOCAL" -> LOCAL_REFLECTIONS;
            default -> COURT_REFLECTIONS;
        };
    }
    /** Either an in-character general lead or a topic-aware lead. */
    static String opening(String theme, SplittableRandom r) {
        return r.nextInt(4) == 0 ? pick(r, GENERAL_OPENINGS)
            : pick(r, themedOpenings(category(theme)));
    }
    /** A human interpretation, never an additional invented world event. */
    static String reflection(String theme, SplittableRandom r) {
        return r.nextInt(5) == 0 ? pick(r, GENERAL_REFLECTIONS)
            : pick(r, themedReflections(category(theme)));
    }
    /** Optional short closing thought, not a second historical claim. */
    static String secondThought(SplittableRandom r) {
        return pick(r, SECOND_THOUGHTS);
    }
}
