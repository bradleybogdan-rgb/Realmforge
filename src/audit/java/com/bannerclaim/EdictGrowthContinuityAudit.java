package com.bannerclaim;

/** Public Granaries should be a sensible long-term choice, not a threshold flip. */
public final class EdictGrowthContinuityAudit {
    private static void verify(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    private static NpcEdicts.Facts facts(int deficit,int holdings,int development){
        return new NpcEdicts.Facts(50,10000,0,0,0,0,0,0,0,0,development,
            0,0,0,0,120,deficit,holdings);
    }
    public static void main(String[] args){
        var p=NpcEdicts.Policy.PUBLIC_GRANARIES;
        double shortage=NpcEdicts.value(p,facts(8,1,20),true);
        double funded=NpcEdicts.value(p,facts(0,1,20),true);
        verify(shortage>0&&funded>0,"temporary shortage-zero shouldn't force a granary repeal");
        verify(NpcEdicts.value(p,facts(8,12,20),false)<0,
            "flat growth bonus should not dominate established kingdoms");
        verify(NpcEdicts.value(p,facts(8,1,0),false)<0,
            "no remaining development means no justification for growth edict");
        verify(NpcEdicts.value(p,facts(8,1,20),true)>
            NpcEdicts.value(p,facts(8,1,20),false),"continuation must ignore sunk enactment cost");
        System.out.println("Edict growth continuity audit passed: funded milestones, mature kingdom scarcity and no sunk-cost double counting");
    }
}
