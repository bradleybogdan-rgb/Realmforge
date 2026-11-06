package com.bannerclaim;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** Searchable, client-only ledger; all authoritative data comes from the server. */
public final class LedgerScreen extends Screen {
    private final LedgerPayload snapshot;
    private int tab = 0, landTab = 0, page = 0, selected = -1;
    private boolean intrigueOpen = false;
    private boolean upgradesOpen = false;
    private String upgradePage = "";
    private Button upgradesButton, upgradeBack, buyGarrison, configureGarrison, infrastructureButton;
    private final Button[] upgradeChoices = new Button[8];
    private int intriguePage = 0; // 0 operations, 1 convoys, 2 embargo, 3 sabotage
    private int intrigueTarget = 0;
    private Button[] intrigueOperations = new Button[8];
    private Button intriguePrev, intrigueNext, intrigueAction;
    private Button patrolButton;
    private final List<Button> mainTabs=new ArrayList<>();
    private Button warHoldingSelect,warMuster,warFactionWorkshop;
    private LedgerUi.SearchPicker ledgerPicker;
    private final LedgerUiLiveEditor liveEditor=LedgerUiLiveEditor.shared();
    private EditBox warPatrolName;
    private final List<Button> warCompanyButtons=new ArrayList<>();
    private int warCompanyPage=0;
    private String warPendingSupply="";
    private int warScroll=0;
    private String warPendingDisband="";
    private int warHoldingIndex=0;
    private static final int WAR_WIDTH=720;
    private int warWidth(){return Math.max(320,Math.min(WAR_WIDTH,width-12));}
    private int warLeft(){return (width-warWidth())/2;}
    private int warTop(){return 10;}
    /** Exact printed inlays on the book art; this is also used for mouse hitboxes. */
    private LedgerUiLayout.BookSpread pageSpread(){
        return LedgerUiLayout.spread(warLeft(),warTop(),warWidth(),height-18,108,50);
    }
    private LedgerUiLayout.Bounds leftPage(){return pageSpread().left();}
    private LedgerUiLayout.Bounds rightPage(){return pageSpread().right();}
    private int listPanelTop(){return 206;}
    private int listPanelBottom(){return Math.max(listPanelTop()+72,height-76);}
    private int mainRowsPerPage(){
        return Math.max(1,Math.min(ROWS,(listPanelBottom()-listPanelTop()-24)/20));
    }
    private int listRowHeight(){
        return Math.max(20,Math.min(29,(listPanelBottom()-(listPanelTop()+14)-10)/mainRowsPerPage()));
    }
    private int travelX(){return rightPage().right()-156;}
    private int travelY(){return height-85;}
    private EditBox search;
    private Button convoyRefresh;
    private Button intrigueBack;
    private List<ConvoySnapshotPayload.Wagon> convoys = null;
    private int convoyScroll = 0;
    private static List<ConvoySnapshotPayload.Wagon> lastConvoyReport = null;
    static void clearSession() { lastConvoyReport=null; }
    public static void updateConvoys(ConvoySnapshotPayload payload) {
        lastConvoyReport = payload.wagons();
        Screen screen = Minecraft.getInstance().screen;
        if (screen instanceof LedgerScreen ledger) {
            ledger.convoys = lastConvoyReport;
            ledger.convoyScroll = 0;
        }
    }
    private final Button[] landButtons = new Button[7];
    private final Button[] politicsButtons = new Button[7];
    private final Button[] pagingButtons = new Button[2];
    private String pendingSearch = "";
    private static final int ROWS = 7;
    // Seven operation buttons must stay within the parchment panel (y=94..242).
    private static final int INTRIGUE_BUTTON_TOP = 105;
    private static final int INTRIGUE_BUTTON_STEP = 35;
    private static final int INTRIGUE_BUTTON_HEIGHT = 30;

    private LedgerScreen(LedgerPayload snapshot) {
        super(Component.literal("Kingdom Ledger"));
        this.snapshot = snapshot;
        this.convoys = lastConvoyReport;
    }

    public static void open(LedgerPayload payload) {
        Screen current = Minecraft.getInstance().screen;
        LedgerScreen next = new LedgerScreen(payload);
        if (current instanceof LedgerScreen old) {
            next.upgradesOpen = old.upgradesOpen; next.upgradePage = old.upgradePage; next.tab = old.tab; next.landTab = old.landTab; next.page = old.page; next.selected = old.selected;
            next.convoys = old.convoys; next.convoyScroll = old.convoyScroll; next.intrigueOpen = old.intrigueOpen; next.intriguePage = old.intriguePage; next.intrigueTarget = old.intrigueTarget;
            next.pendingSearch = old.search == null ? "" : old.search.getValue();
            next.warHoldingIndex = old.warHoldingIndex; next.warScroll=old.warScroll;
        }
        Minecraft.getInstance().setScreen(next);
    }

