package com.bannerclaim;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.neoforged.neoforge.network.PacketDistributor;

/** A battle report with a distinct bordered panel for each logged combat round. */
public final class BattleReportScreen extends Screen {
    private static final int INK = 0xFF34291F;
    private static final int BORDER = 0xFF8A7455;
    private static final int PAPER = 0xFFE8D9BA;
    private static final int PANEL = 0xFFF3E7CE;
    private final Screen previous;
    private BattleReportPayload report;
    private int scroll;
    private int totalHeight;
    private int viewportHeight;
    private int liveRefreshTicks;
    private BattleReportText.Matcher factionMatcher = BattleReportText.matcher(java.util.Map.of());

    private record Force(String kingdom,String name,int soldiers,int sides,int modifier) {}
    private List<Force> forces() {
        List<Force> result=new ArrayList<>();
        java.util.Set<String> seen=new java.util.HashSet<>();
        for(String line:report.lines())if(line.startsWith("@UNIT|")){
            String[] a=line.split("\\|",6);
            if(a.length!=6 || !seen.add(a[2]))continue;
            try {result.add(new Force(a[1],a[2],Integer.parseInt(a[3]),
                Integer.parseInt(a[4]),Integer.parseInt(a[5])));}
            catch(NumberFormatException ignored){}
        }
        return result;
    }
    private static int colorOf(String kingdom){return NpcKingdomColors.parchmentColor(kingdom);}
    private static String signed(int n){return n>=0?"+"+n:Integer.toString(n);}
    private static int forceMax(Force f){return f.sides()+f.modifier();}
    private static int forceMin(Force f){return 1+f.modifier();}
    private static String forceDice(java.util.List<Force> fs){
        java.util.Map<Integer,Integer> dice=new java.util.TreeMap<>(java.util.Collections.reverseOrder());
        int bonus=0;
        for(Force f:fs){dice.merge(f.sides(),1,Integer::sum);bonus+=f.modifier();}
        StringBuilder b=new StringBuilder();
        for(var e:dice.entrySet()){if(b.length()>0)b.append(" + ");b.append(e.getValue()).append("d").append(e.getKey());}
        return b.append(" ").append(signed(bonus)).toString();
    }
    private record Attack(String title, String first, String second, String outcome) {}
    private record RoundBlock(String title, List<Attack> attacks, List<String> notes) {}

    public BattleReportScreen(Screen previous, String marker) {
        super(Component.literal("Battle Report"));
        this.previous = previous;
        this.report = new BattleReportPayload(marker, List.of("Requesting battle history from server..."));
    }

    public void update(BattleReportPayload payload) {
        report = payload;
        factionMatcher = BattleReportText.matcher(unitFactions());
        // Keep the user's reading position during automatic report refreshes.
        scroll = Math.min(scroll, Math.max(0, totalHeight - viewportHeight));
    }

    @Override public void tick() {
        if (++liveRefreshTicks >= 40) {
            liveRefreshTicks = 0;
            PacketDistributor.sendToServer(new PatrolPacket("battle_report",report.title(),"",0,0,0));
        }
    }

    @Override protected void init() {
        addRenderableWidget(LedgerUi.button(Component.literal("Back to map"), b ->
            Minecraft.getInstance().setScreen(previous)).bounds(width / 2 - 85, height - 32, 170, 20).build());
    }

    private List<RoundBlock> rounds() {
        List<RoundBlock> blocks = new ArrayList<>();
        List<String> raw = new ArrayList<>();
        String heading = "Engagement";
        for (String line : report.lines()) {
            if (line.startsWith("ROUND ")) {
                if (!raw.isEmpty()) blocks.add(parseRound(heading, raw));
                heading = line;
                raw = new ArrayList<>();
            } else if(!line.startsWith("@UNIT|") && !line.startsWith("@FACTION|")) raw.add(line);
        }
        if (!raw.isEmpty() || blocks.isEmpty()) blocks.add(parseRound(heading, raw));
        return blocks;
    }

