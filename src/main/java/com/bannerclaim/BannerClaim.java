package com.bannerclaim;

import org.slf4j.Logger;
import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;

@Mod(BannerClaim.MODID)
public class BannerClaim {
    public static final String MODID = "bannerclaim";
    public static final Logger LOGGER = LogUtils.getLogger();

    public BannerClaim(IEventBus modEventBus, ModContainer modContainer) {
        modContainer.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
        modEventBus.addListener(ClaimMapNetwork::register);
        new com.bannerclaim.ascendancy.Ascendancy(modEventBus);
        modEventBus.addListener(RegimentChunkloadTest::registerTickets);
        LedgerItems.ITEMS.register(modEventBus);
        NoticeBoardBlocks.BLOCKS.register(modEventBus);
        ArchitectBlocks.BLOCKS.register(modEventBus);
        BannerClaimCreativeTabs.TABS.register(modEventBus);
        NeoForge.EVENT_BUS.register(new NoticeBoardVillagePlacement());
        TroopInventoryMenu.TYPES.register(modEventBus);
        NeoForge.EVENT_BUS.register(new WorldChronicle());
        NeoForge.EVENT_BUS.register(new RenownManager());
        NeoForge.EVENT_BUS.register(new TerritoryConduct());
        NeoForge.EVENT_BUS.register(new EnvironmentalResponsibility());
        NeoForge.EVENT_BUS.register(new VillageMomentTracker());
        NeoForge.EVENT_BUS.register(new ServerSessionState());
        NeoForge.EVENT_BUS.register(new SpyManager());
        NeoForge.EVENT_BUS.register(new ClaimEvents());
        NeoForge.EVENT_BUS.register(ClaimMapNetwork.class);
        NeoForge.EVENT_BUS.register(new DiplomacyManager());
        NeoForge.EVENT_BUS.register(PatrolManager.class);
        NeoForge.EVENT_BUS.register(new NpcKingdomManager());
        NeoForge.EVENT_BUS.register(new FactionWebEditor());
        NeoForge.EVENT_BUS.register(new LedgerWebBridge());
        NeoForge.EVENT_BUS.register(MobUnitBridge.class);
        NeoForge.EVENT_BUS.register(new RegimentLab());
        NeoForge.EVENT_BUS.register(RegimentCommandBridge.class);
        NeoForge.EVENT_BUS.register(BattalionManager.class);
        NeoForge.EVENT_BUS.register(BannerAI.class);
        NeoForge.EVENT_BUS.register(RegimentRenderRosterSync.class);
        NeoForge.EVENT_BUS.register(RegimentBenchmarkServer.class);
        NeoForge.EVENT_BUS.register(RegimentChunkloadTest.class);
        LOGGER.info("Realmforge loaded (mod ID: bannerclaim)");
        NeoForge.EVENT_BUS.register(UnifiedWheelServer.class);
    }
}