    @Override protected void init() {
        // Minecraft re-initializes an existing Screen when returning from a submenu.
        // Screen.init() clears its widget lists, but not our own retained lists.
        // Without clearing these, mainTabs accumulates 4 more entries per return,
        // and updateTabWidgets() moves the new tabs to columns 5-8 (off-screen).
        mainTabs.clear();
        warCompanyButtons.clear();
        int left = width / 2 - 160;
        String[] tabs = {"Lands", "Resources", "Politics", "War Council"};
        for (int i = 0; i < tabs.length; i++) {
            final int index = i;
            mainTabs.add(addRenderableWidget(LedgerUi.button(Component.literal(tabs[i]), b -> {
                tab = index; upgradesOpen = false; intrigueOpen = false; intriguePage = 0; page = 0; selected = -1;
                if (search != null) search.setValue("");
                updateTabWidgets();
                if(tab==3)PacketDistributor.sendToServer(new PatrolPacket("list","","",0,0,0));
            }).bounds(left + 3 + i * 79, 42, 76, 20).build()));
        }
        int wx=warLeft(), wy=warTop();
        warFactionWorkshop = addRenderableWidget(LedgerUi.button(Component.literal("Faction Workshop"),
            button -> FactionLedgerWorkshopScreen.open(this))
            .bounds(wx+533,wy+80,168,20).build());
        warHoldingSelect=addRenderableWidget(LedgerUi.button(Component.literal("Select Holding ▾"),button->{
            List<LedgerPayload.Entry> holdings=warHoldings();
            if(holdings.isEmpty())return;
            List<String> labels=new ArrayList<>();
            for(int i=0;i<holdings.size();i++)labels.add((i+1)+". "+holdings.get(i).name());
            int currentIndex=Math.max(0,Math.min(warHoldingIndex,labels.size()-1));
            ledgerPicker=new LedgerUi.SearchPicker(font,width,height,"Select holding",labels,labels.get(currentIndex),
                wx+18,wy+153,320,chosen->{warHoldingIndex=labels.indexOf(chosen);updateTabWidgets();});
        }).bounds(wx+18,wy+153,196,22).build());
        warPatrolName=new EditBox(font,wx+233,wy+153,236,22,Component.literal("Regiment name"));
        warPatrolName.setMaxLength(32);
        warPatrolName.setHint(Component.literal("Enter regiment name..."));
        addRenderableWidget(warPatrolName);
        warMuster=addRenderableWidget(LedgerUi.button(Component.literal("Muster Infantry · 2500 Emeralds"),button->{
            List<LedgerPayload.Entry> holdings=warHoldings();
            String name=warPatrolName.getValue().trim();
            if(holdings.isEmpty()||name.isEmpty())return;
            LedgerPayload.Entry h=holdings.get(Math.min(warHoldingIndex,holdings.size()-1));
            PacketDistributor.sendToServer(new PatrolPacket("create",name,h.dimension(),h.x(),h.y(),h.z()));
            warPatrolName.setValue("");
        }).bounds(wx+490,wy+153,211,22).build());
        for(int i=0;i<3;i++){
            final int slot=i;
            int y=wy+220+i*59;
            warCompanyButtons.add(addRenderableWidget(LedgerUi.button(Component.literal("Supply"),button->warAction(slot,"resupply")).bounds(wx+414,y,64,22).build()));
            warCompanyButtons.add(addRenderableWidget(LedgerUi.button(Component.literal("Role"),button->warAction(slot,"role")).bounds(wx+483,y,56,22).build()));
            warCompanyButtons.add(addRenderableWidget(LedgerUi.button(Component.literal("Info"),button->warAction(slot,"info")).bounds(wx+544,y,54,22).build()));
            warCompanyButtons.add(addRenderableWidget(LedgerUi.button(Component.literal("Disband"),button->warAction(slot,"disband")).bounds(wx+604,y,88,22).build()));
        }
        String[] landTabs = {"Kingdom", "Foreign", "Crown"};
        for (int i = 0; i < landTabs.length; i++) {
            final int index = i;
            landButtons[i] = addRenderableWidget(LedgerUi.button(Component.literal(landTabs[i]), b -> {
                landTab = index; page = 0; selected = -1;
                if (search != null) search.setValue("");
                updateTabWidgets();
            }).bounds(left + 8 + i * 102, 96, 98, 18).build());
        }
        String[] politics = {"Manage Kingdom", "Relations", "Intrigue", "Chronicle"};
        for(int i=0;i<politics.length;i++){
            final int index=i;
            politicsButtons[i]=addRenderableWidget(LedgerUi.button(Component.literal(politics[i]),b->{
                if(index<2)DiplomacyScreen.open(index==1);
                else if(index==3) PacketDistributor.sendToServer(new ChronicleRequestPayload());
                else { intrigueOpen = true; intriguePage = 0; convoys = lastConvoyReport; convoyScroll = 0; updateTabWidgets(); }
            }).bounds(left+8,108+i*34,302,26).build());

        }
        for (int i=0;i<intrigueOperations.length;i++) {
            final int op=i+1;
            intrigueOperations[i]=addRenderableWidget(LedgerUi.button(Component.empty(), b -> {
                if(op==4){SpyScreen.open(this);return;}
                if(op==8){LocalReputationScreen.open(this);return;}
                intriguePage=op; intrigueTarget=0; convoyScroll=0; updateTabWidgets();
            }).bounds(left+15+(i%2)*146,INTRIGUE_BUTTON_TOP+(i/2)*INTRIGUE_BUTTON_STEP,140,INTRIGUE_BUTTON_HEIGHT).build());
        }
        intriguePrev=addRenderableWidget(LedgerUi.button(Component.literal("<"),b->{intrigueTarget=Math.max(0,intrigueTarget-1);}).bounds(left+10,185,32,20).build());
        intrigueNext=addRenderableWidget(LedgerUi.button(Component.literal(">"),b->{intrigueTarget++;}).bounds(left+273,185,32,20).build());
        intrigueAction=addRenderableWidget(LedgerUi.button(Component.literal("Activate"),b->{
            List<LedgerPayload.Entry> choices=intrigueTargets();
            if(!choices.isEmpty()){
                LedgerPayload.Entry e=choices.get(Math.min(intrigueTarget,choices.size()-1));
                PacketDistributor.sendToServer(new IntrigueActionPayload(switch(intriguePage){case 2->"embargo";case 3->"sabotage";case 4->"intelligence";case 5->"bribe";case 6->"unrest";default->"contamination";},e.dimension(),e.x(),e.y(),e.z()));
            }
        }).bounds(left+65,223,190,20).build());
        convoyRefresh = addRenderableWidget(LedgerUi.button(Component.literal("Scout Convoys (100 Emeralds)"), b -> {
            PacketDistributor.sendToServer(new ConvoyRequestPayload());
        }).bounds(left + 8, 112, 210, 20).build());
        intrigueBack = addRenderableWidget(LedgerUi.button(Component.literal("Back to Politics"), b -> {
            if(intriguePage!=0) intriguePage=0;
            else intrigueOpen=false;
            updateTabWidgets();
        }).bounds(left + 217, 68, 92, 20).build());
        upgradesButton = addRenderableWidget(LedgerUi.button(Component.literal("Upgrades"), b -> {
            upgradesOpen = true; upgradePage = ""; updateTabWidgets();
        }).bounds(left + 227, 252, 80, 19).build());
        upgradeBack = addRenderableWidget(LedgerUi.button(Component.literal("Back to Holdings"), b -> {
            if (!upgradePage.isEmpty()) upgradePage = ""; else upgradesOpen = false; updateTabWidgets();
        }).bounds(left + 198, 69, 110, 20).build());
        buyGarrison = addRenderableWidget(LedgerUi.button(Component.literal("Purchase Upgrade"), b -> {
            List<LedgerPayload.Entry> rows = filtered();
            if (selected >= 0 && selected < rows.size()) {
                LedgerPayload.Entry e = rows.get(selected);
                PacketDistributor.sendToServer(new HoldingUpgradePayload(e.dimension(), e.x(), e.y(), e.z(), upgradePage));
            }
        }).bounds(left + 28, 197, 264, 22).build());
        infrastructureButton=addRenderableWidget(LedgerUi.button(Component.literal("Infrastructure & Great Works"),b->{
            List<LedgerPayload.Entry> rows=filtered();
            if(selected>=0&&selected<rows.size())
                Minecraft.getInstance().setScreen(new InfrastructureLedgerScreen(this,rows.get(selected)));
        }).bounds(left+28,253,264,22).build());
        configureGarrison = addRenderableWidget(LedgerUi.button(Component.literal("Configure Garrison Troops"), b -> {
            List<LedgerPayload.Entry> rows = filtered();
            if (selected >= 0 && selected < rows.size()) {
                LedgerPayload.Entry e = rows.get(selected);
                PacketDistributor.sendToServer(new GarrisonMenuPayload(e.dimension(), e.x(), e.y(), e.z()));
            }
        }).bounds(left + 28, 225, 264, 22).build());
        String[] kinds = {"garrison", "fortifications", "administration", "bulwark", "provisions", "counterworks", "border_watch", "last_stand"};
        String[] names = {"Garrison", "Fortifications", "Estate Administration", "Bulwark", "Siege Provisions", "Sapping Counterworks", "Border Watch", "Last Stand"};
        for (int i=0;i<8;i++) {
            final String kind = kinds[i];
            upgradeChoices[i] = addRenderableWidget(LedgerUi.button(Component.empty(), b -> {
                upgradePage = kind; updateTabWidgets();
            }).bounds(left + 15 + (i % 2) * 146, 108 + (i / 2) * 31, 140, 27).build());
        }
        search = new EditBox(font, left + 8, 70, 230, 18, Component.literal("Search claims or owners"));
        search.setHint(Component.literal("Search claims or owners..."));
        addRenderableWidget(search);
        search.setValue(pendingSearch);
        pagingButtons[0] = addRenderableWidget(LedgerUi.button(Component.literal("<"), b -> page = Math.max(0, page - 1))
            .bounds(left + 244, 70, 30, 18).build());
        pagingButtons[1] = addRenderableWidget(LedgerUi.button(Component.literal(">"), b -> page++)
            .bounds(left + 279, 70, 30, 18).build());
        updateTabWidgets();
        liveEditor.sync(this);
    }