    // Each combat comparison is logged as two roll entries followed by its result.
    // Keep that triplet together; never mistake a log entry for a complete attack.
    private RoundBlock parseRound(String title, List<String> lines) {
        List<Attack> attacks = new ArrayList<>();
        List<String> notes = new ArrayList<>();
        // Group log triplets by engagement, even when multiple encounters resolve in
        // the same server tick. Preserve their first appearance in the shared round.
        java.util.Map<String, List<String>> pending = new java.util.LinkedHashMap<>();
        for (String line : lines) {
            boolean roll = line.contains(" | Roll ");
            boolean result = line.contains(" | Remaining:") || line.startsWith("Remaining:")
                    || line.contains(" | Casualty:") || line.startsWith("Casualty:")
                    || line.contains(" | Draw") || line.startsWith("Draw");
            if (!roll && !result) { notes.add(line); continue; }
            String pair = pairName(line);
            if (pair.isEmpty()) { notes.add(line); continue; }
            List<String> triplet = pending.computeIfAbsent(pair, k -> new ArrayList<>());
            if (roll) {
                if (triplet.size() >= 2) {
                    notes.addAll(triplet);
                    triplet.clear();
                }
                triplet.add(line);
            } else if (triplet.size() == 2) {
                attacks.add(new Attack(pair, triplet.get(0), triplet.get(1), line));
                triplet.clear();
            } else {
                notes.add(line);
            }
        }
        for (List<String> unfinished : pending.values()) notes.addAll(unfinished);
        return new RoundBlock(title, attacks, notes);
    }

    private static String attackResult(Attack attack) {
        String result = attack.outcome();
        int casualty = result.indexOf("Casualty: ");
        if (casualty >= 0) {
            String rest = result.substring(casualty + 10);
            int end = rest.indexOf(" | ");
            String loser = (end >= 0 ? rest.substring(0, end) : rest).trim();
            return loser + " loses 1 soldier. " + remainingText(result);
        }
        if (result.contains("Draw")) return "Tie - no casualties. " + remainingText(result);
        int remaining = result.indexOf("Remaining:");
        if (remaining >= 0) {
            int first = rollTotal(attack.first());
            int second = rollTotal(attack.second());
            if (first == second && first >= 0) return "Tie - no casualties. " + result.substring(remaining);
            if (first >= 0 && second >= 0) {
                String loser = first < second ? combatantName(attack.first()) : combatantName(attack.second());
                return loser + " loses 1 soldier. " + result.substring(remaining);
            }
            return result.substring(remaining);
        }
        return result;
    }

    private static int rollTotal(String line) {
        int at = line.lastIndexOf(" | Roll ");
        if (at < 0) return -1;
        String tail = line.substring(at + 8).trim();
        int end = tail.indexOf(' ');
        try { return Integer.parseInt(end < 0 ? tail : tail.substring(0, end)); }
        catch (NumberFormatException ex) { return -1; }
    }

    private static String combatantName(String line) {
        String label = combatantLine(line);
        int at = label.indexOf(" | Roll ");
        return at >= 0 ? label.substring(0, at) : label;
    }

    private static String remainingText(String line) {
        int at = line.indexOf("Remaining:");
        return at < 0 ? "" : line.substring(at);
    }

    private static String pairName(String line) {
        int roll = line.indexOf(" | Roll ");
        if (roll < 0) {
            int divider = line.indexOf(" | ");
            return divider >= 0 ? line.substring(0, divider) : "";
        }
        String prefix = line.substring(0, roll);
        int divider = prefix.indexOf(" | ");
        return divider >= 0 ? prefix.substring(0, divider) : "";
    }

    private static String combatantLine(String line) {
        int roll = line.lastIndexOf(" | Roll ");
        return roll < 0 ? line : line.substring(line.lastIndexOf(" | ", roll - 1) + 3);
    }

