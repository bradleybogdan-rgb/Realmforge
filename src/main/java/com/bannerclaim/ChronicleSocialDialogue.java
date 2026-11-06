package com.bannerclaim;

import java.util.SplittableRandom;

/** Social voices are varied, but the choice of theme is based on real stats. */
final class ChronicleSocialDialogue {
    private ChronicleSocialDialogue() {}
    private static String one(SplittableRandom r,String... lines) { return lines[r.nextInt(lines.length)]; }
    static String core(ChronicleDialogue.Fact f, SplittableRandom r) {
        return switch (f.theme()) {
            case "village_sentiment_exhausted" -> one(r,
                "The fighting has worn {a} thin. I don't know how many more banners can be buried before folk have had enough.",
                "They say {a} still stands, but its wars have taken a cruel toll. I wish the roads would quiet down.",
                "War, war, always war around {a}. Even the bravest folk grow tired of hearing the muster drums.",
                "I'd rather hear the mill turning than another battle horn. {a} has paid dearly for this fighting.",
                "The halls of {a} have had enough sorrow from war, by the sound of it.");
            case "village_sentiment_warweary" -> one(r,
                "The folk along {a}'s roads are starting to count the cost of the fighting.",
                "Every campaign leaves a mark, and {a} has begun to feel it.",
                "There's still fighting under {a}'s banners, and folk are growing tired of the losses.",
                "A fine thing to boast of victories, but I wonder what this war is costing {a}.");
            case "village_sentiment_recovering" -> one(r,
                "The wars are quiet around {a} for now. It takes longer to mend a realm than to sign a treaty.",
                "At least {a} has peace to recover in. The old losses haven't faded yet.",
                "The banners of {a} are at rest, but the weight of earlier wars still lingers.",
                "Give {a} a few quiet seasons. Even a tired kingdom can find its feet again.");
            case "village_sentiment_lean" -> one(r,
                "The counting-houses of {a} haven't much cause to smile. Lean times for the purse.",
                "I hear the treasury of {a} is having a difficult season. Emeralds don't grow on trees, you know.",
                "A crown may be grand, but the books in {a} aren't looking cheerful.",
                "Times are tight in {a}, by the merchants' reckoning. Best mind what you spend.");
            case "village_sentiment_wartime" -> one(r,
                "There's war under {a}'s banners. I hope the fighting doesn't reach these roads.",
                "The realm of {a} is fighting again. I keep a little food set by, just in case.",
                "You can never be too sure of a peaceful market while {a} is at war.",
                "The soldiers of {a} have their work cut out. I'd sooner tend a field than march with them.");
            case "village_sentiment_content" -> one(r,
                "The merchants have good things to say of {a}'s fortunes. A healthy treasury makes for quieter talk.",
                "There's coin coming into {a} and no war at its door. I wouldn't complain of such a season.",
                "A peaceful road and a kingdom earning more than it spends? {a} has reason to be thankful.",
                "If I were keeping accounts for {a}, I'd sleep a little easier these days.");
            case "village_sentiment_steady" -> one(r,
                "Things are carrying on around {a}. Not every season needs a great tale to tell.",
                "The world keeps turning, and {a} keeps its banners flying. That's something, I suppose.",
                "Some folk only want to hear of wars. Me, I'm glad when the affairs of {a} are quiet.",
                "Life goes on near {a}'s holdings. Bread still needs baking, even when kings are counting their coins.");
            case "village_opinion_enemy" -> one(r,
                "There's fighting between {a} and {b}. I don't expect much kindness between those banners just now.",
                "The courts of {a} and {b} have come to swords. I wish ordinary folk weren't caught between them.",
                "If you're travelling between {a} and {b}, keep your wits about you. They're at war.",
                "No friendly words between {a} and {b} while their soldiers are fighting.");
            case "village_opinion_hostile" -> one(r,
                "You won't hear much praise for {b} from the court of {a}. There's old bad blood there.",
                "Ask what {a} thinks of {b} and you'll get a sour look. Those rulers can scarcely stand each other.",
                "There's little love between {a} and {b}. Even the merchants know to mind their words.",
                "The rulers of {a} have precious little patience for {b}, from what I've heard.");
            case "village_opinion_wary" -> one(r,
                "The court of {a} watches {b} carefully. Not enemies at war, but not friends either.",
                "I'd not call {a} and {b} friends. There's a chill between their envoys.",
                "The folk in {a}'s court don't quite trust {b}. You can hear it in how they speak.",
                "There's a wary peace between {a} and {b}. The words are civil enough, but not warm.");
            case "village_opinion_friend" -> one(r,
                "The rulers of {a} have a good opinion of {b}. A welcome change from all the quarrelling.",
                "There's warmth between the courts of {a} and {b}. May their roads stay open.",
                "The envoys of {a} speak kindly of {b}. You don't hear that of every neighbour.",
                "I'd rather hear of friends like {a} and {b} than another border feud.");
            case "village_opinion_warm" -> one(r,
                "There's some goodwill between {a} and {b}, or so the traders tell it.",
                "The courts of {a} and {b} seem to be on decent terms these days.",
                "It's pleasant to hear that {a} has kind words for {b}.",
                "The envoys of {a} have been getting along with {b}, by the latest accounts.");
            case "history_contested_hold" -> one(r,
                "Old walls remember more banners than the mapmakers care to draw. {fact}",
                "There's a tale of conquest and reconquest in those stones. {fact}",
                "Ask the oldest travellers about that holding and they'll tell you this: {fact}",
                "You'd think a fortress could settle on one master. {fact}",
                "Every new banner leaves another story behind. {fact}");
            case "history_hard_campaign" -> one(r,
                "They've had a bitter run of fighting. {fact}",
                "The muster rolls tell a sorrowful tale. {fact}",
                "You can hear the weight of those losses in the way people speak. {fact}",
                "It's not been a kind season for the soldiers. {fact}",
                "Some victories are remembered; so are losses. {fact}");
            case "history_old_feud" -> one(r,
                "Some quarrels won't stay buried. {fact}",
                "There's a feud the roads keep bringing back to us. {fact}",
                "The treaties come and go, but old grievances remain. {fact}",
                "I could tell you the story of those two courts, but the chronicles tell it better. {fact}",
                "That quarrel has filled more than one winter evening with talk. {fact}");
            case "history_trade_turns" -> one(r,
                "There's a story in every merchant's ledger. {fact}",
                "The roads remember a bargain as surely as a battle. {fact}",
                "The merchants have had their own ups and downs. {fact}",
                "If you listen to the traders, you'll hear this old account: {fact}");
            case "history_long_hard_times" -> one(r,
                "Not every hardship comes with a sword drawn. {fact}",
                "Even the counting-house has its sad tales. {fact}",
                "The merchants have been muttering about this for a while. {fact}",
                "They say you can hear a kingdom's troubles in its ledgers. {fact}");
            default -> f.publicText();
        };
    }
}