    private void updateTabWidgets() {
        LedgerUiLayout.Bounds l=leftPage(),r=rightPage();
        int navGap=8;
        int navWidth=Math.min(150,(Math.min(l.width(),r.width())-navGap-12)/2);
        for(int i=0;i<mainTabs.size();i++){
            Button b=mainTabs.get(i);
            LedgerUiLayout.Bounds page=i<2?l:r;
            b.setX(page.x()+6+(i%2)*(navWidth+navGap));
            b.setY(55);
            b.setWidth(navWidth);
            b.setHeight(25);
            if(b instanceof LedgerUi.StyledButton styled)styled.selected(i==tab);
        }
        int wx=warLeft();
        int available=l.width()-10,arrowWidth=26,arrowGap=5;
        int searchWidth=Math.max(95,available-2*arrowWidth-2*arrowGap-8);
        if(search!=null){search.setX(l.x()+5);search.setY(128);search.setWidth(searchWidth);search.setHeight(19);}
        if(pagingButtons[0]!=null){pagingButtons[0].setX(l.x()+5+searchWidth+arrowGap);pagingButtons[0].setY(128);pagingButtons[0].setWidth(arrowWidth);pagingButtons[0].setHeight(19);}
        if(pagingButtons[1]!=null){pagingButtons[1].setX(l.x()+5+searchWidth+2*arrowGap+arrowWidth);pagingButtons[1].setY(128);pagingButtons[1].setWidth(arrowWidth);pagingButtons[1].setHeight(19);}
        int filterGap=7,filterW=(available-2*filterGap)/3;
        for(int i=0;i<3;i++){
            if(landButtons[i]!=null){landButtons[i].setX(l.x()+5+i*(filterW+filterGap));landButtons[i].setY(151);landButtons[i].setWidth(filterW);landButtons[i].setHeight(18);}
        }
        // Each card's left half owns its label and actual gameplay-action button.
        int cardAvailable=Math.max(150,height-8-190);
        int cardHeight=Math.max(76,Math.min(122,(cardAvailable-12)/2));
        for(int i=0;i<4;i++) if(politicsButtons[i]!=null){
            LedgerUiLayout.Bounds page=i<2?l:r;
            int cardY=164+(i%2)*(cardHeight+10);
            int pictureW=Math.min(108,Math.max(82,page.width()/3));
            int textW=Math.max(94,page.width()-pictureW-35);
            politicsButtons[i].setX(page.x()+12);
            politicsButtons[i].setY(cardY+cardHeight-35);
            politicsButtons[i].setWidth(textW);
            politicsButtons[i].setHeight(22);
        }
        if(upgradesButton!=null){upgradesButton.setX(travelX());upgradesButton.setY(travelY());upgradesButton.setWidth(144);upgradesButton.setHeight(21);}
        int[] information={0,3,7}, covert={1,2,4,5,6};
        for(int i=0;i<intrigueOperations.length;i++)if(intrigueOperations[i]!=null){
            int col=-1,row=0;
            for(int j=0;j<information.length;j++)if(information[j]==i){col=0;row=j;}
            for(int j=0;j<covert.length;j++)if(covert[j]==i){col=1;row=j;}
            Button b=intrigueOperations[i];
            LedgerUiLayout.Bounds page=col==0?l:r;
            b.setX(page.x()+6);
            b.setY(157+row*49);
            b.setWidth(page.width()-12);b.setHeight(42);
        }
        for(int i=0;i<upgradeChoices.length;i++)if(upgradeChoices[i]!=null){
            Button b=upgradeChoices[i];LedgerUiLayout.Bounds page=i%2==0?l:r;
            b.setX(page.x()+6);b.setY(156+(i/2)*54);b.setWidth(page.width()-12);b.setHeight(43);
        }
        if(intrigueBack!=null){intrigueBack.setX(r.right()-146);intrigueBack.setY(115);intrigueBack.setWidth(140);}
        if(upgradeBack!=null){upgradeBack.setX(r.right()-146);upgradeBack.setY(115);upgradeBack.setWidth(140);}
        if(convoyRefresh!=null){convoyRefresh.setX(l.x()+6);convoyRefresh.setY(159);convoyRefresh.setWidth(l.width()-12);}
        if(intriguePrev!=null){intriguePrev.setX(r.x()+8);intriguePrev.setY(226);}
        if(intrigueNext!=null){intrigueNext.setX(r.right()-40);intrigueNext.setY(226);}
        if(intrigueAction!=null){intrigueAction.setX(r.x()+6);intrigueAction.setY(318);intrigueAction.setWidth(r.width()-12);}
        if(buyGarrison!=null){buyGarrison.setX(r.x()+6);buyGarrison.setY(315);buyGarrison.setWidth(r.width()-12);}
        if(configureGarrison!=null){configureGarrison.setX(r.x()+6);configureGarrison.setY(349);configureGarrison.setWidth(r.width()-12);}
        if(infrastructureButton!=null){infrastructureButton.setX(r.x()+6);infrastructureButton.setY(385);infrastructureButton.setWidth(r.width()-12);}


        for(int i=0;i<mainTabs.size();i++)LedgerUiTheme.styleTab(mainTabs.get(i),i==tab);
        for(int i=0;i<3;i++)if(landButtons[i]!=null)LedgerUiTheme.styleTab(landButtons[i],i==landTab);
        for(Button b:politicsButtons)if(b!=null)LedgerUiTheme.stylePrimary(b);
        for(Button b:pagingButtons)if(b!=null)LedgerUiTheme.styleCompact(b);
        if(upgradesButton!=null)LedgerUiTheme.stylePrimary(upgradesButton);
        if(upgradeBack!=null)LedgerUiTheme.styleSecondary(upgradeBack);
        if(buyGarrison!=null)LedgerUiTheme.stylePrimary(buyGarrison);
        if(configureGarrison!=null)LedgerUiTheme.styleSecondary(configureGarrison);
        if(infrastructureButton!=null)LedgerUiTheme.stylePrimary(infrastructureButton);
        if(convoyRefresh!=null)LedgerUiTheme.stylePrimary(convoyRefresh);
        if(intrigueBack!=null)LedgerUiTheme.styleSecondary(intrigueBack);
        if(intriguePrev!=null)LedgerUiTheme.styleCompact(intriguePrev);
        if(intrigueNext!=null)LedgerUiTheme.styleCompact(intrigueNext);
        if(intrigueAction!=null)LedgerUiTheme.stylePrimary(intrigueAction);
        if(warFactionWorkshop!=null)LedgerUiTheme.stylePrimary(warFactionWorkshop);
        if(warHoldingSelect!=null)LedgerUiTheme.styleSecondary(warHoldingSelect);
        if(warMuster!=null)LedgerUiTheme.stylePrimary(warMuster);
        for(Button b:warCompanyButtons)if(b!=null)LedgerUiTheme.styleSecondary(b);
        for(Button b:intrigueOperations)if(b!=null)LedgerUiTheme.stylePrimary(b);
        for(Button b:upgradeChoices)if(b!=null)LedgerUiTheme.styleSecondary(b);

        // Recruitment lives on the LEFT page and the company actions on the RIGHT.
        if(warFactionWorkshop!=null){warFactionWorkshop.setX(r.x()+12);warFactionWorkshop.setY(warTop()+80);warFactionWorkshop.setWidth(r.width()-24);warFactionWorkshop.setHeight(22);}
        if(warHoldingSelect!=null){warHoldingSelect.setX(l.x()+14);warHoldingSelect.setY(warTop()+181);warHoldingSelect.setWidth(l.width()-28);warHoldingSelect.setHeight(20);}
        if(warPatrolName!=null){warPatrolName.setX(l.x()+14);warPatrolName.setY(warTop()+238);warPatrolName.setWidth(l.width()-28);warPatrolName.setHeight(20);}
        if(warMuster!=null){warMuster.setX(l.x()+14);warMuster.setY(warTop()+286);warMuster.setWidth(l.width()-28);warMuster.setHeight(24);}
        int actionGap=4,actionAvailable=r.width()-24;
        int[] actionWidths={Math.max(45,actionAvailable*21/100),Math.max(40,actionAvailable*18/100),Math.max(40,actionAvailable*18/100),0};
        actionWidths[3]=actionAvailable-actionWidths[0]-actionWidths[1]-actionWidths[2]-actionGap*3;
        for(int i=0;i<warCompanyButtons.size();i++){
            Button b=warCompanyButtons.get(i);int col=i%4,off=0;
            for(int j=0;j<col;j++)off+=actionWidths[j]+actionGap;
            b.setX(r.x()+12+off);
            b.setY(warTop()+206+(i/4)*79);
            b.setWidth(Math.max(30,actionWidths[col]));b.setHeight(18);
        }

        if (warFactionWorkshop != null) {
            var client=net.minecraft.client.Minecraft.getInstance();
            warFactionWorkshop.visible = tab==3;
            // Read-only visibility hint; server independently validates every edit.
            warFactionWorkshop.active = client.getSingleplayerServer()!=null
                && client.player!=null && client.player.hasPermissions(2);
        }
        if(warPatrolName!=null)warPatrolName.setVisible(tab==3);
        if(warMuster!=null){warMuster.visible=tab==3;warMuster.active=!warHoldings().isEmpty();}
        refreshWarCompanyButtons();
        if(warHoldingSelect!=null){
            warHoldingSelect.visible=tab==3;
            List<LedgerPayload.Entry> holdings=warHoldings();
            warHoldingSelect.active=!holdings.isEmpty();
            if(!holdings.isEmpty()){
                warHoldingIndex=Math.min(warHoldingIndex,holdings.size()-1);
                warHoldingSelect.setMessage(Component.literal(trim(holdings.get(warHoldingIndex).name(),25)+"  ("+(warHoldingIndex+1)+"/"+holdings.size()+")"));
            }else warHoldingSelect.setMessage(Component.literal("No eligible Holdings"));
        }
        for (Button b : landButtons) if (b != null) b.visible = tab == 0 && !upgradesOpen;
        for (Button b : politicsButtons) if (b != null) b.visible = tab == 2 && !intrigueOpen;
        for (Button b : pagingButtons) if (b != null) b.visible = tab < 2 && !upgradesOpen;
        if (search != null) search.visible = tab < 2 && !upgradesOpen;
        List<LedgerPayload.Entry> upgradeRows = tab == 0 && landTab == 0 ? filtered() : List.of();
        boolean canUpgrade = selected >= 0 && selected < upgradeRows.size() && upgradeRows.get(selected).travelAllowed();
        if (upgradesButton != null) upgradesButton.visible = tab == 0 && landTab == 0 && !upgradesOpen && canUpgrade;
        if (upgradeBack != null) upgradeBack.visible = tab == 0 && upgradesOpen;
        if (buyGarrison != null) {
            buyGarrison.visible = tab == 0 && upgradesOpen && canUpgrade && !upgradePage.isEmpty();
            if (canUpgrade) {
                LedgerPayload.Entry e = upgradeRows.get(selected);
                buyGarrison.active = switch(upgradePage) {
                    case "garrison" -> !e.garrison() && !e.poi();
                    case "fortifications" -> !e.fortifications() && !e.poi();
                    case "administration" -> !e.administration();
                    case "bulwark" -> !e.bulwark() && !e.poi();
                    case "provisions", "counterworks", "border_watch", "last_stand" -> !e.poi() && !java.util.Arrays.asList(e.extraUpgrades().split(",")).contains(upgradePage);
                    default -> false;
                };
            }
        }
        if(infrastructureButton!=null){
            infrastructureButton.visible=tab==0&&upgradesOpen&&canUpgrade;
            infrastructureButton.active=infrastructureButton.visible&&!upgradeRows.get(selected).poi();
        }
        if (configureGarrison != null) configureGarrison.visible = tab == 0 && upgradesOpen && "garrison".equals(upgradePage) && canUpgrade && upgradeRows.get(selected).garrison();
        for (Button choice : upgradeChoices) if (choice != null) choice.visible = tab == 0 && upgradesOpen && upgradePage.isEmpty() && canUpgrade;
        for(Button b:intrigueOperations) if(b!=null)b.visible=tab==2&&intrigueOpen&&intriguePage==0;
        
        if (convoyRefresh != null) convoyRefresh.visible = tab == 2 && intrigueOpen && intriguePage==1;
        if (intrigueBack != null) { intrigueBack.visible = tab == 2 && intrigueOpen; intrigueBack.setMessage(Component.literal(intriguePage==0?"Back to Politics":"Back to Intrigue")); }
        if (intriguePrev!=null) intriguePrev.visible=tab==2&&intrigueOpen&&intriguePage>=2;
        if (intrigueNext!=null) intrigueNext.visible=tab==2&&intrigueOpen&&intriguePage>=2;
        if (intrigueAction!=null) intrigueAction.visible=tab==2&&intrigueOpen&&intriguePage>=2;
    }

