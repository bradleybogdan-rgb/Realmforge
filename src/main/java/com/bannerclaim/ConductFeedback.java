package com.bannerclaim;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

final class ConductFeedback {
    static void show(ServerPlayer player,String action,String detail,boolean major){
        String text=action+" — "+detail;
        player.displayClientMessage(Component.literal(text),true);
        if(major)player.sendSystemMessage(Component.literal(text));
    }
    private ConductFeedback() {}
}
