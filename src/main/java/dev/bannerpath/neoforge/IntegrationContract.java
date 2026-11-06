package dev.bannerpath.neoforge;

/** Integration checklist for the Realmforge source project. No runtime patching of compiled bytecode. */
public final class IntegrationContract {
    private IntegrationContract() {}
    /*
    1. On company soldier spawn or association: registry.register(mob.getUUID(), companyUUID, BANNERCLAIM_COMPANY).
    2. On RegimentLab test entity spawn: registry.register(mob.getUUID(), skirmishUUID, REGIMENTLAB).
    3. On despawn/death: registry.unregister(mob.getUUID()).
    4. For registered soldiers ONLY, disable competing vanilla path goals and navigation moveTo orders.
       Existing attack-target and other nonmovement AI may remain, but must not issue movement.
    5. On march: sample loaded terrain on server thread; submit one group-representative route.
    6. On combat: submit per-soldier short-range requests, with throttling and target movement hysteresis.
    7. Main server tick: service.drain(N), validate terrain revision and entity membership before installing result.
    8. Record and publish benchmarks for same troop counts / maps / simulated encounters.
    */
}