    private List<LedgerPayload.Entry> intrigueTargets(){
        List<LedgerPayload.Entry> out=new ArrayList<>();
        for(LedgerPayload.Entry e:snapshot.entries()) {
            if(e.mine() || e.treasury()) continue;
            if(intriguePage==2 && e.poi() && !e.liege().isBlank() && !e.liege().equals("The Crown")) out.add(e);
            if(intriguePage==3 && !e.poi()) out.add(e);
            if(intriguePage>=4 && (intriguePage==4 || !e.poi()) && (intriguePage!=6 || !e.liege().isBlank())) out.add(e);
        }
        return out;
    }
    void refreshWarCompanyButtons(){
        List<PatrolSnapshot.Entry> companies=PatrolScreen.companies();
        warScroll=Math.min(warScroll,Math.max(0,companies.size()-3));
        for(int i=0;i<warCompanyButtons.size();i++){
            Button button=warCompanyButtons.get(i);
            button.visible=tab==3&&warScroll+i/4<companies.size();
            if(button.visible){
                String name=companies.get(warScroll+i/4).name();
                if(i%4==0)button.setMessage(Component.literal(name.equals(warPendingSupply)?"Confirm":"Supply"));
                if(i%4==3)button.setMessage(Component.literal(name.equals(warPendingDisband)?"Confirm":"Disband"));
            }
        }
    }
    private void warAction(int slot,String action){
        List<PatrolSnapshot.Entry> companies=PatrolScreen.companies();
        int index=warScroll+slot;
        if(index>=companies.size())return;
        PatrolSnapshot.Entry company=companies.get(index);
        if(action.equals("role")){
            Minecraft.getInstance().setScreen(new PatrolRoleScreen(this,company.name(),company.role()));
        }else if(action.equals("info")){
            Minecraft.getInstance().setScreen(new PatrolInfoScreen(this,company));
        }else if(action.equals("resupply")){
            if(company.name().equals(warPendingSupply)){
                PacketDistributor.sendToServer(new PatrolPacket("resupply",company.name(),"",0,0,0));
                warPendingSupply="";
            }else warPendingSupply=company.name();
            refreshWarCompanyButtons();
        }else if(action.equals("disband")){
            if(company.name().equals(warPendingDisband)){
                PacketDistributor.sendToServer(new PatrolPacket("disband",company.name(),"",0,0,0));
                warPendingDisband="";
            }else warPendingDisband=company.name();
            refreshWarCompanyButtons();
        }
    }
    private List<LedgerPayload.Entry> warHoldings() {
        List<LedgerPayload.Entry> holdings=new ArrayList<>();
        for(LedgerPayload.Entry e:snapshot.entries())if(e.mine()&&!e.poi()&&e.travelAllowed())
            holdings.add(e);
        return holdings;
    }
    private List<LedgerPayload.Entry> filtered() {
        String q = search == null ? "" : search.getValue().toLowerCase(Locale.ROOT);
        List<LedgerPayload.Entry> out = new ArrayList<>();
        for (LedgerPayload.Entry e : snapshot.entries()) {
            boolean show = tab == 1 ? e.treasury() : switch (landTab) {
                case 0 -> e.mine();
                case 1 -> !e.poi() && !e.mine();
                case 2 -> e.poi();
                default -> false;
            };
            if (show && (e.name().toLowerCase(Locale.ROOT).contains(q)
                || e.owner().toLowerCase(Locale.ROOT).contains(q)
                || e.liege().toLowerCase(Locale.ROOT).contains(q))) out.add(e);
        }
        return out;
    }


    private void decorateChoices(GuiGraphics gui, int mouseX, int mouseY, boolean upgrades) {
        if(!upgrades){decorateIntrigueChoices(gui,mouseX,mouseY);return;}
        Button[] buttons = upgradeChoices;
        net.minecraft.world.item.Item[] icons = new net.minecraft.world.item.Item[] {
            net.minecraft.world.item.Items.IRON_SWORD, net.minecraft.world.item.Items.STONE_BRICKS,
            net.minecraft.world.item.Items.EMERALD, net.minecraft.world.item.Items.SHIELD,
            net.minecraft.world.item.Items.BREAD, net.minecraft.world.item.Items.IRON_PICKAXE,
            net.minecraft.world.item.Items.SPYGLASS, net.minecraft.world.item.Items.RED_BANNER
        };
        String[] labels = new String[] {
            "Garrison", "Fortifications", "Estate Administration", "Bulwark",
            "Siege Provisions", "Sapping Counterworks", "Border Watch", "Last Stand"
        };
        for (int i = 0; i < buttons.length; i++) {
            Button b = buttons[i];
            if (b == null || !b.visible) continue;
            int x = b.getX(), y = b.getY(), w = b.getWidth(), h = b.getHeight();
            boolean hovered = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
            gui.renderItem(new net.minecraft.world.item.ItemStack(icons[i]), x + 5, y + (h - 16) / 2);
            // Vanilla draws the empty button caption; draw the label exactly once here.
            // Truncate to the space after the icon so long names never collide with it.
            String caption = font.plainSubstrByWidth(labels[i], w - 31);
            int textLeft = x + 25;
            int textWidth = w - 30;
            LedgerUiStudioDraw.drawString(gui,"LedgerScreen:407:1",font, caption, textLeft + (textWidth - font.width(caption)) / 2,
                y + (h - 8) / 2, 0xFFFFFFFF, false);
        }
    }
    private void decorateIntrigueChoices(GuiGraphics gui,int mouseX,int mouseY){
        String[] labels={"Scout Convoys","Trade Embargo","Sabotage","Spies","Bribe the Guards","Incite Unrest","Supply Contamination","Clear Your Name"};
        String[] descriptions={"Convoy movement • 100 emeralds","Divert Estate income • 300","Support a siege • 400","Kingdom reports • 100–350","Suppress garrison • 600","Aid a rebellion • 750","Cut production • 450","Village service or official bribe"};
        net.minecraft.world.item.Item[] icons={net.minecraft.world.item.Items.SPYGLASS,net.minecraft.world.item.Items.PAPER,
            net.minecraft.world.item.Items.TNT,net.minecraft.world.item.Items.WRITABLE_BOOK,net.minecraft.world.item.Items.GOLD_INGOT,
            net.minecraft.world.item.Items.IRON_SWORD,net.minecraft.world.item.Items.POISONOUS_POTATO,net.minecraft.world.item.Items.EMERALD};
        for(int i=0;i<intrigueOperations.length;i++){
            Button b=intrigueOperations[i];if(b==null||!b.visible)continue;
            boolean information=i==0||i==3||i==7;
            boolean hovered=mouseX>=b.getX()&&mouseX<b.getX()+b.getWidth()&&mouseY>=b.getY()&&mouseY<b.getY()+b.getHeight();
            gui.renderItem(new net.minecraft.world.item.ItemStack(icons[i]),b.getX()+8,b.getY()+9);
            LedgerUiStudioDraw.drawString(gui,"LedgerScreen:424:2",font,font.plainSubstrByWidth(labels[i],b.getWidth()-39),b.getX()+31,b.getY()+11,0xFFFFFFFF,false);
            LedgerUiStudioDraw.drawString(gui,"LedgerScreen:425:3",font,font.plainSubstrByWidth(descriptions[i],b.getWidth()-16),b.getX()+8,b.getY()+34,0xFFECE4D3,false);
        }
    }
    private static final int INK = 0xFF33251B;
    private static final int PARCHMENT = 0xFFE9DDC4;
    private static final int GOLD = 0xFFB88A42;

    private static void panel(GuiGraphics g, int x1, int y1, int x2, int y2, int fill) {
        boolean parchmentish=(fill&0xFF000000)!=0 && ((fill&0x00FFFFFF)>=0x00C8A000 || fill==PARCHMENT);
        if(parchmentish){
            LedgerUi.pagePanel(g,x1,y1,Math.max(1,x2-x1),Math.max(1,y2-y1),fill!=PARCHMENT);
            return;
        }
        g.fill(x1 - 2, y1 - 2, x2 + 2, y2 + 2, LedgerUi.LEATHER_DARK);
        g.fill(x1, y1, x2, y2, LedgerUi.LEATHER);
        g.fill(x1 + 2, y1 + 2, x2 - 2, y2 - 2, fill);
        g.fill(x1 + 2, y2 - 3, x2 - 2, y2 - 2, 0x223D6D5B);
    }

    private void drawWarText(GuiGraphics gui,String text,int x,int y,int color){LedgerUiStudioDraw.drawString(gui,"LedgerScreen:444:4",font,text,x,y,color,false);}
    private void renderWarCouncil(GuiGraphics gui,int mouseX,int mouseY,float partialTick){
        int wx=warLeft(),wy=warTop();
        int bookHeight=height-18;
        LedgerUi.openLedger(gui,wx,wy,warWidth(),bookHeight);
        LedgerUiLayout.BookSpread spread=pageSpread();
        LedgerUiLayout.Bounds l=spread.left(),r=spread.right();
        drawWarText(gui,"WAR COUNCIL",l.x()+80,wy+34,INK);
        drawWarText(gui,"Muster and command your regiments",l.x(),wy+108,INK);
        LedgerUiTheme.rule(gui,l.x(),wy+125,l.width());
        LedgerUiTheme.rule(gui,r.x(),wy+125,r.width());
        drawWarText(gui,"MUSTER NEW REGIMENT",l.x()+5,wy+139,INK);
        drawWarText(gui,"Muster Holding",l.x()+5,wy+154,INK);
        drawWarText(gui,"Regiment Name",l.x()+5,wy+211,INK);
        LedgerUiTheme.section(gui,l.x()+2,wy+175,l.width()-4,29);
        LedgerUiTheme.section(gui,l.x()+2,wy+232,l.width()-4,29);
        drawWarText(gui,"Cost: 500 emeralds",l.x()+6,wy+262,INK);
        drawWarText(gui,LedgerUi.trim(font,"Recruit from an eligible Holding.",l.width()-12),l.x()+5,wy+328,INK);
        drawWarText(gui,LedgerUi.trim(font,"Issue movement orders on Xaero's map.",l.width()-12),l.x()+5,wy+346,INK);
        drawWarText(gui,LedgerUi.trim(font,"Only current recruits are affected by orders.",l.width()-12),l.x()+5,wy+364,INK);
        List<PatrolSnapshot.Entry> companies=PatrolScreen.companies();
        drawWarText(gui,"YOUR REGIMENTS ("+companies.size()+")",r.x()+5,wy+139,INK);
        if(companies.isEmpty()){
            LedgerUiTheme.picture(gui,LedgerUiTheme.ILL_WAR_COUNCIL,r.x()+12,wy+165,r.width()-24,118);
            drawWarText(gui,"No regiments yet.",r.x()+12,wy+301,INK);
            drawWarText(gui,"Recruit one on the facing page.",r.x()+12,wy+319,INK);
        }else{
            for(int i=0;i<3&&warScroll+i<companies.size();i++){
                PatrolSnapshot.Entry c=companies.get(warScroll+i);
                int y=wy+156+i*79;
                LedgerUiTheme.section(gui,r.x()+2,y,r.width()-4,74);
                drawWarText(gui,LedgerUi.trim(font,(warScroll+i+1)+". "+c.name(),r.width()-22),r.x()+11,y+7,INK);
                drawWarText(gui,LedgerUi.trim(font,RegimentVeterancy.rankFromInfo(c.combatInfo())+" · "+c.role()+" · "+c.soldiers()+" soldiers",r.width()-22),r.x()+11,y+20,INK);
                String status=c.combat()?"IN COMBAT":c.remainingSeconds()>0?"MOVING · "+c.remainingSeconds()+"s":c.deployed()?"DEPLOYED":"STATIONED";
                drawWarText(gui,status,r.x()+11,y+33,0xFF386A38);
            }
            if(companies.size()>3)drawWarText(gui,"Scroll to browse "+companies.size()+" regiments",r.x()+12,wy+401,INK);
        }
        refreshWarCompanyButtons();
        renderLedgerWidgets(gui,mouseX,mouseY,partialTick);
    }

