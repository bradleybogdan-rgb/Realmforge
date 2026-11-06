package com.bannerclaim;

import java.util.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Admin-only live intelligence. Three bounded event streams and three live objective panels. */
public record AdminSnapshotPayload(List<KingdomView> kingdoms,boolean simulationEnabled) implements CustomPacketPayload {
    /** Recent delta is the actual score change since the most recent economic assessment. */
    public record RelationView(String name,int score,int recentDelta) {}
    /** Actual changes across the last completed 30-minute assessment, including its diplomacy pass.
     * Never confuse these with the forecast operating flow for the NEXT cycle. */
    public record CycleTrends(boolean available,int treasury,int growth,int income,int upkeep,
        int net,int companies,int garrison,int holdings,int weariness) {
        public static CycleTrends unavailable(){return new CycleTrends(false,0,0,0,0,0,0,0,0,0);}
        public static CycleTrends difference(CycleTrends after,CycleTrends before){
            return new CycleTrends(true,after.treasury-before.treasury,after.growth-before.growth,
                after.income-before.income,after.upkeep-before.upkeep,after.net-before.net,
                after.companies-before.companies,after.garrison-before.garrison,
                after.holdings-before.holdings,after.weariness-before.weariness);
        }
    }
    public record KingdomView(String name,int treasury,int growth,int income,int upkeep,int netIncome,int holdings,
        int companies,int cap,int garrison,int power,boolean ai,
        List<String> economyObjectives,List<String> militaryObjectives,List<String> politicsObjectives,
        List<String> economyHistory,List<String> militaryHistory,List<String> politicsHistory,
        List<String> garrisons,List<String> identitySummary,List<String> identityDetails,
        List<String> identityEffects,List<RelationView> relations,CycleTrends trends) {}