    // The server supplies historical faction ownership when a battle is logged.
    // Live @UNIT metadata is a fallback for existing reports and player companies.
    private java.util.Map<String,String> unitFactions() {
        java.util.Map<String,String> names = new java.util.LinkedHashMap<>();
        for (String line : report.lines()) if (line.startsWith("@FACTION|")) {
            String[] parts = line.split("\\|", 3);
            if (parts.length == 3 && !parts[1].isBlank() && !parts[2].isBlank())
                names.putIfAbsent(parts[2], parts[1]);
        }
        for (String line : report.lines()) if (line.startsWith("@UNIT|")) {
            String[] parts = line.split("\\|", 6);
            if (parts.length == 6 && !parts[1].isBlank() && !parts[2].isBlank())
                names.putIfAbsent(parts[2], parts[1]);
        }
        return names;
    }

    private Component factionText(String line, BattleReportText.Matcher factions) {
        MutableComponent text = Component.empty();
        for (BattleReportText.Span span : BattleReportText.spans(line, factions)) {
            MutableComponent piece = Component.literal(span.text());
            if (span.kingdom() != null)
                piece.withStyle(style -> style.withColor(colorOf(span.kingdom()) & 0xFFFFFF));
            text.append(piece);
        }
        return text;
    }

    private void drawBattleText(GuiGraphics g, String line, int x, int y, int maxWidth,
            BattleReportText.Matcher factions) {
        String clipped = font.plainSubstrByWidth(line, maxWidth);
        LedgerUiStudioDraw.drawString(g,"BattleReportScreen:221:1",font, factionText(clipped, factions), x, y, INK, false);
    }

    private void bordered(GuiGraphics g, int x, int y, int w, int h, int fill) {
        g.fill(x, y, x + w, y + h, BORDER);
        g.fill(x + 2, y + 2, x + w - 2, y + h - 2, fill);
    }