    /** Suppress Minecraft's shadowed button captions, then paint each caption once, flat. */
    private void renderLedgerWidgets(GuiGraphics gui,int mouseX,int mouseY,float partialTick){
        java.util.Map<Button,Component> captions=new java.util.IdentityHashMap<>();
        for(var child:children())if(child instanceof Button button && button.visible
                && !(button instanceof LedgerUi.StyledButton)){
            captions.put(button,button.getMessage());
            button.setMessage(Component.empty());
        }
        try { super.render(gui,mouseX,mouseY,partialTick); }
        finally { for(var entry:captions.entrySet())entry.getKey().setMessage(entry.getValue()); }
        paintFlatButtons(gui,mouseX,mouseY);
    }

    /** Flat ledger button paint, including labels without Minecraft's default shadow. */
    private void paintFlatButtons(GuiGraphics gui,int mouseX,int mouseY){
        for(var child:children()){
            if(!(child instanceof Button b)||!b.visible||b instanceof LedgerUi.StyledButton)continue;
            int x=b.getX(),y=b.getY(),w=b.getWidth(),h=b.getHeight();
            if(w<1||h<1)continue;
            boolean hover=mouseX>=x&&mouseX<x+w&&mouseY>=y&&mouseY<y+h;
            int fill=!b.active?0xFF68625E:hover?0xFFB6A38A:0xFF78736F;
            var appearance=LedgerUiLiveEditor.shared().widgetAppearance(b);
            String image=LedgerUiLiveEditor.s(appearance,"assetId","");
            if(!b.active)image=LedgerUiLiveEditor.s(appearance,"assetDisabled",image);
            else if(hover)image=LedgerUiLiveEditor.s(appearance,"assetHover",image);
            if(!LedgerUiStudioAssets.drawIfPresent(gui,image,x,y,w,h,appearance.has("nineSlice")&&appearance.get("nineSlice").getAsBoolean())){
                gui.fill(x,y,x+w,y+h,0xFF3A261B);
                gui.fill(x+2,y+2,x+w-2,y+h-2,0xFFD5AC67);
                gui.fill(x+4,y+4,x+w-4,y+h-4,fill);
            }
            String label=LedgerUiLiveEditor.s(appearance,"label",b.getMessage().getString());
            if(font.width(label)>w-8)label=font.plainSubstrByWidth(label,Math.max(0,w-16))+"...";
            int ink=appearance.has("textColor")?appearance.get("textColor").getAsInt()
                :b.active?0xFFF5E8D3:0xFFC7BBA9;
            LedgerUiStudioDraw.drawString(gui,"LedgerScreen:513:5",font,label,x+(w-font.width(label))/2,y+(h-8)/2,ink,false);
        }
    }

