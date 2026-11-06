package com.bannerclaim;

import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;

/** Reproduces the reported 540-character admin line and stresses the full snapshot. */
public final class AdminSnapshotAudit {
    private static void require(boolean condition,String message){if(!condition)throw new AssertionError(message);}
    private static AdminSnapshotPayload.KingdomView view(List<String> lines){
        return new AdminSnapshotPayload.KingdomView("Test realm",100,10,20,5,15,32,20,32,100,200,true,
            lines,lines,lines,lines,lines,lines,lines,List.of("Personality: Test"),lines,lines,
            Collections.nCopies(16,new AdminSnapshotPayload.RelationView("界".repeat(128),-100,5)),
            AdminSnapshotPayload.CycleTrends.unavailable());
    }
    private static AdminSnapshotPayload roundTrip(AdminSnapshotPayload payload,boolean checkSize){
        var b=new RegistryFriendlyByteBuf(Unpooled.buffer(),RegistryAccess.EMPTY);
        try{
            AdminSnapshotPayload.STREAM_CODEC.encode(b,payload);
            if(checkSize)require(b.readableBytes()<1024*1024,"Admin snapshot exceeds custom-payload cap: "+b.readableBytes());
            var decoded=AdminSnapshotPayload.STREAM_CODEC.decode(b);
            require(b.readableBytes()==0,"Unread admin packet bytes");return decoded;
        }finally{b.release();}
    }
    public static void main(String[] args){
        String report="x".repeat(540);
        var decoded=roundTrip(new AdminSnapshotPayload(List.of(view(List.of(report))),true),true);
        require(decoded.kingdoms().get(0).economyObjectives().get(0).equals(report),"Reported 540-character line was not preserved");
        require(decoded.kingdoms().get(0).militaryObjectives().get(0).equals(report),"Long military objective lost");
        require(decoded.kingdoms().get(0).politicsHistory().get(0).equals(report),"Long history record lost");
        List<String> history=new ArrayList<>();for(int i=0;i<150;i++)history.add(i+": "+"界".repeat(5000));
        var stress=roundTrip(new AdminSnapshotPayload(Collections.nCopies(8,view(history)),true),true);
        var kingdom=stress.kingdoms().get(0);
        require(kingdom.economyObjectives().size()<=128&&kingdom.economyHistory().size()<=70,"Encoder exceeded decoder list limits");
        require(kingdom.economyHistory().stream().anyMatch(s->s.startsWith("149: ")),"Newest history was dropped");
        require(kingdom.economyHistory().stream().anyMatch(s->s.contains("omitted")),"History omission was not disclosed");
        require(kingdom.garrisons().size()==64&&kingdom.garrisons().get(63).startsWith("63: "),"Holding indexes shifted");
        require(history.size()==150&&history.get(149).length()>4096,"Saved source data was mutated");
        var empty=roundTrip(new AdminSnapshotPayload(List.of(),false),true);
        require(empty.kingdoms().isEmpty()&&!empty.simulationEnabled(),"Empty snapshot corrupted");
        System.out.println("Admin snapshot audit passed: exact 540-character regression, eight-kingdom Unicode packet budget, recent history, holding indexes and immutable source data");
    }
}
