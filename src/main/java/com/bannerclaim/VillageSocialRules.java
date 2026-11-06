package com.bannerclaim;

/** Pure, deterministic social rules; no villager instances or per-entity data. */
final class VillageSocialRules {
    private VillageSocialRules() {}

    static int clamp(int reputation) { return Math.max(0, Math.min(100, reputation)); }
    static int familiarityAllowance(int reputation, boolean hero) {
        int value = clamp(reputation + (hero ? 20 : 0));
        return value == 100 ? 5 : value / 20;
    }
    static int diplomaticAllowance(int standing, boolean ownKingdom, boolean unclaimed) {
        if (ownKingdom || unclaimed) return 5;
        if (standing <= -26) return 0;
        if (standing >= 26) return 5;
        return 3;
    }
    static int newsAllowance(int reputation, boolean hero, int standing,
                             boolean ownKingdom, boolean unclaimed) {
        return ownKingdom ? 5 : Math.min(familiarityAllowance(reputation, hero),
            diplomaticAllowance(standing, false, unclaimed));
    }
    static String tier(int reputation) {
        if (reputation >= 100) return "Village Hero";
        if (reputation >= 80) return "Respected";
        if (reputation >= 60) return "Trusted";
        if (reputation >= 40) return "Familiar";
        if (reputation >= 20) return "Recognized";
        return "Stranger";
    }
    static String diplomacy(int standing, boolean ownKingdom, boolean unclaimed) {
        if (ownKingdom) return "Your kingdom";
        if (unclaimed) return "Independent village";
        if (standing <= -26) return "Hostile";
        if (standing >= 26) return "Allied";
        return "Neutral";
    }
    /** Public reception of this particular player, not the separate kingdom-wide
     * economic mood. Uses existing local goodwill and hostile diplomacy only. */
    static String sentiment(int localStanding, int diplomacy, boolean atWar,
                            boolean ownKingdom, boolean unclaimed) {
        if (atWar) return "Hostile (at war)";
        if (!ownKingdom && !unclaimed && diplomacy <= -55) return "Hostile (kingdom relations)";
        if (localStanding <= -60) return "Hostile";
        if (!ownKingdom && !unclaimed && diplomacy <= -26) return "Wary (kingdom relations)";
        if (localStanding <= -20) return "Resentful";
        if (localStanding < 0) return "Uneasy";
        if (localStanding >= 60) return "Welcoming";
        if (localStanding >= 20) return "Friendly";
        return "Neutral";
    }
    // Dialogue is a complete thought, not a stock opening + stock ending.
    // A repeated tail used to make thousands of combinations sound identical.
    // All palettes are immutable and shared; nothing is stored on villagers.
    private static final String[] HOSTILE = {
        "You're asking the wrong people. We know whose side you're on.",
        "I've seen your banners. That's quite enough for me.",
        "Not a word about our affairs while our kingdoms are on such bad terms.",
        "Find your own friends to question. You won't find any here.",
        "Our folk have enough worries about the border without answering your questions.",
        "You can stand in the square, but you won't be hearing our business.",
        "A friendly face would be welcome. Yours isn't one today.",
        "Don't expect a warm welcome while our kingdoms are at odds.",
        "I know better than to pass news to someone serving an enemy crown.",
        "Whatever you've come to learn, you'll have to learn it elsewhere.",
        "The last thing we need is our own gossip carried back to your court.",
        "There are enough quarrels between our courts. I won't add my words to them.",
        "I'm trying to get through my day. Take your questions elsewhere.",
        "You'd have a different reception if our banners were on better terms.",
        "My neighbours wouldn't thank me for talking to you about the kingdom.",
        "There's nothing I care to discuss with a visitor from your side of the fighting.",
        "Do you truly expect us to trust you with word from our own streets?",
        "No, I don't think I'll be telling you what the messengers brought.",
        "Your kingdom isn't welcome in our conversations. That's all I have to say.",
        "I've got work to do, and I'd rather do it than argue with you.",
        "Some questions are best left unasked in a place like this.",
        "Our guards might let you pass, but that doesn't make us friends.",
        "What happens behind our walls stays behind our walls, as far as you're concerned.",
        "I'd sooner talk to the millstone. At least it isn't carrying news to our enemies.",
        "You've a bold way of asking for favours from folk your kingdom opposes.",
        "Those colours put people on edge around here. I won't pretend otherwise.",
        "Not everyone in a village has to answer to a passing enemy.",
        "Keep your questions about our kingdom to yourself, will you?",
        "No offence? Oh, there's plenty of offence. Our kingdoms are hardly friends.",
        "If you want a tale, find someone who trusts your banners.",
        "I won't be the fool who helps your side by talking too freely.",
        "You're free to keep walking. I'd prefer it if you did.",
        "Our people have their own worries without entertaining an enemy visitor.",
        "I imagine conversations are easier when two kingdoms get along.",
        "There's a time for sharing stories. This isn't it, not between our kingdoms.",
        "I don't care what you were told at your court. We have nothing to discuss.",
        "My neighbours know where I stand. I'm not passing our news to you.",
        "I've heard enough about your kingdom without hearing your questions as well.",
        "Go on, then. There's no secret waiting for you in this conversation.",
        "I have a good memory for unfriendly banners, and yours is among them."
    };
    private static final String[] STRANGER = {
        "Sorry, have we met? I don't usually share village business with strangers.",
        "You're new here, aren't you? I hardly know what to make of you yet.",
        "I've not seen you around before. Best we get acquainted first.",
        "There's plenty of talk in this village, but we don't tell it all to passing travellers.",
        "I can't say I know you well enough for that sort of conversation.",
        "You'll forgive me for being careful. We get all sorts along this road.",
        "It's a small place. People notice when someone unfamiliar starts asking questions.",
        "I don't mean to be rude, but I don't even know your name.",
        "Come by a few times. Folk here take a while to warm to a new face.",
        "I wouldn't tell a stranger all my troubles, and the village is much the same.",
        "I've seen travellers come and go. It takes more than a greeting to know someone.",
        "You seem all right, but that's about all I can say just yet.",
        "I'd rather hear a little about you before telling you about everyone else.",
        "We've only just crossed paths. Give us a chance to get to know you.",
        "The market's open to everyone. Our private conversations aren't quite so open.",
        "I tend to mind my words around someone I've never met before.",
        "We don't have much to say to newcomers until they've spent some time here.",
        "I wouldn't know where to begin with you. You're still a stranger to me.",
        "Ask me another day, perhaps. I might know you better by then.",
        "A traveller can be a friend or a nuisance. I haven't worked out which you are.",
        "I'd be more comfortable talking once we've seen you about the village.",
        "I don't know your story yet. It seems fair to keep ours close for now.",
        "You're welcome to the road, but not every story told beside it.",
        "Some things are for neighbours, you understand. We haven't become neighbours yet.",
        "Nothing personal. I simply don't know who I'm talking to.",
        "I've got no quarrel with you, but we're hardly old friends.",
        "There are things I'd tell someone I know. You're not quite there yet.",
        "It's the first time I've seen your face. What did you expect me to say?",
        "You might find the folk here more talkative once they recognize you.",
        "The last stranger who came asking questions left us with a lot of them ourselves.",
        "I keep my own counsel until I know who is listening.",
        "Come back when we're a little less unfamiliar with one another.",
        "You're welcome to visit, but I'm not ready to tell you our affairs.",
        "You look curious. Curiosity isn't quite the same thing as trust.",
        "I'd sooner talk about the weather with someone I've just met.",
        "You'll have to forgive a village for being slow to trust a new face.",
        "We haven't shared so much as a meal. I'd hardly call us confidants.",
        "The neighbours know one another. We don't know you yet.",
        "I don't think we've had a proper conversation before, have we?",
        "Maybe in time. Right now, I don't know you from the next traveller."
    };
    private static final String[] RECOGNIZED = {
        "I've seen you about, sure, but there's still plenty I wouldn't tell a passing acquaintance.",
        "Oh, it's you again. We're getting to know each other, just not that well yet.",
        "You're becoming a familiar sight. The village still keeps some matters to itself.",
        "I remember your face now. Give us a few more conversations before the deeper stories.",
        "We've spoken before, haven't we? I'm still getting a sense of you.",
        "There's a difference between knowing a face and trusting a person with everything.",
        "I don't mind a chat, but some village matters are better left among friends.",
        "I reckon we'll have more to talk about once you've spent longer with us.",
        "You're not a complete stranger now. That's a start, isn't it?",
        "We can talk about the road. The rest takes a little more knowing each other.",
        "It's good to see a face I recognize, even if we're not old friends yet.",
        "You've been around a bit, but I still wouldn't put every rumour in your hands.",
        "I've nothing against you. I just don't share all our affairs so quickly.",
        "We know you're passing through. We don't quite know what sort of neighbour you'd be.",
        "I think we're on speaking terms now. Some stories still belong to the village.",
        "I know you well enough to say hello, not well enough to tell you everything.",
        "People are starting to recognize you. Trust grows a bit more slowly than that.",
        "I could tell you a few things, but I'd rather leave the rest for another visit.",
        "You haven't given us reason to worry. Still, we take our time with new friends.",
        "The baker knows your face now. The rest of us are catching up.",
        "We're beginning to know one another. Let's not rush into every village secret.",
        "There's no need to be a stranger, but there's no need to hear everything at once either.",
        "You'll get more out of folk here once they've seen you stay a while.",
        "I remember you from the other day. We haven't had that many talks yet.",
        "Some news travels freely. Other things I keep for people closer to home.",
        "You're welcome to stop and talk. I'm still careful about what I pass along.",
        "I can see you're curious, but we're only just becoming acquainted.",
        "You've made a decent impression so far. Let's leave it there for today.",
        "The village is warming to you, though not everyone opens up at once.",
        "I wouldn't call you a stranger anymore. I wouldn't call you family either.",
        "We can share a few words without sharing every worry on our minds.",
        "I recognize you, and that's more than I could say last time."
    };
    private static final String[] FAMILIAR = {
        "Good to see you again. There are still a few things we keep between close friends.",
        "Oh, hello! I'm happy to talk, though some matters aren't mine to pass around.",
        "You're getting to know this place. The quieter stories take longer to come out.",
        "I wouldn't mind sitting for a chat, but I haven't anything I'm ready to share just now.",
        "I know you mean well. Some things still need a little discretion.",
        "You've become a familiar face, and that's no small thing around here.",
        "I'd tell you what I can, but I can't speak for every household in the village.",
        "There you are! I was just finishing my work. Not much I care to get into at the moment.",
        "I enjoy our talks. I just don't always have a story for you.",
        "The neighbours are beginning to take to you. That's worth more than a handful of gossip.",
        "We can speak easily enough now, though I still keep some people's business private.",
        "I'd rather tell you something worth hearing than repeat every whisper from the square.",
        "You're a welcome sight these days. I haven't got much to pass along this time.",
        "Aye, I remember you. There are some things I'd rather leave for another conversation.",
        "It's good having someone to talk to. The village still has its private matters, mind.",
        "I can share a fair bit with you now, but not everything belongs to me to tell.",
        "Come sit by the fire sometime. I might have more to say when the work is done.",
        "You know how it is. Some days a person feels like talking, others less so.",
        "I don't mind you asking. I'd just rather keep this particular matter quiet.",
        "We're well past introductions, at least. There's still more trust to be earned.",
        "I like seeing you about. That doesn't mean I've got a tale ready every time.",
        "You'd be surprised how much the village keeps to itself, even among friends.",
        "Ah, you've caught me between chores. Let's have a proper talk another time.",
        "I'm glad you're here. I simply don't feel like passing on the latest whispers.",
        "You know the streets now. You'll learn the stories behind them in time.",
        "I trust you with a good deal. Some conversations are for closer regiment.",
        "You've earned a friendly greeting. The rest will come naturally.",
        "I've got a warm word for you, just not a new tale this moment.",
        "You're one of the faces I look forward to seeing. I've little to add right now.",
        "I wouldn't turn you away from a chat. There's just something I'd rather keep private.",
        "The village talks more freely around you now, though it still has its quiet corners.",
        "You're making friends here. Even friends don't share every thought on demand."
    };
    private static final String[] TRUSTED = {
        "There you are! I was wondering when we'd see you again. I'm keeping quiet on this one, though.",
        "I'd usually have something for you. Today I'd rather talk about something else.",
        "It's always good to see you. There's a bit of village business I'd rather not repeat.",
        "You've earned our trust, and I appreciate it. Not every whisper needs retelling.",
        "Come by the hearth later. I haven't much I want to get into right now.",
        "A familiar friend is welcome, even on a day when I've no story to share.",
        "I'd tell you if it were mine to tell. This one's somebody else's business.",
        "You know I don't mind talking with you. I'm just keeping this to myself.",
        "If it's a good story you want, you'll have to catch me another time.",
        "The village is glad to have you around. I'm simply not in a storytelling mood.",
        "I was about to head home, but it's nice to see you all the same.",
        "I could talk your ear off most days. This isn't one of them.",
        "We trust you here. That doesn't mean every rumour ought to be repeated.",
        "You're a good friend to this place. I wish I had more I could tell you.",
        "Well met! I haven't much to add to our conversations today.",
        "It's not that I don't trust you. I just don't have a tale I want to pass on.",
        "We could talk all evening about the old days. The latest whispers can wait.",
        "You're always welcome to stop. I have a little work to finish first.",
        "There's more to friendship than news, you know. How's the road treating you?",
        "I wouldn't hesitate to speak plainly with you. I simply have nothing on my mind just now.",
        "I'm pleased you came by. Shall we leave the village business for another time?",
        "I know you'd listen well. I'm not ready to tell that particular tale.",
        "We've had many good conversations. I don't want to turn every meeting into a report.",
        "I hope you'll stay for a while. I'm taking a break from the gossip myself.",
        "There'll be plenty to talk about another day. It's good enough just seeing you now.",
        "You've done well by us. I don't need a fresh rumour to say I'm glad you're here.",
        "I know we can speak openly. Sometimes I'd rather enjoy a quiet moment.",
        "We've grown close enough that I can say this plainly: not right now.",
        "I could share a dozen old stories, but I'd rather not repeat this one today.",
        "It's lovely to see you again. I've no particular tale to tell this time."
    };
    private static final String[] RESPECTED = {
        "Ah, a friend! I've got a quiet moment, but no tale I feel like telling just now.",
        "You're practically one of us these days. Forgive me if I keep this one to myself.",
        "It's always a pleasure seeing you. Some days I simply want to enjoy the peace.",
        "You know these streets nearly as well as I do. I've no fresh thought to offer at the moment.",
        "Come and have a seat sometime. I can't promise I'll have a story every visit.",
        "There's a face I like seeing! I'm between errands, so I'll keep this brief.",
        "We owe you a good deal of kindness. I've just got nothing to add right now.",
        "You're among friends here. I'm only taking a little time away from all the chatter.",
        "I was hoping to see you! I wish I had something worth telling today.",
        "The neighbours would be glad to see you. I've not got much on my mind myself.",
        "I could happily talk with you for hours. At the moment, I'm enjoying the quiet.",
        "You're welcome at our hearths. I don't have to fill every silence with gossip, do I?",
        "Well, look who's here! I've been busy, but I'm glad you stopped by.",
        "It's nice not having to watch every word around you. I've still nothing to add just now.",
        "You've become part of village life. Some days village life is simply uneventful.",
        "I'm glad we're on such good terms. I think I'll keep this particular thought to myself.",
        "A friendly visit is enough for me today. We needn't always have news to share.",
        "You know I'd tell you if I had something useful. I haven't much right now.",
        "It's good to see you safe. That's more important than whatever rumour is going around.",
        "You can always ask. I might not always have an answer, but you can ask.",
        "We've known each other a while now. I hope you don't mind a quiet conversation.",
        "You don't need to bring a question every time you visit. You're welcome regardless.",
        "There's no great mystery to tell today, friend. I'm just tending to my work.",
        "I'm happy to see you. I'd rather talk about how you've been than pass on gossip.",
        "Our village thinks well of you. I hope you know that, even when we're short on stories.",
        "You're good regiment. I only wish I had a better tale for you today.",
        "A familiar friend and a peaceful afternoon. Sometimes that's plenty.",
        "The kettle's warm, the road's quiet, and I've nothing urgent to tell you."
    };
    private static final String[] NO_NEWS = {
        "I haven't heard anything new today. How have you been?",
        "Nothing fresh from the road, I'm afraid. It's been a quiet morning.",
        "I'd tell you if there were news worth telling. There isn't any just now.",
        "We've talked through everything that's reached us for the moment.",
        "No new word from the messengers. I hope the roads stay peaceful.",
        "I haven't a fresh story, but you're welcome to stay a while.",
        "The market's quiet and the news is quieter. Not a bad thing, really.",
        "I wish I had something interesting for you. Maybe another day.",
        "Nothing new that I've heard. Perhaps the next traveller will have a tale.",
        "It's been an ordinary day here, which suits me fine.",
        "I'd rather have a quiet day than another battle to talk about.",
        "You haven't missed much. The village has been going about its work.",
        "No fresh reports in the square, as far as I've heard.",
        "The road's brought us nothing new. Care for a chat anyway?",
        "I've no new account to pass on, friend. It's nice to see you, though.",
        "The latest stories are the ones we've already spoken of.",
        "There's not much to report today. Sometimes that's a blessing.",
        "I'm all caught up on the news myself. Perhaps we'll hear more tomorrow.",
        "It's a slow day for gossip. Good for getting the chores done.",
        "If something happens, I'm sure someone in the square will hear of it.",
        "I could tell an old tale, but I haven't a new one to add.",
        "Nothing worth a notice on the bell today, as far as I know.",
        "We've no fresh word to share. I hope your travels are going well.",
        "I'm short on news, not on goodwill. Stay and rest a moment."
    };
    private static final String[] OWN_NO_NEWS = {
        "Your Grace, there's no fresh word from the village at present.",
        "Nothing new has reached us today, Your Grace. The roads are quiet.",
        "We've no further reports just now, Your Grace.",
        "Your Grace, our messengers haven't brought anything new.",
        "I'm glad to see you, Your Grace. The village has nothing urgent to report.",
        "There's little to report today, Your Grace, and I'm glad of the peace.",
        "Your Grace, if word reaches us, we'll be sure to pass it along.",
        "I haven't heard anything beyond what we've already discussed, Your Grace.",
        "The village is carrying on as usual, Your Grace. No fresh news.",
        "We have nothing new for the Chronicle today, Your Grace.",
        "Your Grace, the latest accounts are the ones we've already shared.",
        "I'm afraid the roads have brought no fresh word, Your Grace.",
        "Your Grace, it's been an ordinary day here, and that's no bad thing.",
        "The villagers have nothing further to bring before you, Your Grace.",
        "Your Grace, we're short on news today, not on loyalty.",
        "There's no new account from the border, Your Grace.",
        "Your Grace, the market's quiet and we've little to report.",
        "I wish I had a fresh story for you, Your Grace, but I don't.",
        "No one has brought any new tidings, Your Grace.",
        "Your Grace, the village has kept to its usual work today."
    };
    private static final String[] WARY_DIPLOMACY = {
        "I know you better now, but our rulers still aren't on the best of terms.",
        "It's not you I'm worried about. It's the trouble between our kingdoms.",
        "We can be civil, can't we? I just won't repeat every matter of state.",
        "I've nothing against a decent conversation, though the border makes things awkward.",
        "You're welcome to talk, but you know how the two courts regard each other.",
        "I'd rather we stayed on friendly terms ourselves, whatever our rulers decide.",
        "The neighbours are nervous about your kingdom. You can understand why I'm careful.",
        "I don't want to make an enemy of you. I don't want to anger my own people either.",
        "We can share a greeting without sharing the business of the court.",
        "I hope our kingdoms find a way to get along. Until then, I mind what I say.",
        "You've been kind enough here, but there's still unease between the banners.",
        "I'd sooner talk about the fields than what our rulers are planning.",
        "The village knows you. The court has its own opinions, I'm afraid.",
        "Our kingdoms aren't fighting, but I wouldn't call them close friends either.",
        "It's a shame politics gets in the way of a perfectly good conversation.",
        "You know how folk get when borders are tense. I'm trying not to add to it.",
        "We can talk as neighbours, but there are matters I won't carry across the border.",
        "I don't mean to sound cold. The kingdom's affairs are a touchy subject here.",
        "We've had a few uneasy dealings with your court. I'd rather not make things worse.",
        "Perhaps one day the two kingdoms will trust each other as much as we do."
    };
    private static final String[] ALLIED_DIPLOMACY = {
        "Always good to see someone from a friendly kingdom. I've not much to pass along this time.",
        "Our rulers are on good terms, and I'm glad of it. Shall we catch up another day?",
        "You're welcome here, friend. I just don't have a story ready for you.",
        "It's nice having allies on the road. I'm in the middle of something, though.",
        "Your people have been good neighbours. I'm happy to see you, even without news.",
        "A friendly banner makes for an easier conversation. I haven't much to add right now.",
        "You needn't worry about a cold reception here. I've simply been busy.",
        "It's good that our kingdoms get along. Perhaps we'll have more to discuss later.",
        "The village welcomes friends of the realm. I'm just taking a quiet moment.",
        "I've heard good things of your court. I haven't a fresh tale myself today.",
        "It's a pleasure to greet an ally. I'm afraid I haven't much to share this time.",
        "Come by the market later, friend. I'll be done with my work by then.",
        "We're lucky to have friendly neighbours. Some days there's simply not much to say.",
        "I'm glad you stopped by. It's been a rather ordinary day for me.",
        "Our banners stand together, and that's worth a warm greeting at least.",
        "It's a comfort to see friendly travellers. I've no particular news on my mind.",
        "The roads feel safer when our kingdoms get along. I hope that lasts.",
        "I hope you'll enjoy your visit. I'm short on stories at the moment.",
        "It's nice to speak without worrying about border quarrels for once.",
        "You're among friends of your kingdom here, even on a quiet day."
    };
    private static final String[] AMBIENT_HOSTILE = {
        "Keep your voice down. Someone from the enemy kingdom is nearby.",
        "Not here. Those banners have ears.",
        "We'll talk after that traveller has gone.",
        "I don't fancy our business reaching the wrong court.",
        "Hush a moment. We don't know who's listening.",
        "That's one of their people, isn't it? Best leave the subject alone.",
        "I wouldn't repeat that tale within earshot of an enemy.",
        "The roads aren't safe for every conversation these days.",
        "No, not while someone from that kingdom is standing there.",
        "Keep the village's affairs between ourselves for now.",
        "There's an enemy traveller about. Let's talk of something else.",
        "I don't like the look of those unfriendly banners.",
        "We can finish this conversation indoors.",
        "I won't have our words carried back across the frontier.",
        "Our kingdom's enemies needn't hear our every thought.",
        "That visitor serves the wrong banner for this conversation.",
        "Don't look now, but we've got unfriendly regiment.",
        "We'll have a quieter talk when the square is empty.",
        "You know how things are between the kingdoms. Best be careful.",
        "A whisper travels farther than you'd think when kingdoms don't get along."
    };
    private static final String[] AMBIENT_STRANGER = {
        "Who's that new face by the well?",
        "I haven't seen that traveller before. Have you?",
        "We can finish our conversation later.",
        "I wonder what brings the newcomer to our village.",
        "Let's keep the private matters for another time.",
        "The road brings strangers every day, but not many stay.",
        "Do you recognize that traveller? I don't.",
        "I hope the visitor finds what they're looking for.",
        "Best not discuss the neighbours in front of someone we don't know.",
        "There's someone new in the square. I wonder where they've come from.",
        "We ought to welcome a traveller before telling them all our troubles.",
        "I think I'll finish that story when we're alone.",
        "You never know who'll be passing through these days.",
        "I don't mean to be unfriendly. I simply don't know that face.",
        "There's no harm in a greeting, but let's save the rest.",
        "I wonder whether the newcomer will be here tomorrow.",
        "We haven't had time to get acquainted with that visitor.",
        "I'd rather not have the whole village's affairs repeated on the road.",
        "That traveller seems curious. I wonder about what.",
        "Perhaps we'll know that face better in a few days."
    };
    private static final String[] AMBIENT_FAMILIAR = {
        "There's our visitor again. I think they're starting to know the place.",
        "Oh, I recognize that traveller. They've been here before.",
        "It's nice seeing familiar faces along the road.",
        "I reckon we'll have more to tell them once we've spoken a bit longer.",
        "The village is beginning to warm to that one.",
        "I like a quiet chat, even when there's no news to pass on.",
        "They've been kind enough so far. Let's see how things go.",
        "That's the traveller who was here the other day, isn't it?",
        "You get to know people a little at a time in a place like this.",
        "We can say hello without turning it into a whole afternoon's gossip.",
        "I wouldn't mind having a proper talk with that visitor sometime.",
        "The road brings them back often enough. They must like it here.",
        "We're not strangers anymore, at least.",
        "Some visitors come once and vanish. That one keeps returning.",
        "Perhaps we'll have more to share when we know them better.",
        "There's no rush. Good neighbours take time to become good friends.",
        "It's pleasant to see someone getting to know our little village.",
        "I remember that face from the market."
    };
    private static final String[] AMBIENT_FRIENDLY = {
        "Oh, there's our friend! I wonder how the journey went.",
        "It's good to see that familiar face back in the square.",
        "They've been a real friend to this village, haven't they?",
        "We should ask how they've been keeping.",
        "I hope they stay long enough to visit the market.",
        "That's someone I don't mind having around.",
        "A friendly face makes a long day feel shorter.",
        "I was hoping they'd come through again.",
        "You know, this place feels more welcoming when friends return.",
        "I ought to say hello before they leave.",
        "It's a comfort having someone we trust nearby.",
        "I wonder whether they've heard the latest from the road.",
        "There's no need to whisper around that one.",
        "It's nice when a traveller becomes a friend.",
        "I hope they know they're welcome here.",
        "We've shared many a conversation with that visitor.",
        "Perhaps they'll have a story for us this time.",
        "There they are! It's been a while since our last chat."
    };
    /** Strong avalanche so sequential conversations vary rather than sticking to one index. */
    private static long mix64(long z) {
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }
    private static String pick(String[] lines,long seed) {
        return lines[(int)Math.floorMod(mix64(seed),lines.length)];
    }
    /** Ten possible distinct village rumors at maximum familiarity. */
    static int newsSlots(int allowance) { return Math.max(0,Math.min(10,allowance*2)); }
    /** A stable per-player/per-villager/per-day seed; no villager NBT or tracking. */
    static long villagerDailySeed(java.util.UUID villager,java.util.UUID player,
                                  String village,long day) {
        return villager.getLeastSignificantBits()
            ^Long.rotateLeft(villager.getMostSignificantBits(),17)
            ^player.getMostSignificantBits()
            ^Long.rotateLeft(player.getLeastSignificantBits(),31)
            ^((long)village.hashCode()*0xD1B54A32D192ED03L)
            ^day*0x9E3779B97F4A7C15L;
    }
    /** Stable 10-point roll; five familiarity tiers preserve 20% steps. */
    static boolean shouldShare(int allowance,long seed) {
        return Math.floorMod(mix64(seed ^ 0xC6A4A7935BD1E995L),10L)<newsSlots(allowance);
    }
    /**
     * Complete, tier-aware responses. There are no reusable sign-offs or
     * obligatory prefaces: a villager may speak in a single natural thought.
     * "noNews" is used only when the shared village actually has no report.
     */
    static String dismissal(int allowance,int reputation,int standing,
                            boolean ownKingdom,boolean unclaimed,boolean noNews,long seed) {
        if(ownKingdom) return pick(OWN_NO_NEWS,seed);
        if(!unclaimed && standing<=-26) return pick(HOSTILE,seed);
        if(noNews) return pick(NO_NEWS,seed);
        if(allowance<=0) return pick(STRANGER,seed);
        // Diplomatic reception affects the social tone, but personal trust
        // still determines how often actual information is volunteered.
        if(!unclaimed && standing<0 && Math.floorMod(mix64(seed ^ 0x13F28B3A19L),4L)==0)
            return pick(WARY_DIPLOMACY,seed ^ 0x01A938FA67L);
        if(!unclaimed && standing>=26 && Math.floorMod(mix64(seed ^ 0xB93E8B17L),4L)==0)
            return pick(ALLIED_DIPLOMACY,seed ^ 0x9248A7E11L);
        String[] lines = switch(Math.min(4,allowance)) {
            case 1 -> RECOGNIZED;
            case 2 -> FAMILIAR;
            case 3 -> TRUSTED;
            default -> RESPECTED;
        };
        return pick(lines,seed ^ 0xD36FDE9B6D2C1E45L);
    }
    /** Ambient talk is about village life, not a failed player-news roll.
     * No claimed current weather, politics, events, or creature sightings are invented. */
    private static final String[] AMBIENT_LIFE = {
        "I was up before dawn. There's always another job waiting.",
        "If you ask me, a quiet evening and a warm supper are riches enough.",
        "That door needs fixing before the next hard wind.",
        "I thought I'd finished my chores. Then I looked around again.",
        "Some days the village feels busy from sunrise to moonrise.",
        "I'd rather mend a fence today than rebuild it tomorrow.",
        "You can tell who's been working by the mud on their boots.",
        "The square is never quite as quiet as you expect it to be.",
        "I meant to get an early start, but the morning had other plans.",
        "A good meal can turn a difficult day around.",
        "The baker and the farmer never seem to agree who works harder.",
        "I'd like to sit by the hearth and do nothing for an hour.",
        "The work goes quicker when there's someone to talk to.",
        "Someone ought to fix that creaking hinge. Perhaps tomorrow.",
        "I can hardly remember the last day when there was nothing to do.",
        "The little things keep a village going. That's what I say.",
        "My feet ache, but at least there's supper to look forward to.",
        "It takes a lot of hands to keep even a small settlement running.",
        "I'd best finish this before the light goes.",
        "You'd think I'd know every face here by now, but folk surprise you.",
        "The well bucket's gone missing again. Things never stay where I leave them.",
        "I like the smell of bread when someone opens the oven.",
        "There are days when a quiet bench feels better than any feast.",
        "I've been meaning to sweep the doorstep since morning.",
        "I wonder how many stories have been told beside the village well.",
        "A village sounds different when the children are all asleep.",
        "The morning always comes sooner when you've stayed up talking.",
        "It's remarkable how quickly a little garden becomes a lot of work.",
        "I could spend an afternoon watching the square without getting bored.",
        "Nothing tastes quite as good as supper after a hard day's work."
    };
    private static final String[] AMBIENT_LAND = {
        "I wonder what the road looks like beyond the next hill.",
        "The countryside has a different face at every hour of the day.",
        "A long walk does wonders when your thoughts get tangled.",
        "I like listening to the birds when the village is quiet enough.",
        "A good path is worth more than a fine pair of boots.",
        "I wouldn't wander too far after dark without a lantern.",
        "Sometimes I think the trees have heard more stories than we have.",
        "There's always something new to notice along the road.",
        "I never quite trust a trail I haven't walked in daylight.",
        "If the weather holds, I might take the long way home.",
        "The wind has a way of changing a person's plans.",
        "Some folk love the rain. I prefer a roof between us.",
        "I wonder how far a traveller could walk before the world felt unfamiliar.",
        "You can learn a great deal by listening instead of hurrying.",
        "I like the smell of earth after a good rain.",
        "There's nothing wrong with admiring a view you've seen a hundred times.",
        "Some paths look entirely different when you walk them the other way.",
        "The birds always seem to know when morning has arrived.",
        "I've a favourite place to sit and listen to the wind.",
        "A little shade can make a long walk feel much shorter.",
        "I wonder what sort of flowers will grow along the road next season.",
        "The hills look peaceful from here. I know better than to trust every path.",
        "Sometimes I go out just to see what the clouds are doing.",
        "A field can look empty until you stop and listen to it.",
        "I like the way the world smells when the air turns cool.",
        "The countryside has its own rhythm, if you pay attention."
    };
    private static final String[] AMBIENT_WORK = {
        "I wonder whether the traders will have anything useful next time.",
        "Emeralds come and go. A good pair of boots is another matter.",
        "I should have bought that spare tool when I had the chance.",
        "The price of a thing means little if it breaks the next day.",
        "I don't mind trading. It's the haggling that wears me out.",
        "Someone ought to keep a proper tally of all these supplies.",
        "A full storehouse makes winter feel less intimidating.",
        "You can't eat emeralds, no matter how many you have.",
        "There's more honest work in a good loaf than people give it credit for.",
        "I wish there were a simpler way to carry sacks across the square.",
        "I could do with a fresh set of tools before the next busy season.",
        "A market's only as good as the people who bring things to it.",
        "I'd trade a dozen fine stories for a sturdy new shovel.",
        "You'd be surprised how long people can argue over one emerald.",
        "If I had a spare afternoon, I'd spend it repairing things.",
        "No matter what the kings decide, the fields still need tending.",
        "The carpenter's always busy when the weather turns rough.",
        "I've never met a farmer who thought the work was finished.",
        "A decent tool is worth repairing before you buy another.",
        "Someone was arguing over the price of bread again. It happens every week.",
        "You can mend a boot twice, but sooner or later it wants replacing.",
        "If I had another pair of hands, I'd find work for those too.",
        "A market is never quiet for long, even on a slow day.",
        "I've been saving for a new lantern. The old one still works, mostly.",
        "I like watching the smith at work. Makes the hard part look easy.",
        "One day I'll learn to haggle without losing my patience."
    };
    static String ambientChatter(int allowance,int reputation,int standing,
                                 boolean ownKingdom,boolean unclaimed,long seed) {
        long choice=mix64(seed ^ 0x6A09E667F3BCC909L);
        int topic=(int)Math.floorMod(choice,100L);
        // Casual chatter never becomes a rejection of player familiarity.
        // Confidential news is gated separately by WorldChronicle.
        if(topic<40)return pick(AMBIENT_LIFE,seed ^ 0x9B05688C2B3E6C1FL);
        if(topic<72)return pick(AMBIENT_LAND,seed ^ 0x1F83D9ABFB41BD6BL);
        return pick(AMBIENT_WORK,seed ^ 0x5BE0CD19137E2179L);
    }
    static String ambientRefusal(int allowance,int reputation,int standing,
                                 boolean ownKingdom,boolean unclaimed,long seed) {
        if(!ownKingdom&&!unclaimed&&standing<=-26)
            return pick(AMBIENT_HOSTILE,seed);
        if(allowance<=0) return pick(AMBIENT_STRANGER,seed);
        return pick(allowance>=3?AMBIENT_FRIENDLY:AMBIENT_FAMILIAR,seed);
    }
    // Player-kingdom commentary uses the real holding and company counts.
    // These lines are not simulated villager happiness or invented rankings.
    private static final String[] OWN_VULNERABLE = {
        "Your Grace, our holdings are few and our regiments fewer. I hope you'll strengthen our kingdom.",
        "I wish I could say our banners were well guarded, Your Grace, but we've precious few regiments and holdings.",
        "Our realm is small and lightly defended, Your Grace. I hope you've plans for the days ahead.",
        "Your Grace, I worry when I think how little land and military strength we can call our own.",
        "We have a kingdom, Your Grace, but not yet the holdings or regiments to make me sleep easy.",
        "I'd feel safer if we had more soldiers to watch our few holdings, Your Grace.",
        "Your Grace, a small realm can be a proud one. Still, we ought to build our strength.",
        "There are not many banners or regiments to count in our realm, Your Grace.",
        "I know every kingdom begins somewhere, Your Grace, but our defences need attention.",
        "We haven't much territory or many regiments, Your Grace. It's hard not to worry.",
        "Your Grace, our kingdom is young in strength, whatever its age in years.",
        "I hope you'll give us more holdings and soldiers to rely upon, Your Grace."
    };
    private static final String[] OWN_STRONG = {
        "Your Grace, look at the holdings beneath our banners and the regiments ready to defend them! There's reason for pride.",
        "Our realm has grown into something substantial, Your Grace. We have holdings and soldiers to show for it.",
        "Your Grace, I like knowing our holdings have so many regiments to call upon.",
        "There are plenty of banners on our maps and regiments on our muster rolls, Your Grace.",
        "We've built a sizeable kingdom, Your Grace. The holdings and soldiers make that plain.",
        "Your Grace, I don't think anyone can call our kingdom a little outpost anymore.",
        "Our holdings and regiments are both numerous now, Your Grace. I hope we keep them safe.",
        "It's a comfort to see a broad realm backed by a substantial army, Your Grace.",
        "Your Grace, the work of building this kingdom shows in its holdings and its regiments.",
        "The banners of our realm fly over many holdings, Your Grace, and we have regiments in the field.",
        "I feel proud of what our kingdom has built, Your Grace, though there's always more to protect.",
        "Your Grace, our realm is no small thing. Look at how far its holdings and muster rolls have grown."
    };
    private static final String[] OWN_FEW_HOLDINGS = {
        "Your Grace, we haven't many holdings. I hope we can give our people more room to grow.",
        "Our kingdom's map is still a modest one, Your Grace. A few more holdings would be welcome.",
        "Your Grace, our borders don't reach far yet. Perhaps that will change in time.",
        "There are only a few places beneath our banners, Your Grace. I hope we can protect them well.",
        "I can name our holdings without much effort, Your Grace. We haven't many to count.",
        "Our kingdom is still small in territory, Your Grace, whatever its ambitions.",
        "I wonder whether we'll see more holdings founded, Your Grace. Our realm is rather compact.",
        "Your Grace, our kingdom's holdings are few, and each one matters all the more.",
        "We've a modest number of holdings, Your Grace. There's work ahead if we want to grow.",
        "I'd like to see our banners over more safe holdings one day, Your Grace."
    };
    private static final String[] OWN_FEW_COMPANIES = {
        "Your Grace, there's precious little between our homes and an enemy army. We could use more regiments.",
        "I worry about our thin muster rolls, Your Grace. There aren't many regiments to call upon.",
        "Our holdings need defending, Your Grace, and we've very few regiments in the field.",
        "Your Grace, a kingdom needs more than walls. We ought to have more regiments to guard them.",
        "The number of regiments serving our kingdom is small, Your Grace. I hope it grows.",
        "I'd feel better knowing there were more soldiers under our banners, Your Grace.",
        "Our realm's fighting regiments are few, Your Grace. Every one of them matters.",
        "Your Grace, the muster rolls look rather short for a kingdom with holdings to protect.",
        "We have places worth defending but not many regiments, Your Grace.",
        "I hope the next muster brings more regiments into service, Your Grace."
    };
    private static final String[] OWN_STEADY = {
        "Our kingdom still stands, Your Grace. I hope the roads stay peaceful and the banners fly a while longer.",
        "Your Grace, we've holdings to watch and regiments to keep ready. There's always work in ruling.",
        "I hope our kingdom keeps finding its feet, Your Grace. We've built something worth protecting.",
        "There's more to a kingdom than the number of banners, Your Grace, but ours have a place in the world.",
        "Your Grace, the realm has holdings and soldiers of its own. What comes next is in your hands.",
        "Our kingdom has a foothold in these lands, Your Grace. I hope it remains secure.",
        "I'd like our banners to fly in peace, Your Grace. The regiments have enough to watch already.",
        "Your Grace, I think often about what it takes to keep a kingdom standing.",
        "We have something to build upon, Your Grace. I hope the coming days are kind to it.",
        "Your Grace, I wish our holdings and regiments a quieter season."
    };
    private static final String[] OTHER_HOSTILE = {
        "There's little love for {k} in {v}. Your banners aren't welcome here.",
        "You expect praise for {k}? Not from the folk of {v}.",
        "The name of {k} is spoken with clenched teeth in these parts.",
        "I wouldn't expect a warm word for {k} around here.",
        "Your kingdom and ours are on bitter terms. You won't hear us boasting of {k}.",
        "The court here has little patience for {k}, and neither do I.",
        "The folk of {v} aren't inclined to celebrate your kingdom.",
        "I know whose banners you serve. That doesn't make me fond of {k}.",
        "You'll have a hard time finding admirers of {k} in this village.",
        "There's too much bad blood between our courts for me to praise {k}."
    };
    private static final String[] OTHER_ALLIED = {
        "I've heard kind words for {k} in {v}. Allies make the roads feel safer.",
        "The folk here are glad to count {k} among their friends.",
        "If our banners march beside {k}, I'll sleep a little easier.",
        "It's good to hear of friendship between {v} and {k}.",
        "Your kingdom is welcome in these parts, by the court's reckoning.",
        "The friendship with {k} is something I hope both courts keep.",
        "I like seeing travellers from a friendly kingdom such as {k}.",
        "There are enough enemies in the world. I'm glad {k} isn't one of ours.",
        "A friend of {v} is welcome to a kind word here, and {k} is counted among them.",
        "Our rulers think well of {k}. I hope that goodwill lasts.",
        "It does the heart good to hear that {k} and {v} are on friendly terms.",
        "I would rather see the banners of {k} arrive in friendship than in war."
    };
    private static final String[] OTHER_SMALL = {
        "They say {k} has little land and few regiments to defend it. Every realm begins somewhere, I suppose.",
        "I hear {k} hasn't many holdings or regiments. I wonder how its rulers plan to grow.",
        "Your kingdom has a modest map and a short muster roll, by all accounts.",
        "There's not much territory or military strength behind {k}'s banners just now.",
        "A few holdings and regiments are all {k} can claim at present. It's a start.",
        "I wouldn't call {k} a great military power yet. Its holdings and regiments are few.",
        "The realm of {k} sounds small and lightly defended, from what I've heard.",
        "I hope {k} looks after the little it has. Small kingdoms have their own troubles."
    };
    private static final String[] OTHER_BROAD = {
        "{k} has planted its banners over many holdings. There's no ignoring a realm that broad.",
        "I hear {k}'s holdings cover a fair stretch of the map.",
        "Your kingdom has a considerable number of holdings, I'll grant you that.",
        "{k} has made its mark on the land. Its holdings are numerous.",
        "There are plenty of places beneath {k}'s banners, from what I hear.",
        "A ruler with as many holdings as {k} must have plenty to think about.",
        "The maps show {k} with a sizeable collection of holdings.",
        "Whatever I think of its court, {k} has gathered many holdings."
    };
    private static final String[] OTHER_MUSTER = {
        "{k} can call several regiments to its banners. That's no small muster.",
        "I hear {k} has a considerable number of regiments in the field.",
        "Your kingdom keeps plenty of regiments ready, by all accounts.",
        "There are many fighting regiments serving {k} these days.",
        "{k}'s muster rolls sound long enough to keep a clerk busy.",
        "Even from here, word of {k}'s many regiments has reached us.",
        "I'd not dismiss the army of {k}. It has numerous regiments.",
        "Your kingdom's soldiers are not few, whatever its other fortunes."
    };
    private static final String[] OTHER_ORDINARY = {
        "I've heard of {k}. A kingdom like any other, with its own hopes and quarrels.",
        "{k} has its own holdings and regiments, just as kingdoms do.",
        "Your realm has made a place for itself, though I won't pretend to know every detail.",
        "There's always something to learn about {k}, as with any other crown.",
        "I've heard the name {k} on the road. Its fortunes are its own.",
        "I suppose {k} has its share of work to do, like every kingdom.",
        "I can't say {k} is the only realm worth talking about, but I know its name.",
        "Your kingdom is one more set of banners in a complicated world."
    };
    static String ownKingdomOpinion(String kingdom,int holdings,int companies,long seed){
        String[] options = holdings <= 1 && companies <= 1 ? OWN_VULNERABLE
            : holdings >= 5 && companies >= 5 ? OWN_STRONG
            : holdings <= 2 ? OWN_FEW_HOLDINGS
            : companies <= 1 ? OWN_FEW_COMPANIES : OWN_STEADY;
        return pick(options, seed ^ (seed >>> 21));
    }
    static String standingOpinion(String subject, String kingdom, int standing, int holdings,
                                  int companies, long seed) {
        String name = subject == null || subject.isBlank() ? "your realm" : subject;
        String[] options = standing <= -26 ? OTHER_HOSTILE
            : standing >= 26 ? OTHER_ALLIED
            : holdings <= 1 && companies <= 1 ? OTHER_SMALL
            : holdings >= 5 ? OTHER_BROAD
            : companies >= 5 ? OTHER_MUSTER : OTHER_ORDINARY;
        return pick(options, seed ^ (seed >>> 19))
            .replace("{k}", name).replace("{v}", kingdom);
    }
}