    /**
     * Two real pages, not a full-width painted rectangle: the controls, labels,
     * list rows, and detail section are all constrained by spread page bounds.
     * The data source and all click handlers remain exactly as before.
     */
    private void renderWideMain(GuiGraphics gui,int mouseX,int mouseY,float partialTick){
        int wx=warLeft(), bookBottom=height-8;
        LedgerUi.openLedger(gui,wx,10,warWidth(),height-18);
        LedgerUiLayout.BookSpread spread=pageSpread();
        LedgerUiLayout.Bounds l=spread.left(),r=spread.right();
        drawWarText(gui,"KINGDOM LEDGER",l.x()+80,44,INK);
        String chapter=tab==0?"LANDS & TERRITORIES":tab==1?"RESOURCES & PRODUCTION":"POLITICS & GOVERNANCE";
        drawWarText(gui,chapter,l.x(),101,INK);
        LedgerUiTheme.rule(gui,l.x(),113,l.width());
        LedgerUiTheme.rule(gui,r.x(),113,r.width());
        if(tab==2){
            drawWarText(gui,LedgerUi.trim(font,"Government, diplomacy, intelligence and history",l.width()),l.x(),130,INK);
            String[] art={LedgerUiTheme.ILL_POLITICS_KINGDOM,LedgerUiTheme.ILL_POLITICS_RELATIONS,
                LedgerUiTheme.ILL_POLITICS_INTRIGUE,LedgerUiTheme.ILL_POLITICS_CHRONICLE};
            String[] headings={"KINGDOM","RELATIONS","INTRIGUE","CHRONICLE"};
            String[] summaries={"Crown and council","Diplomatic standing","Spies and operations","Personal discoveries"};
            int available=Math.max(150,bookBottom-190);
            int cardH=Math.max(76,Math.min(122,(available-12)/2));
            for(int i=0;i<4;i++){
                LedgerUiLayout.Bounds owningPage=i<2?l:r;
                int row=i%2,top=164+row*(cardH+10);
                LedgerUiLayout.Bounds card=new LedgerUiLayout.Bounds(owningPage.x(),top,owningPage.width(),cardH);
                LedgerUiTheme.section(gui,card.x(),card.y(),card.width(),card.height());
                int imageW=Math.min(108,Math.max(82,card.width()/3));
                int labelX=card.x()+12,textW=Math.max(94,card.width()-imageW-35);
                // Artwork stays in the right of its own inlaid picture mat.
                LedgerUiTheme.pictureWithin(gui,art[i],card,
                    new LedgerUiLayout.Bounds(card.right()-imageW-10,top+13,imageW,cardH-25));
                drawWarText(gui,headings[i],labelX,top+17,INK);
                drawWarText(gui,LedgerUi.trim(font,summaries[i],textW-2),labelX,top+36,INK);
                // Gameplay action buttons are positioned in updateTabWidgets()
                // with these same textW and card dimensions.
            }
            LedgerUiTheme.footer(gui,l.x()+8,height-59,l.width()-16,"Select a council office to open its ledger chapter.",font);
        }else{
            List<LedgerPayload.Entry> rows=filtered();
            int maxPage=Math.max(0,(rows.size()-1)/mainRowsPerPage());
            page=Math.min(page,maxPage);
            int headerY=188;
            drawWarText(gui,tab==0?"HOLDINGS":"HOLDING RESOURCES",l.x()+4,headerY,INK);
            drawWarText(gui,"DETAILS",r.x()+4,headerY,INK);
            LedgerUiTheme.rule(gui,l.x(),headerY+15,l.width());
            LedgerUiTheme.rule(gui,r.x(),headerY+15,r.width());
            int panelY=listPanelTop(),panelBottom=listPanelBottom();
            LedgerUiTheme.section(gui,l.x(),panelY,l.width(),panelBottom-panelY);
            LedgerUiTheme.section(gui,r.x(),panelY,r.width(),panelBottom-panelY);
            int listTop=panelY+14;
            int rowH=listRowHeight();
            for(int i=0;i<mainRowsPerPage();i++){
                int idx=page*mainRowsPerPage()+i;
                if(idx>=rows.size())break;
                LedgerPayload.Entry e=rows.get(idx);
                int yy=listTop+i*rowH;
                boolean hovered=mouseX>=l.x()+12&&mouseX<l.right()-12&&mouseY>=yy&&mouseY<yy+rowH-2;
                LedgerUi.row(gui,l.x()+12,yy,l.width()-24,rowH-2,selected==idx||hovered);
                drawWarText(gui,LedgerUi.trim(font,e.name(),Math.max(60,l.width()-140)),l.x()+17,yy+7,INK);
                String side=tab==1?"":e.poi()?"Estate":e.liege().equals("Independent")?"Holding":"Vassal";
                if(!side.isEmpty())drawWarText(gui,side,l.x()+l.width()-95,yy+7,INK);
                if(tab==1){
                    int bx=l.right()-80;
                    LedgerUiStudioAssets.drawIfPresent(gui,LedgerUiTheme.BTN_COMPACT,bx,yy+2,65,Math.max(14,rowH-6));
                    drawWarText(gui,"Collect",bx+12,yy+7,0xFFEEE1C8);
                }
            }
            if(rows.isEmpty()){
                drawWarText(gui,"No matching holdings",l.x()+17,panelY+42,INK);
                drawWarText(gui,LedgerUi.trim(font,"Adjust your search or ownership filter.",l.width()-34),l.x()+17,panelY+58,INK);
            }
            if(selected>=0&&selected<rows.size()){
                LedgerPayload.Entry e=rows.get(selected);
                int x=r.x()+16, y=panelY+15;
                boolean tall=height>=565;
                String artwork=tab==0?LedgerUiTheme.ILL_LANDS:LedgerUiTheme.ILL_RESOURCES;
                if(tall){
                    LedgerUiTheme.pictureWithin(gui,artwork,
                        new LedgerUiLayout.Bounds(r.x(),panelY,r.width(),panelBottom-panelY),
                        new LedgerUiLayout.Bounds(x,y,r.width()-32,75));
                    y+=84;
                    drawWarText(gui,LedgerUi.trim(font,e.name(),r.width()-24),x,y,INK);y+=17;
                }else{
                    LedgerUiTheme.pictureWithin(gui,artwork,
                        new LedgerUiLayout.Bounds(r.x(),panelY,r.width(),panelBottom-panelY),
                        new LedgerUiLayout.Bounds(x+r.width()-119,y,91,52));
                    drawWarText(gui,LedgerUi.trim(font,e.name(),r.width()-130),x,y+5,INK);
                    y+=58;
                }
                if(tab==0){
                    String[] details={"Owner: "+e.owner(),"Liege: "+e.liege(),
                        "Location: "+e.x()+", "+e.y()+", "+e.z(),
                        "Size: "+e.size()+" x "+e.size()+" chunks", "Siege: "+e.siege(),
                        "Immunity: "+duration(e.cooldown())};
                    for(String detail:details){
                        if(y+11>=panelBottom-15)break;
                        drawWarText(gui,LedgerUi.trim(font,detail,r.width()-24),x,y,INK);
                        y+=16;
                    }
                    if(y+74<panelBottom)drawUpgradeSummary(gui,e,x,y+3);
                    if(landTab==0 && e.travelAllowed()){
                        int bx=travelX(),by=travelY(),bw=144,bh=21;
                        String art=LedgerUiTheme.BTN_PRIMARY;
                        if(mouseX>=bx&&mouseX<bx+bw&&mouseY>=by&&mouseY<by+bh)
                            art=LedgerUiTheme.BTN_PRIMARY_HOVER;
                        LedgerUiStudioAssets.drawIfPresent(gui,art,bx,by,bw,bh);
                        drawWarText(gui,"Travel",bx+(bw-font.width("Travel"))/2,by+6,0xFFF7EEDC);
                    }
                }else{
                    drawWarText(gui,"Production per cycle:",x,y+5,INK);
                    drawWrapped(gui,productionText(e),x,y+21,39);
                    drawWarText(gui,"Stored resources:",x,y+59,INK);
                    drawWrapped(gui,e.poi()?e.stored():e.emeralds()+" emeralds",x,y+75,39);
                }
            }else drawWarText(gui,"Select a holding on the facing page.",r.x()+12,panelY+28,INK);
            String status=(tab==1?"Next tax cycle: "+duration(snapshot.nextCycleMillis()):"Select a Holding to inspect or upgrade.");
            LedgerUiTheme.footer(gui,l.x()+8,height-59,l.width()-16,status,font);
            // Pagination belongs to the list page, not across the spine.
            drawWarText(gui,rows.size()+" records  ·  Page "+(page+1)+"/"+(maxPage+1),l.x()+4,headerY-15,INK);
        }
        renderLedgerWidgets(gui,mouseX,mouseY,partialTick);
    }
    @Override public void render(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
        renderLedgerContent(gui,mouseX,mouseY,partialTick);
        liveEditor.draw(gui,mouseX,mouseY);
        if(ledgerPicker!=null)ledgerPicker.draw(gui,mouseX,mouseY,partialTick);
    }
    private void renderLedgerContent(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
        renderBackground(gui, mouseX, mouseY, partialTick);
        int left = width / 2 - 160;
        // The War Council uses its own wide frame, not the compact ledger panels.
        if(tab==3){renderWarCouncil(gui,mouseX,mouseY,partialTick);return;}
        if((tab==0&&!upgradesOpen)||(tab==1)||(tab==2&&!intrigueOpen)){renderWideMain(gui,mouseX,mouseY,partialTick);return;}
        // Subpages inherit the same inset coordinates and separate footer.
        int wx=warLeft();
        LedgerUiLayout.Bounds l=leftPage(),r=rightPage();
        String[] tabNames={"Lands","Resources","Politics","War Council"};
        LedgerUi.openLedger(gui,wx,10,warWidth(),height-18);
        LedgerUiStudioDraw.drawString(gui,"LedgerScreen:606:6",font,"KINGDOM LEDGER",l.x()+80,44,INK,false);
        String sectionTitle=tabNames[Math.max(0,Math.min(tab,tabNames.length-1))].toUpperCase(Locale.ROOT);
        LedgerUiStudioDraw.drawString(gui,"LedgerScreen:608:7",font,sectionTitle,r.right()-font.width(sectionTitle)-6,99,INK,false);
        LedgerUiTheme.rule(gui,l.x(),122,l.width());
        LedgerUiTheme.rule(gui,r.x(),122,r.width());
        int footerTop=height-59;
        LedgerUiTheme.footer(gui,l.x()+8,footerTop,l.width()-16,
            "Ledger commands are validated by the kingdom server.",font);
        if (tab == 2 && intrigueOpen) {
            String heading = switch(intriguePage){case 1->"SCOUT CONVOYS";case 2->"TRADE EMBARGO";case 3->"SABOTAGE";case 4->"INTELLIGENCE";case 5->"BRIBE GUARDS";case 6->"INCITE UNREST";case 7->"SUPPLY CONTAMINATION";default->"OPERATIONS";};
            LedgerUiStudioDraw.drawString(gui,"LedgerScreen:619:8",font, LedgerUi.trim(font,"INTRIGUE / " + heading,l.width()), l.x(), 99, INK, false);
            if(intriguePage==0){
                LedgerUiStudioDraw.drawString(gui,"LedgerScreen:621:9",font,"INTELLIGENCE",l.x()+5,143,INK,false);
                LedgerUiStudioDraw.drawString(gui,"LedgerScreen:623:11",font,"COVERT ACTIONS",r.x()+5,143,INK,false);
                LedgerUiStudioDraw.drawString(gui,"LedgerScreen:625:13",font,
                    LedgerUi.trim(font,"Select an intelligence office or order. Fees are listed per action.",l.width()-20),l.x()+5,height-85,INK,false);
                renderLedgerWidgets(gui,mouseX,mouseY,partialTick);
                decorateChoices(gui, mouseX, mouseY, false);
                return;
            }
            if(intriguePage>=2){
                List<LedgerPayload.Entry> choices=intrigueTargets();
                if(choices.isEmpty()) LedgerUiStudioDraw.drawString(gui,"LedgerScreen:632:14",font,"No eligible territories in the current ledger.",l.x()+8,155,INK,false);
                else {
                    intrigueTarget=Math.min(intrigueTarget,choices.size()-1);
                    LedgerPayload.Entry e=choices.get(intrigueTarget);
                    LedgerUiStudioDraw.drawString(gui,"LedgerScreen:636:15",font,"Select target ("+(intrigueTarget+1)+" / "+choices.size()+")",r.x()+8,188,INK,false);
                    LedgerUiStudioDraw.drawString(gui,"LedgerScreen:637:16",font,LedgerUi.trim(font,e.name(),r.width()-20),r.x()+8,266,INK,false);
                    LedgerUiStudioDraw.drawString(gui,"LedgerScreen:638:17",font,LedgerUi.trim(font,e.dimension()+"  "+e.x()+", "+e.z(),r.width()-20),r.x()+8,283,INK,false);
                }
                String detail = switch(intriguePage){case 2->"Divert 25% of Estate income for 24 hours.";case 3->"Boost siege progress 25% for 24 hours.";case 4->"Reveal rival treasury and Holding upgrades.";case 5->"Disable garrison for next siege (24h).";case 6->"Spawn 5 allied militia at rebellion flag.";default->"Reduce next production cycle by 50%.";};
                LedgerUiStudioDraw.drawString(gui,"LedgerScreen:641:18",font,
                    LedgerUi.trim(font,detail,l.width()-20),l.x()+8,211,INK,false);
                LedgerUiStudioDraw.drawString(gui,"LedgerScreen:642:19",font,"Cost: " + (switch(intriguePage){case 2->300;case 3,4->400;case 5->600;case 6->750;default->450;}) + " Emeralds",l.x()+8,234,INK,false);
                renderLedgerWidgets(gui,mouseX,mouseY,partialTick);return;
            }
            if (convoys == null) {
                LedgerUiStudioDraw.drawString(gui,"LedgerScreen:646:20",font, "Commission a convoy report: 100 emeralds.", l.x()+8,194,INK,false);
                LedgerUiStudioDraw.drawString(gui,"LedgerScreen:647:21",font, LedgerUi.trim(font,"Receive locations, headings and movement reports.",l.width()-16),l.x()+8,214,INK,false);
            } else {
                int tableX=l.x()+7, top=189, tableW=l.width()-14;
                int bottom=Math.max(top+18,height-55);
                int visible=Math.max(1,(bottom-top)/24);
                convoyScroll=Math.min(convoyScroll,Math.max(0,convoys.size()-visible));
                LedgerUiStudioDraw.drawString(gui,"LedgerScreen:649:22",font,
                    convoys.size()+" convoy(s) in last report",tableX+5,143,INK,false);
                LedgerUiTheme.rule(gui,tableX+2,top-4,tableW-4);
                gui.enableScissor(tableX,top,tableX+tableW,bottom);
                for(int i=convoyScroll;i<Math.min(convoyScroll+visible,convoys.size());i++){
                    ConvoySnapshotPayload.Wagon wag=convoys.get(i);
                    int yy=top+(i-convoyScroll)*24;
                    LedgerUi.row(gui,tableX+2,yy,tableW-4,22,i%2==1);
                    LedgerUiStudioDraw.drawString(gui,"LedgerScreen:659:23",font,
                        LedgerUi.trim(font,wag.name(),Math.max(50,tableW/2-22)),tableX+8,yy+3,INK,false);
                    LedgerUiStudioDraw.drawString(gui,"LedgerScreen:660:24",font,
                        LedgerUi.trim(font,DimensionNames.display(wag.dimension()),Math.max(35,tableW/2-40)),tableX+tableW/2-10,yy+3,INK,false);
                    LedgerUiStudioDraw.drawString(gui,"LedgerScreen:661:25",font,
                        LedgerUi.trim(font,wag.heading(),tableW-85),tableX+8,yy+13,INK,false);
                    LedgerUiStudioAssets.drawIfPresent(gui,LedgerUiTheme.BTN_COMPACT,tableX+tableW-71,yy+2,64,19);
                    LedgerUiStudioDraw.drawCenteredString(gui,"LedgerScreen:667:28",font,
                        "Waypoint",tableX+tableW-39,yy+7,0xFFFFFFFF);
                }
                gui.disableScissor();
                int rhs=r.x()+6;
                LedgerUiStudioDraw.drawString(gui,"LedgerScreen:649:rhs",font,
                    "CONVOY INTELLIGENCE",rhs,143,INK,false);
                LedgerUiTheme.rule(gui,rhs,162,r.width()-12);
                LedgerUiStudioDraw.drawString(gui,"LedgerScreen:649:help",font,
                    LedgerUi.trim(font,"Select a waypoint to inspect it on Xaero's map.",r.width()-16),rhs,182,INK,false);
                if(!convoys.isEmpty()){
                    ConvoySnapshotPayload.Wagon first=convoys.get(0);
                    LedgerUiStudioDraw.drawString(gui,"LedgerScreen:649:first",font,
                        "Observed: "+LedgerUi.trim(font,first.name(),24),rhs,220,INK,false);
                    LedgerUiStudioDraw.drawString(gui,"LedgerScreen:649:pos",font,
                        "Position: "+first.x()+", "+first.y()+", "+first.z(),rhs,238,INK,false);
                }
                LedgerUiStudioDraw.drawString(gui,"LedgerScreen:670:29",font,
                    "Scroll: "+(convoys.isEmpty()?0:convoyScroll+1)+"–"+
                    Math.min(convoyScroll+visible,convoys.size())+" / "+convoys.size(),
                    tableX+3,height-53,INK,false);
            }
            renderLedgerWidgets(gui,mouseX,mouseY,partialTick);
            
            return;
        }
        if (tab == 0 && upgradesOpen) {
            List<LedgerPayload.Entry> upgradeRows = filtered();
            LedgerUiStudioDraw.drawString(gui,"LedgerScreen:678:30",font, "HOLDING UPGRADES", l.x()+6,134,INK,false);
            if (selected >= 0 && selected < upgradeRows.size()) {
                LedgerPayload.Entry e = upgradeRows.get(selected);
                if (!upgradePage.isEmpty()) LedgerUiStudioDraw.drawString(gui,"LedgerScreen:681:31",font, LedgerUi.trim(font,e.name(),l.width()-16), l.x()+6,151,INK,false);
                if (upgradePage.isEmpty()) {
                    LedgerUiStudioDraw.drawString(gui,"LedgerScreen:683:32",font, "Select an upgrade to view details.", l.x()+6,height-84,INK,false);
                } else {
                    String title = switch(upgradePage) { case "garrison" -> "Garrison - 500 emeralds"; case "fortifications" -> "Fortifications - 750 emeralds"; case "administration" -> "Estate Administration - 600 emeralds"; case "bulwark" -> "Bulwark - 1000 emeralds"; case "provisions" -> "Siege Provisions - 650 emeralds"; case "counterworks" -> "Sapping Counterworks - 700 emeralds"; case "border_watch" -> "Border Watch - 500 emeralds"; default -> "Last Stand - 900 emeralds"; };
                    boolean owned = switch(upgradePage) { case "garrison" -> e.garrison(); case "fortifications" -> e.fortifications(); case "administration" -> e.administration(); case "bulwark" -> e.bulwark(); default -> java.util.Arrays.asList(e.extraUpgrades().split(",")).contains(upgradePage); };
                    LedgerUiStudioDraw.drawString(gui,"LedgerScreen:687:33",font, LedgerUi.trim(font,title,l.width()-20), l.x()+6,205,INK,false);
                    LedgerUiStudioDraw.drawString(gui,"LedgerScreen:688:34",font, "Status: " + (owned ? "Purchased" : "Not purchased"), l.x()+6,232,INK,false);
                    String detail = switch(upgradePage) { case "garrison" -> "Five reusable Hundred Years War defenders."; case "fortifications" -> "Raid flags require 200% capture progress."; case "administration" -> "+20% emerald and resource production."; case "bulwark" -> "Protects other Holdings from raids."; case "provisions" -> "Regen I for defenders during sieges."; case "counterworks" -> "Mining Fatigue II for attackers."; case "border_watch" -> "Intruder alerts (5-minute cooldown)."; default -> "Resistance I near flag at 75% (150% fortified)."; };
                    LedgerUiStudioDraw.drawString(gui,"LedgerScreen:690:35",font,
                        LedgerUi.trim(font,detail,l.width()-20),l.x()+6,258,INK,false);
                    LedgerUiStudioDraw.drawString(gui,"LedgerScreen:691:35",font,
                        "Purchase and garrison controls",r.x()+8,288,INK,false);
                }
            }
            renderLedgerWidgets(gui,mouseX,mouseY,partialTick);
            
            if (upgradePage.isEmpty()) decorateChoices(gui, mouseX, mouseY, true);
            return;
        }
        if(tab==2){
            LedgerUiStudioDraw.drawString(gui,"LedgerScreen:699:36",font,"Manage your kingdom, relationships and intrigue.",left+10,98,INK,false);
            renderLedgerWidgets(gui,mouseX,mouseY,partialTick);return;
        }
        List<LedgerPayload.Entry> rows = filtered();
        int maxPage = Math.max(0, (rows.size() - 1) / ROWS);
        page = Math.min(page, maxPage);
        LedgerUiStudioDraw.drawString(gui,"LedgerScreen:705:37",font, rows.size() + " territories  •  Page " + (page + 1) + "/" + (maxPage + 1),
            left + 10, tab == 0 ? 119 : 98, INK, false);
        for (int i = 0; i < ROWS; i++) {
            int idx = page * ROWS + i;
            if (idx >= rows.size()) break;
            LedgerPayload.Entry e = rows.get(idx);
            int y = (tab == 0 ? 130 : 110) + i * (tab == 0 ? 15 : 18);
            boolean hover = mouseX >= left + 6 && mouseX <= left + 310 && mouseY >= y && mouseY < y + 17;
            boolean active = selected == idx;
            gui.fill(left + 6, y, left + 311, y + 17,
                active ? 0xFFB99560 : hover ? 0xFFD8C49D : (i % 2 == 0 ? 0xFFE5D5B8 : 0xFFF0E5D0));
            gui.fill(left + 6, y + (tab == 0 ? 14 : 16), left + 311, y + (tab == 0 ? 15 : 17), 0xFFBBA680);
            LedgerUiStudioDraw.drawString(gui,"LedgerScreen:717:38",font, (e.poi() ? "§6◆ §0" : "§2◆ §0") + trim(e.name(), 20),
                left + 11, y + 4, INK, false);
            if (tab == 1) {
                String amount = e.poi() ? trim(e.stored(), 13) : Math.max(0, e.emeralds()) + " emeralds";
                LedgerUiStudioDraw.drawString(gui,"LedgerScreen:721:39",font, trim(amount, 18), left + 137, y + 4, INK, false);
                boolean overButton = mouseX >= left + 257 && mouseX < left + 307 && mouseY >= y + 1 && mouseY < y + 16;
                gui.fill(left + 257, y + 1, left + 307, y + 16, overButton ? 0xFF63834D : 0xFF49683B);
                LedgerUiStudioDraw.drawCenteredString(gui,"LedgerScreen:724:40",font, "§fCollect", left + 282, y + 4, 0xFFFFFFFF);
            } else {
                String secondary = landTab==0 ? (e.poi() ? "Estate" : !e.liege().equals("Independent") ? "Vassal" : "Holding") : e.owner();
                LedgerUiStudioDraw.drawString(gui,"LedgerScreen:727:41",font, trim(secondary, 19), left + 169, y + 4, INK, false);
            }
        }
        if (selected >= 0 && selected < rows.size()) {
            LedgerPayload.Entry e = rows.get(selected);
            int y = 252;
            LedgerUiStudioDraw.drawString(gui,"LedgerScreen:733:42",font, "§6§l" + trim(e.name(), 43), left + 10, y, INK, false);
            if (tab == 1) {
                LedgerUiStudioDraw.drawString(gui,"LedgerScreen:735:43",font, "§6Production per cycle:", left + 10, y + 14, INK, false);
                drawWrapped(gui, productionText(e), left + 10, y + 27, 48);
                if (e.administration()) LedgerUiStudioDraw.drawString(gui,"LedgerScreen:737:44",font, "§9Estate Administration: +20%", left + 10, y + 38, 0xFF2765B2, false);
                LedgerUiStudioDraw.drawString(gui,"LedgerScreen:738:45",font, "§6Stored resources:", left + 10, y + 51, INK, false);
                drawWrapped(gui, e.poi() ? e.stored() : Math.max(0, e.emeralds()) + " emeralds", left + 10, y + 63, 48);
            } else if (landTab == 2) {
                LedgerUiStudioDraw.drawString(gui,"LedgerScreen:741:46",font, "Produces: "+trim(e.outputs(), 43),left+10,y+16,INK,false);
                LedgerUiStudioDraw.drawString(gui,"LedgerScreen:742:47",font, trim(DimensionNames.display(e.dimension()), 32), left + 10, y + 29, INK, false);
                LedgerUiStudioDraw.drawString(gui,"LedgerScreen:743:48",font, "X " + e.x() + "  Y " + e.y() + "  Z " + e.z(), left + 10, y + 42, INK, false);
                drawUpgradeSummary(gui, e, left + 10, y + 55);
            } else {
                LedgerUiStudioDraw.drawString(gui,"LedgerScreen:746:49",font, (landTab==0 ? "Type: "+(e.poi()?"Estate":e.liege().equals("Independent")?"Holding":"Vassal") : "Owner: "+trim(e.owner(),24)) + "   Liege: " + trim(landTab == 0 && !e.poi() && e.liege().equals("Independent") ? e.owner() : e.liege(), 22), left + 10, y + 14, INK, false);
                LedgerUiStudioDraw.drawString(gui,"LedgerScreen:747:50",font, "Location: " + trim(DimensionNames.display(e.dimension()), 22) + "  " + e.x() + ", " + e.y() + ", " + e.z(), left + 10, y + 27, INK, false);
                LedgerUiStudioDraw.drawString(gui,"LedgerScreen:748:51",font, "Size: " + e.size() + "x" + e.size() + " chunks  |  " + trim(e.siege(), 24), left + 10, y + 40, INK, false);
                LedgerUiStudioDraw.drawString(gui,"LedgerScreen:749:52",font, "Siege immunity: " + duration(e.cooldown()), left + 10, y + 53, INK, false);
                drawUpgradeSummary(gui, e, left + 10, y + 66);
                if (tab == 0 && landTab == 0 && e.travelAllowed()) {
                    boolean over = mouseX >= left + 226 && mouseX < left + 307 && mouseY >= y + 65 && mouseY < y + 84;
                    gui.fill(left + 226, y + 65, left + 307, y + 84, over ? 0xFF8C673D : 0xFF62462C);
                    LedgerUiStudioDraw.drawString(gui,"LedgerScreen:754:53",font, "Travel", left + 266 - font.width("Travel") / 2, y + 70, 0xFFFFFFFF, false);
                }
            }
        } else {
            LedgerUiStudioDraw.drawString(gui,"LedgerScreen:758:54",font, tab == 1 ? "Select a holding to view its resources." : "Select a territory to view details.",
                left + 10, 253, INK, false);
        }
        if (tab == 1) LedgerUiStudioDraw.drawCenteredString(gui,"LedgerScreen:761:55",font, "Next tax cycle: " + duration(snapshot.nextCycleMillis()), left + 160, height - 30, 0xFFFFFFFF);
        renderLedgerWidgets(gui,mouseX,mouseY,partialTick);
    }