    public static final Type<AdminSnapshotPayload> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(BannerClaim.MODID,"admin_snapshot"));
    private static final int MAX_LINE=4096;
    private static final String OMITTED="Additional entries omitted from this display; saved records are unchanged.";
    // Per-panel budgets keep all eight kingdoms comfortably below the 1 MiB payload cap,
    // including worst-case three-byte UTF-8 text. History retains its newest records.
    private static void writeLines(RegistryFriendlyByteBuf b,List<String> lines,int max,int budget,boolean history){
        List<String> display=new ArrayList<>();int remaining=budget-OMITTED.length();
        boolean omitted=false;
        for(int i=0;i<lines.size();i++){
            if(display.size()>=max-1||remaining<=0){omitted=true;break;}
            String original=lines.get(history?lines.size()-1-i:i);
            String line=bounded(original,Math.min(MAX_LINE,remaining));
            display.add(line);remaining-=line.length();
        }
        if(history)Collections.reverse(display);
        if(omitted){if(history)display.add(0,OMITTED);else display.add(OMITTED);}
        b.writeVarInt(display.size());for(String line:display)b.writeUtf(line,MAX_LINE);
    }
    private static String bounded(String text,int max){
        if(text.length()<=max)return text;
        int end=Math.max(0,max-1);if(end>0&&Character.isHighSurrogate(text.charAt(end-1)))end--;
        return text.substring(0,end)+"…";
    }
    private static List<String> readLines(RegistryFriendlyByteBuf b,int max){
        int count=b.readVarInt();if(count<0||count>max)throw new IllegalArgumentException("Invalid admin list length: "+count);
        List<String> lines=new ArrayList<>(count);for(int i=0;i<count;i++)lines.add(b.readUtf(MAX_LINE));return lines;
    }
    public static final StreamCodec<RegistryFriendlyByteBuf,AdminSnapshotPayload> STREAM_CODEC=StreamCodec.of(
        (b,p)->{
            b.writeBoolean(p.simulationEnabled());b.writeVarInt(p.kingdoms().size());
            for(KingdomView k:p.kingdoms()){
                b.writeUtf(k.name(),128);b.writeVarInt(k.treasury());b.writeVarInt(k.growth());
                b.writeVarInt(k.income());b.writeVarInt(k.upkeep());b.writeVarInt(k.netIncome());b.writeVarInt(k.holdings());
                b.writeVarInt(k.companies());b.writeVarInt(k.cap());b.writeVarInt(k.garrison());
                b.writeVarInt(k.power());b.writeBoolean(k.ai());
                writeLines(b,k.economyObjectives(),128,4096,false);writeLines(b,k.militaryObjectives(),128,4096,false);writeLines(b,k.politicsObjectives(),128,4096,false);
                writeLines(b,k.economyHistory(),70,4096,true);writeLines(b,k.militaryHistory(),70,4096,true);writeLines(b,k.politicsHistory(),70,4096,true);
                // Garrison rows are selected by index in the admin UI. Never insert or drop
                // rows in the middle of this list when bounding descriptive text.
                int garrisons=Math.min(64,k.garrisons().size());b.writeVarInt(garrisons);
                for(int j=0;j<garrisons;j++)b.writeUtf(bounded(k.garrisons().get(j),128),MAX_LINE);
                writeLines(b,k.identitySummary(),20,512,false);writeLines(b,k.identityDetails(),64,1024,false);
                writeLines(b,k.identityEffects(),64,1024,false);
                b.writeVarInt(k.relations().size());
                for(RelationView r:k.relations()){
                    b.writeUtf(r.name(),128);b.writeVarInt(r.score());b.writeVarInt(r.recentDelta());
                }
                CycleTrends t=k.trends();
                b.writeBoolean(t.available());
                b.writeVarInt(t.treasury());b.writeVarInt(t.growth());b.writeVarInt(t.income());
                b.writeVarInt(t.upkeep());b.writeVarInt(t.net());b.writeVarInt(t.companies());
                b.writeVarInt(t.garrison());b.writeVarInt(t.holdings());b.writeVarInt(t.weariness());
            }
        },
        b->{
            boolean enabled=b.readBoolean();int count=b.readVarInt();
            if(count<0||count>8)throw new IllegalArgumentException("Invalid kingdom count: "+count);
            List<KingdomView> kingdoms=new ArrayList<>(count);
            for(int i=0;i<count;i++){
                String name=b.readUtf(128);
                int treasury=b.readVarInt(),growth=b.readVarInt(),income=b.readVarInt(),upkeep=b.readVarInt(),
                    netIncome=b.readVarInt(),holdings=b.readVarInt(),companies=b.readVarInt(),cap=b.readVarInt(),
                    garrison=b.readVarInt(),power=b.readVarInt();boolean ai=b.readBoolean();
                List<String> economyObjectives=readLines(b,128),militaryObjectives=readLines(b,128),politicsObjectives=readLines(b,128);
                List<String> economyHistory=readLines(b,70),militaryHistory=readLines(b,70),politicsHistory=readLines(b,70);
                List<String> garrisons=readLines(b,64);
                List<String> identitySummary=readLines(b,20),identityDetails=readLines(b,64);
                List<String> identityEffects=readLines(b,64);
                int relationCount=b.readVarInt();
                if(relationCount<0||relationCount>16)throw new IllegalArgumentException("Invalid relation count: "+relationCount);
                List<RelationView> relations=new ArrayList<>(relationCount);
                for(int j=0;j<relationCount;j++)relations.add(new RelationView(b.readUtf(128),b.readVarInt(),b.readVarInt()));
                CycleTrends trends=new CycleTrends(b.readBoolean(),b.readVarInt(),b.readVarInt(),
                    b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),
                    b.readVarInt(),b.readVarInt());
                kingdoms.add(new KingdomView(name,treasury,growth,income,upkeep,netIncome,holdings,companies,cap,garrison,power,ai,
                    economyObjectives,militaryObjectives,politicsObjectives,economyHistory,militaryHistory,politicsHistory,garrisons,
                    identitySummary,identityDetails,identityEffects,relations,trends));
            }
            return new AdminSnapshotPayload(kingdoms,enabled);
        });
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