    @Override public void render(GuiGraphics g, int mx, int my, float delta) {
        renderBackground(g, mx, my, delta);
        int left = Math.max(8, width / 2 - Math.min(470, (width - 20) / 2));
        int w = Math.min(940, width - 16);
        int top = 8;
        int bottom = height - 42;
        LedgerUiTheme.folio(g,left,top,w,bottom-top);
        BattleReportText.Matcher factions = factionMatcher;
        LedgerUiStudioDraw.drawString(g,"BattleReportScreen:238:2",font, "BATTLE REPORT", left + 17, top + 12, INK, false);
        drawBattleText(g, report.title(), left + 17, top + 29, w - 42, factions);
        g.fill(left + 14, top + 45, left + w - 14, top + 46, BORDER);
        int viewportTop = top + 53;
        viewportHeight = Math.max(1, bottom - viewportTop - 10);
        List<RoundBlock> blocks = rounds();
        List<String> overview = new ArrayList<>();
        if (!blocks.isEmpty() && blocks.get(0).title().equals("Engagement")) {
            RoundBlock initial = blocks.get(0);
            java.util.LinkedHashSet<String> unique = new java.util.LinkedHashSet<>();
            List<String> engagementNames = new ArrayList<>();
            for (String note : initial.notes()) {
                if (note.contains(" vs ") && !note.contains(" | ")) {
                    engagementNames.add(note);
                    String[] sides = note.split(" vs ", 2);
                    if (sides.length == 2) {
                        unique.add(sides[0].trim());
                        unique.add(sides[1].trim());
                    }
                }
            }
            if (!unique.isEmpty()) {
                overview.add("Regiments: " + unique.size() + " | Engagements: " + engagementNames.size());
                overview.addAll(unique);
            } else overview.addAll(initial.notes());
            if (initial.attacks().isEmpty()) blocks.remove(0);
            else blocks.set(0, new RoundBlock(initial.title(), initial.attacks(), List.of()));
        }
        int contentWidth = w - 42;
        int textWidth = contentWidth - 26;
        List<Force> liveForces=forces();
        java.util.Map<String,List<Force>> kingdoms=new java.util.LinkedHashMap<>();
        for(Force f:liveForces)kingdoms.computeIfAbsent(f.kingdom(),k->new ArrayList<>()).add(f);
        int strengthHeight=kingdoms.isEmpty()?0:42+kingdoms.size()*38;
        int rosterHeight=kingdoms.isEmpty()?0:58+liveForces.size()*15+kingdoms.size()*27;
        int summaryHeight=strengthHeight+rosterHeight;
        int overviewHeight = overview.isEmpty() ? 0 : 30 + overview.size() * 13 + 8;
        if(!kingdoms.isEmpty())overviewHeight=0;
        int contentHeight = overviewHeight + summaryHeight;
        List<Integer> heights = new ArrayList<>();
        for (RoundBlock block : blocks) {
            int h = 37;
            for (Attack attack : block.attacks()) h += 70;
            for (String note : block.notes())
                h += Math.max(1, font.split(factionText(note, factions), textWidth).size()) * 13 + 8;
            h += 9;
            heights.add(h);
            contentHeight += h + 10;
        }
        totalHeight = contentHeight;
        scroll = Math.max(0, Math.min(scroll, Math.max(0, totalHeight - viewportHeight)));
        g.enableScissor(left + 10, viewportTop, left + w - 10, viewportTop + viewportHeight);
        int y = viewportTop + 2 - scroll;
        if(!kingdoms.isEmpty()){
            int x=left+15, pw=contentWidth+12;
            bordered(g,x,y,pw,strengthHeight-5,PANEL);
            LedgerUiStudioDraw.drawString(g,"BattleReportScreen:294:3",font,"BATTLEFIELD COMBAT POTENTIAL",x+12,y+10,INK,false);
            int maxPotential=1;
            for(List<Force> fs:kingdoms.values()){
                int max=0;for(Force f:fs)max+=forceMax(f);
                maxPotential=Math.max(maxPotential,max);
            }
            int ky=y+29;
            for(var entry:kingdoms.entrySet()){
                List<Force> fs=entry.getValue();
                int lo=0,hi=0;for(Force f:fs){lo+=forceMin(f);hi+=forceMax(f);}
                int col=colorOf(entry.getKey());
                LedgerUiStudioDraw.drawString(g,"BattleReportScreen:305:4",font,entry.getKey(),x+12,ky,col,false);
                String dice=forceDice(fs)+" = "+lo+"-"+hi;
                LedgerUiStudioDraw.drawString(g,"BattleReportScreen:307:5",font,dice,x+pw-12-font.width(dice),ky,INK,false);
                int barWidth=pw-24;
                g.fill(x+12,ky+13,x+12+barWidth,ky+22,0xFFB6A184);
                g.fill(x+12,ky+13,x+12+(int)((long)barWidth*Math.max(0,hi)/maxPotential),ky+22,col);
                ky+=38;
            }
            y+=strengthHeight;
            bordered(g,x,y,pw,rosterHeight-5,PANEL);
            int soldiers=0;for(Force f:liveForces)soldiers+=f.soldiers();
            LedgerUiStudioDraw.drawString(g,"BattleReportScreen:316:6",font,"SOLDIERS REMAINING",x+12,y+10,INK,false);
            String total=Integer.toString(soldiers);
            LedgerUiStudioDraw.drawString(g,"BattleReportScreen:318:7",font,total,x+pw-12-font.width(total),y+10,INK,false);
            int ry=y+31;
            for(var entry:kingdoms.entrySet()){
                int subtotal=0;for(Force f:entry.getValue())subtotal+=f.soldiers();
                int col=colorOf(entry.getKey());
                LedgerUiStudioDraw.drawString(g,"BattleReportScreen:323:8",font,entry.getKey().toUpperCase(java.util.Locale.ROOT),x+12,ry,col,false);
                String num=Integer.toString(subtotal);
                LedgerUiStudioDraw.drawString(g,"BattleReportScreen:325:9",font,num,x+pw-12-font.width(num),ry,col,false);
                ry+=16;
                for(Force f:entry.getValue()){
                    LedgerUiStudioDraw.drawString(g,"BattleReportScreen:328:10",font,font.plainSubstrByWidth(f.name(),pw-75),x+20,ry,col,false);
                    String count=Integer.toString(f.soldiers());
                    LedgerUiStudioDraw.drawString(g,"BattleReportScreen:330:11",font,count,x+pw-12-font.width(count),ry,INK,false);
                    ry+=15;
                }
                ry+=11;
            }
            // Keep the footer below the final company rather than painting it over the roster.
            String info=liveForces.size()+" participating regiments / holds";
            LedgerUiStudioDraw.drawString(g,"BattleReportScreen:337:12",font,font.plainSubstrByWidth(info,contentWidth),left+27,ry+1,INK,false);
            y+=rosterHeight;
        }
        if (!overview.isEmpty()) {
            bordered(g, left + 15, y, contentWidth + 12, overviewHeight - 5, PANEL);
            LedgerUiStudioDraw.drawString(g,"BattleReportScreen:342:13",font, "PARTICIPATING ENGAGEMENTS", left + 26, y + 9, INK, false);
            int oy = y + 25;
            for (String line : overview) {
                drawBattleText(g, line, left + 27, oy, textWidth, factions);
                oy += 13;
            }
        }
        y += overviewHeight;
        for (int i = 0; i < blocks.size(); i++) {
            RoundBlock block = blocks.get(i);
            int h = heights.get(i);
            if (y + h >= viewportTop && y <= viewportTop + viewportHeight) {
                bordered(g, left + 15, y, contentWidth + 12, h, PANEL);
                String title = block.title();
                if (title.startsWith("ROUND ")) {
                    int divider = title.indexOf(" | ");
                    if (divider > 0) title = title.substring(0, divider);
                }
                LedgerUiStudioDraw.drawString(g,"BattleReportScreen:360:14",font, font.plainSubstrByWidth(title, textWidth), left + 26, y + 9, INK, false);
                int lineY = y + 30;
                int attackNumber = 0;
                for (Attack attack : block.attacks()) {
                    int innerX = left + 25, innerW = contentWidth - 8;
                    bordered(g, innerX, lineY, innerW, 65, 0xFFF9EFD9);
                    LedgerUiStudioDraw.drawString(g,"BattleReportScreen:366:15",font, "Attack " + (++attackNumber), innerX + 8, lineY + 6, INK, false);
                    String first = combatantLine(attack.first());
                    String second = combatantLine(attack.second());
                    drawBattleText(g, first, innerX + 8, lineY + 20, innerW - 16, factions);
                    drawBattleText(g, second, innerX + 8, lineY + 33, innerW - 16, factions);
                    g.fill(innerX + 8, lineY + 46, innerX + innerW - 8, lineY + 47, BORDER);
                    String result = attackResult(attack);
                    drawBattleText(g, result, innerX + 8, lineY + 51, innerW - 16, factions);
                    lineY += 70;
                }
                for (String note : block.notes()) {
                    for (var part : font.split(factionText(note, factions), textWidth)) {
                        LedgerUiStudioDraw.drawString(g,"BattleReportScreen:378:16",font, part, left + 27, lineY, INK, false);
                        lineY += 13;
                    }
                    lineY += 8;
                }
            }
            y += h + 10;
        }
        g.disableScissor();
        if (totalHeight > viewportHeight) {
            int barX = left + w - 14;
            g.fill(barX, viewportTop, barX + 4, viewportTop + viewportHeight, 0xFFB6A184);
            int thumb = Math.max(16, viewportHeight * viewportHeight / totalHeight);
            int thumbY = viewportTop + scroll * (viewportHeight - thumb) / Math.max(1, totalHeight - viewportHeight);
            g.fill(barX, thumbY, barX + 4, thumbY + thumb, INK);
        }
        super.render(g, mx, my, delta);
    }

    @Override public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
        scroll = Math.max(0, Math.min(Math.max(0, totalHeight - viewportHeight), scroll - (int)(scrollY * 36)));
        return true;
    }

    @Override public boolean isPauseScreen() { return false; }
}
