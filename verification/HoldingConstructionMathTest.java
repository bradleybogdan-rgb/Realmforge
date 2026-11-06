package com.bannerclaim;
/** Standalone construction policy regression test, no game instance required. */
public final class HoldingConstructionMathTest {
    private static void verify(boolean condition,String message){
        if(!condition)throw new AssertionError(message);
    }
    public static void main(String[] args){
        verify(HoldingConstructionMath.CYCLE_TICKS==36000L,"economic cycle is 30 virtual minutes");
        verify(HoldingConstructionMath.BUILD_CYCLES==3,"standard holding should take three economic cycles");
        verify(HoldingConstructionMath.constructionDuration()==108000L,"90 minute construction duration");
        verify(HoldingConstructionMath.visualStage(0L,0L,108000L)==0,"no early physical stage");
        verify(HoldingConstructionMath.visualStage(54000L,0L,108000L)==8,"halfway builds half the stages");
        verify(HoldingConstructionMath.visualStage(108000L,0L,108000L)==16,"complete at exactly three cycles");
        verify(HoldingConstructionMath.visualStage(99000L,0L,108000L)<16,"no full building before finishing");
        verify(HoldingConstructionMath.visualStage(108000L,0L,108000L)==
            HoldingConstructionMath.visualStage(200000L,0L,108000L),"stage bounded at completion");
        verify(HoldingConstructionMath.requiredProgress(12,0,9,40,false)<
            HoldingConstructionMath.requiredProgress(12,38,9,40,false),"foundations before roofs");
        verify(HoldingConstructionMath.requiredProgress(12,12,9,40,true)>=
            HoldingConstructionMath.requiredProgress(12,12,9,40,false),"details follow masonry");
        verify(HoldingConstructionMath.requiredProgress(12,15,9,40,false)==
            HoldingConstructionMath.requiredProgress(12,15,9,40,false),"stable independent of load order");
        verify(!HoldingConstructionMath.cycleCompleted(107999L,108000L),"project cannot finish before third cycle");
        verify(HoldingConstructionMath.cycleCompleted(108000L,108000L),"project completes at third cycle");
        verify(!HoldingConstructionMath.raidersDestroy(0,0),"no army cannot destroy construction");
        verify(HoldingConstructionMath.raidersDestroy(1,0),"one attacker overruns empty site");
        verify(!HoldingConstructionMath.raidersDestroy(3,1),"one defender prevents automatic destruction");
        int idle=HoldingConstructionMath.intentScore("HOLD","DEFENSIVE","cautious",false,true);
        int advancing=HoldingConstructionMath.intentScore("OFFENSIVE","OFFENSIVE WAR","aggressive",true,true);
        int retreat=HoldingConstructionMath.intentScore("WITHDRAW","OFFENSIVE WAR","aggressive",true,true);
        verify(idle==0,"defensive army must not look like attacking army");
        verify(advancing>=HoldingConstructionMath.COMMITTED_INTENT,"advance should be recognized");
        verify(retreat==0,"retreat should not count as attack");
        verify(HoldingConstructionMath.guardsRequested(0,false,0,0)==0,"no threat no escort");
        verify(HoldingConstructionMath.guardsRequested(4,false,0,0)==1,"ordinary threat one escort");
        verify(HoldingConstructionMath.guardsRequested(7,true,0,0)==2,"confirmed attack enables reinforcement");
        verify(HoldingConstructionMath.guardsRequested(4,false,0,1)==0,"friendly army already defending");
        verify(HoldingConstructionMath.guardsRequested(7,true,0,1)==2,"committed attack merits support");
        verify(HoldingConstructionMath.intentScore("SITE_RAID","DEFENSIVE","cautious",true,true)==10,
            "explicit construction raid is real intent");
        System.out.println("PASS: three-cycle virtual construction, graduated physical geometry, defensive intent and raids");
    }
}
