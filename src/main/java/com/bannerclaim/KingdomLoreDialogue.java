package com.bannerclaim;

import java.util.Locale;
import java.util.SplittableRandom;

/**
 * The village's voice for REAL kingdom-state snapshots. No state is simulated
 * here, and no battle, army, treaty, prophecy or wealth is invented. The
 * chronicle selects an eligible fact; this class only tells it like a person.
 *
 * Culture, government, court faction and ruler temperament can be combined
 * without changing any of their gameplay modifiers. No per-villager state.
 */
final class KingdomLoreDialogue {
    private KingdomLoreDialogue() {}

    private static String one(SplittableRandom r, String... lines) {
        return lines[r.nextInt(lines.length)];
    }
    private static String people(String culture, SplittableRandom r) {
        return switch (culture) {
            case "orcish" -> one(r, "orcs", "orc folk", "orcish houses", "orc clans");
            case "dwarven" -> one(r, "dwarves", "dwarven folk", "dwarven houses", "folk of the stone halls");
            case "undead" -> one(r, "undead folk", "deathless folk", "undead houses", "folk who walk after death");
            case "desert_sultanate" -> one(r, "desert folk", "sultanate houses", "folk of the hot sands", "desert-born courtiers");
            case "woodland_ranger" -> one(r, "woodland folk", "ranger houses", "forest wardens", "folk of the deep woods");
            case "rohan" -> one(r, "horse-lords", "riders", "folk of the horse-lords", "riding houses");
            case "elvish" -> one(r, "elves", "elven folk", "elven houses", "folk of the elder songs");
            case "demon" -> one(r, "demonfolk", "demonic houses", "folk of the demonic realm", "demon lords' subjects");
            default -> one(r, "people", "folk", "great houses", "banner folk");
        };
    }
    private static String rulerHabit(String personality, SplittableRandom r) {
        return switch (personality) {
            case "cautious" -> one(r, "would sooner count every shield than start a fight",
                "think twice before risking their soldiers", "won't march until the odds look sound",
                "are slow to gamble lives on a border quarrel", "prefer a sure road to a glorious disaster");
            case "aggressive" -> one(r, "are quick to answer a slight with marching boots",
                "need little persuading to take a favourable fight", "are seldom shy of sending out the banners",
                "would sooner press an advantage than let it cool", "have a taste for a bold campaign");
            case "opportunistic" -> one(r, "have a sharp eye for a neighbour's weak wall",
                "wait for a gate to be left unguarded", "notice a thin garrison before most rulers do",
                "like a battle best when the odds favour them", "watch the border for a chance worth taking");
            case "mercantile" -> one(r, "would rather hear coins clink than swords clash",
                "mind the trade roads before they rattle sabres", "keep a merchant's eye on every treaty",
                "weigh the cost of war against a profitable bargain", "have a head for business");
            case "expansionist" -> one(r, "are always looking beyond their present borders",
                "have a hunger for new holdings", "like seeing fresh banners rise on distant hills",
                "rarely seem satisfied with the lands they already rule", "keep their mapmakers busy");
            case "isolationist" -> one(r, "keep foreign affairs at arm's length",
                "would sooner tend their own walls than chase distant quarrels", "have little patience for meddling outsiders",
                "prefer their own hearths to foreign courts", "keep a wary watch on strangers");
            case "diplomatic" -> one(r, "would rather send an envoy than an army",
                "can find a use for a treaty where others see only swords", "prefer the council table to a bloody field",
                "are quick to seek terms when war turns costly", "place great stock in good relations");
            case "militarist" -> one(r, "like their muster rolls long",
                "never seem content with an empty barracks", "keep more soldiers than most rulers care to feed",
                "believe a full army makes for a sound night's sleep", "prize a standing host");
            case "frugal" -> one(r, "count their emeralds twice before spending one",
                "would rather save a coin than parade an idle regiment", "keep the treasury close and the purses tied",
                "have a miser's respect for a sound reserve", "will not pay for soldiers they cannot afford");
            case "vengeful" -> one(r, "remember a slight long after the ink on a treaty dries",
                "do not easily forgive a stolen holding", "keep old grudges as carefully as old maps",
                "are slow to let a hostile neighbour off the hook", "have a long memory for a lost banner");
            case "pragmatic" -> one(r, "know when a battle isn't worth the dead",
                "will trade pride for survival when the odds turn", "prefer a living army to a heroic defeat",
                "have little patience for hopeless campaigns", "can abandon a bad war before it ruins the realm");
            case "stubborn" -> one(r, "cling to a chosen course like ivy to stone",
                "will not easily turn a marching host around", "hold to their campaigns longer than most",
                "can be hard to persuade once their mind is made", "are not easily shaken from a decision");
            case "ambitious" -> one(r, "dream of a wider realm",
                "see every frontier as a beginning", "are never quite satisfied with the size of their dominion",
                "take chances in pursuit of a grander kingdom", "would dearly love another banner on the map");
            case "protective" -> one(r, "guard their own soldiers carefully",
                "are loath to waste lives in an uncertain attack", "put the safety of their holdings first",
                "take the defence of home seriously", "are quick to pull endangered regiments back");
            case "treacherous" -> one(r, "will not let an old trade bargain stand in the way of conquest",
                "have a colder view of friendship when land is at stake", "may prize a useful border over a profitable partner",
                "are willing to break a comfortable arrangement for a better opportunity", "keep their ambitions close to their chest");
            case "patient" -> one(r, "can wait while others rush",
                "would rather fill the coffers before marching", "know that a well-timed campaign beats a hurried one",
                "have the patience to let a plan ripen", "prefer a full storehouse to a hasty gamble");
            default -> "have their own ways of ruling";
        };
    }
    private static String government(String primary) {
        return switch (primary) {
            case "merchant_republic" -> "merchant republic";
            case "military_dictatorship" -> "military dictatorship";
            case "feudal_monarchy" -> "feudal monarchy";
            case "imperial_dominion" -> "imperial dominion";
            case "theocracy" -> "theocracy";
            case "tribal_confederacy" -> "tribal confederacy";
            case "warrior_kingdom" -> "warrior kingdom";
            case "nomadic_horde" -> "nomadic horde";
            case "trade_league" -> "trade league";
            case "militant_order" -> "militant order";
            case "expansionist_empire" -> "expansionist empire";
            case "isolationist_realm" -> "isolationist realm";
            default -> primary.replace('_', ' ');
        };
    }
    private static String faction(String secondary) {
        return secondary.replace('_',' ');
    }
    private static String firstUpper(String s) {
        return s.isEmpty() ? s : s.substring(0,1).toUpperCase(Locale.ROOT) + s.substring(1);
    }
    private static String themeLine(ChronicleDialogue.Fact f, SplittableRandom r) {
        return switch (f.theme()) {
            case "realm_character" -> {
                // An occasional contrast between a realm's visual culture and
                // its ACTUAL ruler temperament. The surprise belongs to the
                // villager's opinion, not to an invented cultural mechanic.
                if (r.nextInt(3) == 0 && f.culture().equals("orcish")
                        && f.personality().equals("cautious")) yield one(r,
                    "The orcs of {a} have a cautious ruler. Odd, isn't it? I'd expected a louder war drum.",
                    "{a} is an orc kingdom, yet its rulers don't rush into fights. Surprised me too.",
                    "You'd think an orcish court would be quick to war, but {a}'s leaders weigh every risk.",
                    "Those orcs in {a} have a careful sort of ruler. Won't march without thinking twice.",
                    "Orc banners over {a}, and a ruler who hates gambling soldiers. Goes to show you never know a kingdom by its folk.",
                    "I heard {a} is ruled by orcs who take their time before a fight. A stranger thing than I expected.");
                if (r.nextInt(3) == 0 && f.culture().equals("undead")
                        && f.personality().equals("diplomatic")) yield one(r,
                    "An undead realm, {a}, yet its rulers prefer envoys to war. There's a tale to make you think.",
                    "You'd expect grim news from the deathless folk of {a}, but their court favours treaties.",
                    "{a} has undead banners and a ruler fond of diplomacy. The world has surprises enough.",
                    "Even an undead court can favour peace. {a}'s rulers are known for their envoys.");
                if (r.nextInt(3) == 0 && f.culture().equals("elvish")
                        && f.personality().equals("aggressive")) yield one(r,
                    "The elves of {a} have a ruler quick to take up arms. Not all their songs are gentle ones, I suppose.",
                    "{a} is an elven realm, but its court isn't shy of a fight. Remember that on the road.",
                    "Elven banners fly in {a}; their rulers are bold about war, whatever the poets might say.");
                if (r.nextInt(3) == 0 && f.culture().equals("dwarven")
                        && f.personality().equals("expansionist")) yield one(r,
                    "Those dwarves in {a} aren't content with the walls they already have. Their rulers want more land.",
                    "A dwarven kingdom with its eyes on the horizon, that's {a}. Their court is hungry for new holdings.",
                    "The stone halls of {a} have rulers who keep looking beyond the next hill.");
                if (r.nextInt(3) == 0 && f.culture().equals("demon")
                        && f.personality().equals("frugal")) yield one(r,
                    "Demonfolk in {a}, but it's their ruler's tight purse that the merchants complain of.",
                    "The demonic court of {a} counts emeralds as carefully as any village shopkeeper.",
                    "I'd expected fire and fury from {a}, not a ruler so careful with the treasury.");
                String folk = people(f.culture(), r), habit = rulerHabit(f.personality(), r);
                yield one(r,
                    "They say {a}'s rulers, who govern " + folk + ", " + habit + ".",
                    "There's something curious about {a}. " + firstUpper(folk) + " beneath the banners, yet their rulers " + habit + ".",
                    "If you know the " + folk + " of {a}, you ought to know their rulers " + habit + ".",
                    "A traveller told me {a} is a realm of " + folk + ". Their leaders " + habit + ".",
                    "Never judge a crown by its banner. The " + folk + " of {a} have rulers who " + habit + ".",
                    "I've heard it said of {a}'s " + folk + " that their rulers " + habit + ".",
                    "You'll find " + folk + " under {a}'s banners, and rulers who " + habit + ".",
                    "There's more to {a} than its " + folk + ". The ones in charge " + habit + ".");
            }
            case "realm_court" -> {
                String gov = government(f.primary()), habit = rulerHabit(f.personality(),r);
                String article = gov.matches("^[aeiou].*") ? "an " : "a ";
                yield one(r,
                    "{a} is " + article + gov + ", and its rulers " + habit + ".",
                    "They have " + article + gov + " in {a}. Funny thing is, the rulers " + habit + ".",
                    "You can tell much from a kingdom's court. {a} has " + article + gov + ", whose leaders " + habit + ".",
                    "They govern {a} as " + article + gov + ". The people at the top " + habit + ".",
                    "The high seats of {a} belong to " + article + gov + "; those who sit in them " + habit + ".",
                    "I've heard {a} is " + article + gov + ". Their lords " + habit + ".");
            }
            case "realm_factions" -> {
                String folk = people(f.culture(),r), group = faction(f.secondary());
                yield one(r,
                    "Among the " + folk + " of {a}, the " + group + " have a place at court.",
                    "{a} is home to " + folk + ", but it's the " + group + " I keep hearing about.",
                    "They say the " + group + " hold influence among {a}'s " + folk + ".",
                    "A realm of " + folk + ", {a} is, with " + group + " among its powers.",
                    "You hear plenty of stories about {a}. The " + group + " are one of its great factions.",
                    "I once asked what makes {a} different. 'The " + group + ",' they told me, 'and its " + folk + ".'");
            }
            case "realm_relations_warming" -> one(r,
                "The frost between {a} and {b} has thawed a little since the last reckoning.",
                "There's been a small warming between the courts of {a} and {b}.",
                "The envoys of {a} seem to have found kinder words for {b} lately.",
                "{a} thinks a little better of {b} than it did before.",
                "Even old quarrels can soften. Relations between {a} and {b} have improved.");
            case "realm_relations_cooling" -> one(r,
                "The air has turned colder between {a} and {b} of late.",
                "There are fewer kind words for {b} in the court of {a} than before.",
                "A little more bad blood has gathered between {a} and {b}.",
                "{a}'s opinion of {b} has worsened since the last reckoning.",
                "The envoys of {a} and {b} have had a rougher time of it lately.");
            case "realm_income_rising" -> one(r,
                "The holdings of {a} are bringing in more emeralds than at the last reckoning.",
                "There's been a better harvest of taxes from {a}'s holdings, by the latest books.",
                "The land itself is earning more for {a}'s court than it did before.",
                "The stewards of {a} counted a rise in their holdings' income.",
                "The last accounts show {a}'s lands yielding more coin.");
            case "realm_income_falling" -> one(r,
                "The holdings of {a} are bringing in less than they did at the last reckoning.",
                "There's been a fall in the coin coming from {a}'s holdings.",
                "The stewards of {a} have less income from the land to count these days.",
                "The last accounts show a dip in what {a}'s holdings earn.",
                "A realm can own land and still see its earnings fall. That's happened in {a}.");
            case "realm_upkeep_rising" -> one(r,
                "The price of keeping {a}'s army and garrisons has gone up.",
                "{a}'s captains are costing the treasury more than at the last reckoning.",
                "Feeding the watch and maintaining the regiments has grown dearer in {a}.",
                "The military bills in {a} have climbed since the previous count.",
                "The treasurers of {a} have a heavier burden of soldier upkeep now.");
            case "realm_upkeep_falling" -> one(r,
                "The cost of keeping {a}'s regiments and garrisons has eased.",
                "The military bills in {a} have fallen since the last reckoning.",
                "{a}'s treasurers have a little less to pay for the army than before.",
                "The price of maintaining {a}'s forces has come down.",
                "The latest accounts show lighter upkeep costs for {a}'s troops.");
            case "realm_garrisons_rising" -> one(r,
                "There are more soldiers watching {a}'s walls than at the last muster.",
                "The garrison rolls of {a} have grown since the previous count.",
                "{a} has put more boots on its ramparts lately.",
                "The keepers of {a}'s holdings have more guards than before.",
                "The watch has been strengthened in {a} since the last reckoning.");
            case "realm_garrisons_falling" -> one(r,
                "The number of guards at {a}'s holdings has fallen since the last muster.",
                "There are fewer boots on {a}'s ramparts than before.",
                "The garrison rolls of {a} have grown shorter.",
                "The watch at {a}'s holdings has thinned since the last count.",
                "{a} has fewer soldiers guarding its walls than at the previous reckoning.");
            case "realm_recovery_clock" -> one(r,
                "{a} has put down its swords, but the weariness of war will take time to pass.",
                "The fighting has ended for {a}; now comes the slower work of recovery.",
                "There's peace in {a}, though the old burden of war has not yet lifted.",
                "A war can end in a day, but a realm like {a} takes longer to find its strength again.",
                "{a} is at peace and mending, one quiet reckoning at a time.");
            case "realm_customs_fatigue_steadfast" -> one(r,
                "The court of {a} has ways of enduring military losses better than most.",
                "There's a stubborn resilience in {a}'s war councils; defeat weighs a little less heavily there.",
                "The kingdom of {a} has an uncommon tolerance for the burdens of war.",
                "The banners of {a} have a reputation for bearing losses without tiring so quickly.");
            case "realm_customs_fatigue_fragile" -> one(r,
                "War losses weigh more heavily on {a} than they do on many realms.",
                "The court of {a} feels the cost of a lost regiment keenly.",
                "{a} has little appetite for the weariness that comes after a military defeat.",
                "Each great loss seems to tire {a}'s war council more than usual.");
            case "realm_customs_trade_good" -> one(r,
                "The merchants of {a} seem to squeeze a little more emerald out of every foreign bargain.",
                "There's a knack for profitable trade among the great houses of {a}.",
                "Foreign trade is worth more to {a} than it is to many other realms.",
                "The counting-houses of {a} have an advantage on their trading routes.");
            case "realm_customs_trade_poor" -> one(r,
                "Foreign bargains don't pay quite so handsomely for {a}.",
                "The merchants of {a} find their foreign trade less profitable than most.",
                "There's a cost to {a}'s ways: its trade routes yield less emerald than they might.",
                "The counting-houses of {a} earn poorer returns from their trading routes.");
            case "realm_customs_recruit_cheap" -> one(r,
                "The captains of {a} can raise soldiers for fewer emeralds than most.",
                "They say recruiting a regiment is a cheaper business in {a}.",
                "{a}'s rulers have found ways to make military recruitment less costly.",
                "There's an advantage in {a}'s muster: new soldiers cost less to raise.");
            case "realm_customs_recruit_dear" -> one(r,
                "It costs {a} more emeralds than usual to raise new soldiers.",
                "The recruiting captains of {a} send dear bills to the treasury.",
                "A new regiment is an expensive proposition in {a}.",
                "The soldiers of {a} don't come cheaply to the muster.");
            case "realm_customs_garrison_stout" -> one(r,
                "There's something to be said for {a}'s fortress defenders; they have an edge when the walls are tested.",
                "The garrisons of {a} fight with an advantage on their own ramparts.",
                "A wall held by {a} is harder to storm than its numbers alone would suggest.",
                "The keepers of {a}'s forts have a reputation for stubborn defence.");
            case "realm_customs_garrison_weak" -> one(r,
                "The defenders of {a}'s forts have a harder time in battle than most garrisons.",
                "Those walls in {a} don't grant their soldiers the same fighting advantage as elsewhere.",
                "The garrisons of {a} are at a disadvantage when defending their holdings.",
                "{a}'s fortress watch is less effective in a fight than its numbers alone suggest.");
            case "realm_customs_reclaim_eager" -> one(r,
                "The old holdings matter dearly to {a}; its rulers put extra weight on reclaiming them.",
                "A fortress built by {a} is not easily forgotten, even under another banner.",
                "The court of {a} gives special thought to the land its forebears founded.",
                "Should an old {a} holding be taken, its rulers would put special weight on winning it back.");
            case "realm_customs_reclaim_reluctant" -> one(r,
                "{a}'s rulers place less weight on old territorial claims than many kingdoms do.",
                "The court of {a} isn't as eager as most to chase every lost ancestral holding.",
                "Not every old wall is worth another war, say the rulers of {a}.",
                "In {a}, the memory of an old holding counts for less when choosing a new war.");
            case "realm_customs_speed_fast" -> one(r,
                "{a}'s regiments cover the roads faster than most marching hosts.",
                "There's a quickness to {a}'s marching regiments, by their usual pace.",
                "The banners of {a} make better time across the land than many others.",
                "A soldier of {a} is used to a brisk march, so they say.");
            case "realm_customs_speed_slow" -> one(r,
                "The regiments of {a} take longer on the road than most.",
                "There's no great haste in the march of {a}'s banners.",
                "The host of {a} is slower to cover the countryside than many rivals.",
                "If you follow {a}'s marching regiments, best bring patience.");
            case "realm_customs_attack_strong" -> one(r,
                "The regiments of {a} have an advantage when they go on the attack.",
                "There's a hard edge to {a}'s assaults, beyond the number of soldiers it fields.",
                "{a}'s warriors strike more effectively when they take the offensive.",
                "The captains of {a} have a knack for the first hard blow.");
            case "realm_customs_attack_weak" -> one(r,
                "The soldiers of {a} are less effective when attacking than some rivals.",
                "There's a disadvantage to {a}'s offensive fighting, whatever its numbers.",
                "The captains of {a} have a harder time pressing an attack.",
                "{a}'s regiments don't have the same edge on the offensive as many others.");
            case "realm_cash_surplus" -> one(r,
                "The treasurers of {a} have more coming in than their soldiers and garrisons cost to keep.",
                "The purse in {a} is growing by ordinary business, even after the guards are fed.",
                "{a}'s counting-house has a pleasant problem: the day's earnings outstrip the army's upkeep.",
                "You know a realm is breathing easily when its holdings and traders pay for the host. {a} is managing that.",
                "Merchants say {a} is taking in more than it spends maintaining its troops.",
                "There's money left after the soldiers are paid in {a}. That's no small comfort.",
                "They can keep the lamps lit and the watch fed in {a} without emptying the purse.");
            case "realm_cash_deficit" -> one(r,
                "The emeralds go out faster than they come in at {a}; keeping soldiers is dear work.",
                "I wouldn't envy {a}'s treasurer. The army costs more than the realm's usual income brings.",
                "They say {a}'s guards eat through more coin than the markets and holdings earn.",
                "The counting-house in {a} has a hole in its ledger where the military bills ought to fit.",
                "An army marches on full bellies, and {a} is paying dearly for every one of them.",
                "{a}'s ordinary income won't quite cover the price of keeping its forces.",
                "If you ask me, the watchmen of {a} are costing their rulers a pretty purse.");
            case "realm_cash_balanced" -> one(r,
                "{a}'s treasurers have the army's upkeep and the realm's earnings nearly in balance.",
                "There isn't much left over after paying the soldiers in {a}, but the books are near even.",
                "A careful balance of coin and duty keeps {a}'s ordinary accounts close to level.",
                "The purse neither fills nor empties quickly from ordinary upkeep in {a}.",
                "You could lay a feather on either side of {a}'s accounts, so close are income and upkeep.");
            case "realm_growth_rising" -> one(r,
                "The surveyors of {a} have been busy; the realm's plans for another holding are moving along.",
                "{a} has been gathering the means to raise new walls and plant another banner.",
                "There's work toward another holding in {a}. The builders may have their day yet.",
                "You can almost hear the mapmakers sharpening their quills. {a} is making progress toward expansion.",
                "The next holding isn't built yet, but {a} has made headway toward one.");
            case "realm_growth_stalled" -> one(r,
                "There's little progress toward a new holding in {a} at present.",
                "The surveyors in {a} have more waiting than work to show for their next outpost.",
                "Not every kingdom can plant a banner each season. {a}'s next holding is a slow business.",
                "{a} is making scant headway toward another holding, so I hear.",
                "The mapmakers of {a} will have to be patient for their next new mark.");
            case "realm_holdings_many" -> one(r,
                "{a}'s banners fly over a great many holdings now. That's a lot of walls to watch.",
                "The roads of {a} run past holding after holding. A wide realm to keep in order.",
                "A messenger could wear out his boots visiting all of {a}'s holdings.",
                "{a} has more fortifications than a traveller could name over one supper.",
                "The mapmakers have had their hands full drawing {a}'s growing realm.");
            case "realm_holdings_few" -> one(r,
                "{a} has only a few holdings beneath its banners, though every one counts.",
                "It's a modest patch of land {a} holds, at least by the count of its fortifications.",
                "There aren't many walls flying {a}'s colours yet.",
                "A small realm, {a}, measured by the holdings it keeps.",
                "You could count {a}'s holdings without losing your place over dinner.");
            case "realm_garrisons_stout" -> one(r,
                "{a} keeps stout garrisons in its holdings. Those walls aren't empty.",
                "The watch in {a} has soldiers enough to make an uninvited visitor think twice.",
                "You'd hear boots on the ramparts of {a}; their holdings are well manned.",
                "There are plenty of guards beneath {a}'s walls, by the muster.",
                "{a} has not neglected the soldiers who stay behind the gates.");
            case "realm_garrisons_thin" -> one(r,
                "Some of {a}'s walls have precious few soldiers to stand watch.",
                "At least one of {a}'s garrisons is thin enough to worry a gatekeeper.",
                "I'd not envy the sentries at {a}'s least-guarded holding; there are few of them.",
                "A tall wall is little comfort without guards. {a} is short of them in places.",
                "Some holdings of {a} are lightly guarded by the numbers I've heard.");
            case "realm_trade_many" -> one(r,
                "Caravans and bargains keep {a}'s merchants busy; the realm has several trading partners.",
                "The traders of {a} seem to know more than one road to a foreign market.",
                "There are plenty of agreements between {a} and other counting-houses.",
                "{a}'s merchants have made a web of trade across the borders.",
                "It's hard to talk of {a} without someone mentioning its trading partners.");
            case "realm_trade_one" -> one(r,
                "There's a trading partner beyond {a}'s borders; the merchants have at least one road open.",
                "{a} isn't cut off from trade. There's a bargain keeping one foreign route busy.",
                "One road of trade still links {a} to another kingdom.",
                "The merchants of {a} have a foreign partner to do business with.",
                "A single foreign trade agreement brings business to {a}.");
            case "realm_trade_none" -> one(r,
                "The merchants of {a} have no active foreign trade agreements to speak of.",
                "No foreign trade bargain is presently on the books for {a}.",
                "You won't find an active royal trade route from {a} to another kingdom just now.",
                "The counting-houses of {a} have no foreign trade agreement at present.",
                "{a} is getting by without a formal trade route to its neighbours.");
            case "realm_border_pressure" -> one(r,
                "There's a hunger for more land in {a}, though the border has proved difficult to push outward.",
                "The surveyors of {a} keep finding that the easy places for new holdings are running out.",
                "{a} has been feeling the pinch of its frontier; new ground isn't coming easily.",
                "The mapmakers of {a} have a hard time finding room for another banner.",
                "I hear the court of {a} has been frustrated in its attempts to spread its holdings.");
            case "realm_forces_growing" -> one(r,
                "The muster rolls of {a} grew in the last accounting. More regiments stand beneath its banner.",
                "There's been a fresh swelling of the host in {a} since the last reckoning.",
                "{a}'s captains have more regiments to command than they did a cycle ago.",
                "They've been adding to the field army in {a}, according to the latest rolls.",
                "The barracks of {a} have seen new regiments raised since the last count.");
            case "realm_forces_shrinking" -> one(r,
                "There are fewer regiments in {a}'s muster than at the last accounting.",
                "The field army of {a} has grown smaller since the last reckoning.",
                "The captains of {a} have fewer banners to call upon than they did before.",
                "{a}'s regiment rolls have shortened. I can't say why, only that they have.",
                "The latest muster shows {a} with fewer regiments than the previous count.");
            case "realm_purse_growing" -> one(r,
                "The royal purse in {a} has grown heavier since the last accounting.",
                "There's more emerald in {a}'s treasury than at the last reckoning.",
                "The treasurers of {a} have been adding to their reserves of late.",
                "{a}'s counting-house ended its last cycle with more than it had before.",
                "The emerald chests of {a} are a little fuller than they were.");
            case "realm_purse_shrinking" -> one(r,
                "The coffers of {a} have grown lighter since the last accounting.",
                "The treasurers of {a} counted fewer emeralds than at the previous reckoning.",
                "Money has been leaving {a}'s purse faster than it came back, at least in the last cycle.",
                "The latest books show {a}'s treasury has shrunk.",
                "There are fewer emeralds in {a}'s chests than there were a cycle ago.");
            case "realm_posture_defensive" -> one(r,
                "The captains of {a} are keeping their eyes on the home walls just now.",
                "There's more thought of defence than conquest in {a}'s war councils.",
                "{a}'s leaders are minding their own gates before looking beyond them.",
                "The word from {a} is to keep the home front safe.",
                "The war council of {a} is occupied with protecting its holdings.");
            case "realm_posture_offensive" -> one(r,
                "{a}'s war council has turned its attention to offensive campaigning.",
                "The captains of {a} are thinking beyond their own gates now.",
                "There's talk of pressing the fighting forward in {a}'s war councils.",
                "{a} is pursuing an offensive posture in its present war.",
                "The rulers of {a} are looking for gains rather than merely holding their walls.");
            case "realm_posture_buildup" -> one(r,
                "The captains of {a} are gathering strength before taking greater risks.",
                "{a}'s rulers have turned to building up their forces.",
                "The war council of {a} is counting soldiers and filling ranks for the days ahead.",
                "There's more mustering than marching in {a}'s councils at present.",
                "{a} is concentrating on a stronger army before it makes another move.");
            case "realm_posture_recovery" -> one(r,
                "The war council of {a} has turned to recovering its strength.",
                "{a} is trying to put its house in order before taking greater risks.",
                "The captains of {a} are nursing the army rather than throwing it into fresh campaigns.",
                "The word from {a}'s court is to recover what strength it can.",
                "{a} has taken a more careful military posture while it rebuilds.");
            case "realm_posture_peace" -> one(r,
                "{a}'s court is occupied with growing its realm in peacetime.",
                "There's more talk of new holdings than new enemies in {a}'s councils.",
                "The mapmakers of {a} have more to do than the war heralds just now.",
                "{a} is pursuing growth and quiet relations rather than an active campaign.",
                "{a}'s rulers have their minds on peacetime development.");
            case "realm_military_infantry" -> one(r,
                "{a} has regiments of foot soldiers in its muster. Boots before banners, as they say.",
                "There are infantry regiments beneath {a}'s colours.",
                "The foot soldiers of {a} make up part of its fighting host.",
                "{a}'s captains can call on infantry, not only mounted troops.",
                "Some of {a}'s banners march with the infantry.");
            case "realm_military_mixed" -> one(r,
                "{a}'s muster includes regiments with a mixture of fighting troops.",
                "There are mixed regiments beneath {a}'s banners, different soldiers sharing a march.",
                "Not all of {a}'s regiments are of one kind; some mix the fighting arms.",
                "The host of {a} has regiments of varied soldiers in its ranks.",
                "Some of {a}'s captains lead a mixture of troops rather than one sort alone.");
            case "realm_military_archers" -> one(r,
                "There are bowmen among {a}'s fighting regiments. Best not stand in an open field against them.",
                "{a}'s muster includes regiments known for their archers.",
                "I hear the bowstrings sing in {a}'s host; archers are part of its force.",
                "The soldiers of {a} have bowmen among their regiments.",
                "If you ask after {a}'s army, you'll hear mention of its archers.");
            case "realm_military_cavalry" -> one(r,
                "There are mounted regiments in {a}'s host. You'd hear them coming on the road.",
                "{a} keeps horsemen among its fighting regiments.",
                "The muster of {a} includes cavalry, so the soldiers say.",
                "I've heard of mounted warriors riding beneath {a}'s banners.",
                "Not all of {a}'s soldiers go to war on foot; they have cavalry among them.");
            case "realm_military_heavy" -> one(r,
                "Some of {a}'s regiments are made for the hard fighting, with heavy troops in the ranks.",
                "{a}'s host has soldiers fit for a close and stubborn battle.",
                "They speak of heavy fighting regiments beneath {a}'s banners.",
                "There are stoutly equipped regiments among {a}'s troops.",
                "The heavy regiments of {a} have a place in its muster.");
            case "realm_military_militia" -> one(r,
                "Not every soldier of {a} wears fine armour; militia regiments stand in its muster too.",
                "There are common fighting regiments in {a}'s host, not just the grandest warriors.",
                "The militia of {a} have been counted among its active regiments.",
                "The muster of {a} includes militia, folk who must stand when called.",
                "Some of {a}'s banners are carried by militia regiments.");
            case "realm_military_artillery" -> one(r,
                "They've got artillery among {a}'s regiments. That's a sound to fear on the field.",
                "The muster of {a} includes guns and their crews.",
                "There's artillery beneath {a}'s banners, by the latest muster.",
                "I wouldn't care to stand before {a}'s cannon crews.",
                "The soldiers of {a} have brought artillery into their fighting regiments.");
            case "realm_military_elite" -> one(r,
                "Some of {a}'s regiments are counted among its elite troops.",
                "The best-equipped regiments of {a} have their own place in the muster.",
                "There's an elite contingent beneath {a}'s banners.",
                "Not all of {a}'s soldiers are common levies; some serve in elite regiments.",
                "I've heard of elite regiments among {a}'s fighting force.");
            case "realm_old_claims_many" -> one(r,
                "{a} has more than one old holding under foreign banners. Such memories die hard.",
                "There are several places {a} founded that other kingdoms hold today.",
                "The old maps of {a} show more than one fortress now in foreign hands.",
                "Some folk in {a} still count a number of lost holdings among their homeland.",
                "The stones of several old {a} holdings now stand beneath other colours.");
            case "realm_holding_stronghold" -> one(r,
                "They've strengthened the walls and watch at {h}, one of {a}'s holdings.",
                "The garrison at {h} is kept behind improved defences under {a}'s banner.",
                "{h} is no bare outpost. {a} has raised its fortifications there.",
                "You can see where {a}'s builders put their effort: the defences at {h} have been improved.",
                "{h} is one of {a}'s better-fortified holdings.");
            default -> "";
        };
    }

    static String core(ChronicleDialogue.Fact f, SplittableRandom r) {
        return themeLine(f, r);
    }
}
