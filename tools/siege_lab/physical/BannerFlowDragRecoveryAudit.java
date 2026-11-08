package com.bannerclaim;

/** Pure contract for player-dragged frontage, current formation identity,
 * final facing and the new local anti-stuck nudge (not a physical GameTest). */
public final class BannerFlowDragRecoveryAudit {
    private BannerFlowDragRecoveryAudit(){}
    private static void check(boolean value,String message){
        if(!value)throw new AssertionError(message);
    }
    public static void main(String[] args){
        String[] formations={"line","column","square","wedge","split","box",
            "circle","shield_wall","pike_hedge","loose_order","schiltron","volley_line"};
        for(String kind:formations){
            BannerFlowLayout normal=BannerFlowLayout.build(kind,6,50);
            BannerFlowLayout dragged=BannerFlowLayout.build(kind,12,50);
            check(normal.formation.equals(kind) && dragged.formation.equals(kind),
                kind+" must remain selected after a right-drag");
            check(normal.size()==50&&dragged.size()==50,
                kind+" must retain original soldier identities");
            for(int i=0;i<50;i++){
                var point=dragged.at(i);
                check(Double.isFinite(point.side())&&Double.isFinite(point.depth())
                    &&point.pathBehind()>=.5,kind+" invalid member geometry "+i);
            }
            var a=dragged.at(0);
            var p=BannerFlowLayout.atHeading(100,120,0,a.side(),a.depth());
            var q=BannerFlowLayout.atHeading(100,120,Math.PI/2,a.side(),a.depth());
            check(Math.abs(Math.hypot(p.x()-100,p.z()-120)
                    -Math.hypot(q.x()-100,q.z()-120))<1e-8,
                kind+" final facing should rotate its same formation offsets");
        }
        // The preview renders (side*cos-depth*sin,
        // -side*sin-depth*cos). The physical placement MUST use exactly
        // those same fixed world targets at the ordered drag heading.
        var previewLayout=BannerFlowLayout.build("wedge",10,50);
        double angle=1.2345,centerX=123.5,centerZ=-42.5;
        for(int i=0;i<50;i++){
            var slot=previewLayout.at(i);
            var actual=BannerFlowLayout.atHeading(
                centerX,centerZ,angle,slot.side(),slot.depth());
            double expectedX=centerX+slot.side()*Math.cos(angle)
                -slot.depth()*Math.sin(angle);
            double expectedZ=centerZ-slot.side()*Math.sin(angle)
                -slot.depth()*Math.cos(angle);
            check(Math.abs(actual.x()-expectedX)<1e-9
                && Math.abs(actual.z()-expectedZ)<1e-9,
                "Soldier "+i+" world target disagrees with the RMB drag ghost");
            var repeat=BannerFlowLayout.atHeading(
                centerX,centerZ,angle,slot.side(),slot.depth());
            check(repeat.equals(actual),
                "Deployment targets must NOT drift while soldiers fill ranks");
        }
        var narrow=BannerFlowLayout.build("line",5,50);
        var wide=BannerFlowLayout.build("line",12,50);
        check(wide.at(11).side()-wide.at(0).side()>12.0,
            "dragged line should widen without becoming a square");
        check(narrow.at(4).side()-narrow.at(0).side()<8,
            "narrow drag should preserve a narrow line");
        double from=Math.PI-.02,target=-Math.PI+.02;
        double next=BannerFlowLayout.approachHeading(from,target,.055);
        check(Math.abs(Math.atan2(Math.sin(target-next),Math.cos(target-next)))<.001,
            "facing must take shortest turn across +/-PI");
        // Arrival only rotates the visual heading. The exact fixed target
        // coordinates are independent of this smoothly changing angle.
        double east=Math.PI/2;
        check(Math.abs(BannerFlowLayout.arrivalFacing(0,east,8))<1e-9,
            "do not pre-turn far from the final slot");
        check(Math.abs(BannerFlowLayout.arrivalFacing(0,east,0)-east)<1e-9,
            "final direction must be exact when occupying the slot");
        double halfway=BannerFlowLayout.arrivalFacing(0,east,3);
        check(halfway>0 && halfway<east,
            "the soldier must turn DURING approach, not at the last instant");
        double cursor=0,maxTickTurn=Math.toRadians(9);
        for(int tick=0;tick<30;tick++){
            double desired=BannerFlowLayout.arrivalFacing(
                0,east,Math.max(0,5.5-tick*.3));
            double nextAngle=BannerFlowLayout.approachHeading(
                cursor,desired,maxTickTurn);
            check(Math.abs(Math.atan2(Math.sin(nextAngle-cursor),
                Math.cos(nextAngle-cursor)))<=maxTickTurn+1e-9,
                "yaw may not snap in a single tick");
            cursor=nextAngle;
        }
        check(Math.abs(cursor-east)<1e-8,
            "heading must converge at the final position");
        check(BannerFlowNudge.stalled(.2,4,3.8),
            "a stranded soldier must trigger a nudge");
        check(!BannerFlowNudge.stalled(2.0,4,5),
            "legitimate detours must not be diagnosed as stuck");
        var up=BannerFlowNudge.around(0,0,0,10,1,Math.PI/2,3);
        var down=BannerFlowNudge.around(0,0,0,10,-1,Math.PI/2,3);
        check(up.x()*down.x()<0,
            "an obstructed soldier must be able to try either side of a tree");
        check(Math.abs(Math.hypot(up.x(),up.z())-3)<1e-8,
            "nudges are small local movements, never teleports");
        System.out.println("BannerFlow drag: 12 formations, frontage, facing and anti-stuck geometry: PASS");
    }
}