    private static long administered(long base, boolean administration) {
        return administration && base > 0 ? base + (base + 4L) / 5L : base;
    }

    private String productionText(LedgerPayload.Entry e) {
        if (!e.poi()) return administered((long)e.size() * e.size(), e.administration()) + " emeralds";
        if (!e.administration() || "None".equals(e.outputs())) return e.outputs();
        // Output entries arrive from the server as "<quantity> <resource>".
        StringBuilder result = new StringBuilder();
        for (String entry : e.outputs().split(", ")) {
            String[] parts = entry.split(" ", 2);
            if (!result.isEmpty()) result.append(", ");
            try {
                result.append(administered(Long.parseLong(parts[0]), true)).append(" ").append(parts.length > 1 ? parts[1] : "");
            } catch (NumberFormatException ex) { result.append(entry); }
        }
        return result.toString();
    }

    private void drawUpgradeSummary(GuiGraphics gui, LedgerPayload.Entry e, int x, int y) {
        // Keep the detail column clear of the Travel button at the right.
        // One upgrade per line avoids clipping long names such as Estate Administration.
        final int blue = 0xFF2765B2;
        LedgerUiStudioDraw.drawString(gui,"LedgerScreen:788:56",font, "Upgrades:", x, y, blue, false);
        java.util.List<String> upgrades = new java.util.ArrayList<>();
        if (e.garrison()) upgrades.add("Garrison");
        if (e.fortifications()) upgrades.add("Fortifications");
        if (e.administration()) upgrades.add("Estate Administration");
        if (e.bulwark()) upgrades.add("Bulwark");
        if (upgrades.isEmpty()) upgrades.add("None");
        for (int i = 0; i < upgrades.size(); i++) {
            LedgerUiStudioDraw.drawString(gui,"LedgerScreen:796:57",font, "- " + upgrades.get(i), x + 4, y + 12 + i * 12, blue, false);
        }
    }

    private void drawWrapped(GuiGraphics gui, String value, int x, int y, int maxChars) {
        String remaining = value == null ? "None" : value;
        for (int line = 0; line < 2 && !remaining.isEmpty(); line++) {
            int end = Math.min(maxChars, remaining.length());
            if (end < remaining.length()) {
                int split = remaining.lastIndexOf(", ", end);
                if (split > 0) end = split + 1;
            }
            LedgerUiStudioDraw.drawString(gui,"LedgerScreen:808:58",font, trim(remaining.substring(0, end).trim(), maxChars), x, y + line * 11, INK, false);
            remaining = remaining.substring(end).trim();
        }
    }
    private static String trim(String s, int max) { return s.length() <= max ? s : s.substring(0, max - 3) + "..."; }
    private static String duration(long millis) {
        long sec = Math.max(0, millis / 1000);
        return (sec / 3600) + "h " + (sec % 3600 / 60) + "m";
    }
    @Override public boolean mouseClicked(double x, double y, int button) {
        if(liveEditor.editing())return liveEditor.click(this,x,y,button);
        if(ledgerPicker!=null){LedgerUi.SearchPicker clickedPopup=ledgerPicker;clickedPopup.click(x,y,button);if(ledgerPicker==clickedPopup&&clickedPopup.isClosed())ledgerPicker=null;return true;}
        if (convoyWaypointClicked(x, y, button)) return true;
        if(button==0&&tab<2&&!upgradesOpen){
            int listTop=listPanelTop()+14,rowH=listRowHeight();
            LedgerUiLayout.Bounds left=leftPage();
            if(x>=left.x()+12&&x<left.right()-12
                &&y>=listTop&&y<listTop+mainRowsPerPage()*rowH){
                int row=((int)y-listTop)/rowH;
                if(((int)y-listTop)%rowH<rowH-2){
                    int idx=page*mainRowsPerPage()+row;
                    List<LedgerPayload.Entry> rows=filtered();
                    if(idx<rows.size()){
                        LedgerPayload.Entry e=rows.get(idx);
                        int collectLeft=left.right()-80;
                        if(tab==1&&x>=collectLeft&&x<collectLeft+65)
                            PacketDistributor.sendToServer(new LedgerCollectPayload(e.dimension(),e.x(),e.y(),e.z()));
                        else{selected=idx;updateTabWidgets();}
                        return true;
                    }
                }
            }
        }

        if (upgradesOpen) return super.mouseClicked(x, y, button);
        int left = width / 2 - 160;
        if (button == 0 && tab == 0 && landTab == 0 && selected >= 0 &&
                x >= travelX() && x < travelX()+144 && y >= travelY() && y < travelY()+21) {
            List<LedgerPayload.Entry> entries = filtered();
            if (selected < entries.size()) {
                LedgerPayload.Entry e = entries.get(selected);
                if (!e.travelAllowed()) return true;
                PacketDistributor.sendToServer(new LedgerTravelPayload(e.dimension(), e.x(), e.y(), e.z()));
                return true;
            }
        }
        return super.mouseClicked(x, y, button);
    }
    private boolean convoyWaypointClicked(double x, double y, int button) {
        if (button != 0 || tab != 2 || !intrigueOpen || intriguePage != 1 || convoys == null) return false;
        int left = leftPage().x()+7, tableW=leftPage().width()-14;
        int top = 189;
        int bottom = Math.max(top + 18, height - 55);
        if (x < left + tableW-71 || x >= left + tableW-7 || y < top || y >= bottom) return false;
        int index = convoyScroll + ((int)y - top) / 24;
        if (index < 0 || index >= convoys.size()) return false;
        XaeroConvoyWaypoints.openWaypointEditor(this, convoys.get(index));
        return true;
    }
    @Override public boolean mouseDragged(double mx,double my,int button,double dx,double dy){
        if(liveEditor.editing())return liveEditor.drag(mx,my,button);
        return super.mouseDragged(mx,my,button,dx,dy);
    }
    @Override public boolean mouseReleased(double mx,double my,int button){
        if(liveEditor.editing())return liveEditor.release(button);
        return super.mouseReleased(mx,my,button);
    }
    @Override public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if(ledgerPicker!=null)return ledgerPicker.wheel(scrollY);
        if (tab == 3 && scrollY != 0 && x>=warLeft()+12 && x<=warLeft()+warWidth()-12 && y>=warTop()+186 && y<=warTop()+406) {
            int count = PatrolScreen.companies().size();
            warScroll = Math.max(0, Math.min(Math.max(0, count - 3), warScroll - (int)Math.signum(scrollY)));
            refreshWarCompanyButtons();
            return true;
        }
        if (tab == 2 && intrigueOpen && intriguePage==1 && convoys != null && x >= leftPage().x()+7 && x <= leftPage().right()-7 && y >= 189 && y < height - 55 && scrollY != 0) {
            int visible = Math.max(1, (Math.max(189 + 18, height - 55) - 189) / 24);
            convoyScroll = Math.max(0, Math.min(Math.max(0, convoys.size() - visible), convoyScroll - (int)Math.signum(scrollY)));
            return true;
        }
        if (tab < 2 && y >= (tab == 0 ? 130 : 100) && y <= 240 && scrollY != 0) {
            int maxPage = Math.max(0, (filtered().size() - 1) / mainRowsPerPage());
            page = Math.max(0, Math.min(maxPage, page - (int)Math.signum(scrollY)));
            selected = -1;
            return true;
        }
        return super.mouseScrolled(x, y, scrollX, scrollY);
    }
    @Override public boolean keyPressed(int key,int scan,int modifiers){
        if(liveEditor.editing()&&key==256){liveEditor.editing(false);return true;}
        if(ledgerPicker!=null){LedgerUi.SearchPicker activePopup=ledgerPicker;activePopup.key(key,scan,modifiers);if(ledgerPicker==activePopup&&activePopup.isClosed())ledgerPicker=null;return true;}
        return super.keyPressed(key,scan,modifiers);
    }
    @Override public boolean charTyped(char c,int modifiers){
        if(ledgerPicker!=null)return ledgerPicker.character(c,modifiers);
        return super.charTyped(c,modifiers);
    }
    @Override public boolean isPauseScreen() { return false; }
}
