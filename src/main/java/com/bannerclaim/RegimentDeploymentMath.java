package com.bannerclaim;

import java.util.ArrayList;
import java.util.List;

/** Pure geometry shared by the commander preview and the deployed formation order.
 * All measurements are in blocks, with the production controller's 1.4 block spacing.
 * No mob, pathfinding, collision or world lookups occur here. */
final class RegimentDeploymentMath {
    static final double SPACING=1.4, REGIMENT_GAP=3.0;
    // Keep an infantry regiment compact but permit a genuine four-rank battle line.
    static final int SHALLOWEST_RANKS=4, DEEPEST_RANKS=20;
    static int minColumns(int soldiers){
        return Math.max(1,(soldiers+DEEPEST_RANKS-1)/DEEPEST_RANKS);
    }
    static int maxColumns(int soldiers){
        return Math.max(1,Math.min(soldiers,(soldiers+SHALLOWEST_RANKS-1)/SHALLOWEST_RANKS));
    }
    static int boundColumns(int soldiers,int requested){
        return Math.max(minColumns(soldiers),Math.min(maxColumns(soldiers),requested));
    }
    static double minTotalWidth(List<Unit> units){
        long front=units.stream().filter(u->frontRank(u.role())).count();
        double width=Math.max(0,front-1)*REGIMENT_GAP;
        // Frontage drag applies to the principal battle line; rear regiments
        // must not consume horizontal frontage as though placed beside infantry.
        for(Unit unit:units)if(frontRank(unit.role()))width+=minColumns(Math.max(1,unit.soldiers()))*SPACING;
        return width;
    }
    static double maxTotalWidth(List<Unit> units){
        long front=units.stream().filter(u->frontRank(u.role())).count();
        double width=Math.max(0,front-1)*REGIMENT_GAP;
        for(Unit unit:units)if(frontRank(unit.role()))width+=maxColumns(Math.max(1,unit.soldiers()))*SPACING;
        return width;
    }
    /** Beyond maximum soldier frontage, drag distance becomes space BETWEEN companies.
     * The first regiment stays anchored at the drag start; the last reaches the
     * additional span. Individual soldier spacing and column limits never change. */
    static double effectiveGap(int regiments,double dragLength,double compactMaxWidth){
        return REGIMENT_GAP+(regiments<=1?0:
            Math.max(0,dragLength-compactMaxWidth)/(regiments-1));
    }
    private RegimentDeploymentMath(){}
    record Unit(int soldiers,RegimentTypes.Role role){
        Unit(int soldiers){this(soldiers,RegimentTypes.Role.INFANTRY);}
    }
    record Placement(double x,double z,int columns,int rows,double facing){}
    private static boolean frontRank(RegimentTypes.Role role){return switch(role){
        case ARCHER,GUNNER,CAVALRY,ARTILLERY,SPECIAL -> false;
        default -> true;
    };}
    private static int preference(RegimentTypes.Role role){return switch(role){
        case PIKE -> 0;case SHIELD -> 1;case INFANTRY -> 2;default -> 3;
    };}
    static List<Placement> layout(List<Unit> units,double ax,double az,double bx,double bz,boolean reverseFacing){
        if(units.isEmpty())return List.of();
        double dx=bx-ax,dz=bz-az,length=Math.hypot(dx,dz);
        if(length<.001)return List.of();
        double acrossX=dx/length,acrossZ=dz/length;
        double facing=Math.atan2(acrossZ,-acrossX)+(reverseFacing?Math.PI:0);
        double forwardX=Math.sin(facing),forwardZ=Math.cos(facing);
        int n=units.size();int[] cols=new int[n],rows=new int[n];double[] widths=new double[n];
        double min=0,max=0;int fronts=0;
        for(Unit unit:units)if(frontRank(unit.role())){
            min+=minColumns(Math.max(1,unit.soldiers()))*SPACING;
            max+=maxColumns(Math.max(1,unit.soldiers()))*SPACING;fronts++;
        }
        // Ranged-only groups still deploy as a sensible single front, not a vertical stack.
        boolean substitute=fronts==0;
        if(substitute){min=0;max=0;fronts=n;
            for(Unit unit:units){min+=minColumns(Math.max(1,unit.soldiers()))*SPACING;
                max+=maxColumns(Math.max(1,unit.soldiers()))*SPACING;}}
        min+=Math.max(0,fronts-1)*REGIMENT_GAP;
        max+=Math.max(0,fronts-1)*REGIMENT_GAP;
        double fraction=max<=min?0:Math.max(0,Math.min(1,(length-min)/(max-min)));
        for(int i=0;i<n;i++){
            int count=Math.max(1,units.get(i).soldiers());
            int low=minColumns(count),high=maxColumns(count);
            cols[i]=low+(int)Math.round(fraction*(high-low));
            rows[i]=(count+cols[i]-1)/cols[i];widths[i]=cols[i]*SPACING;
        }
        // Center around the dragged battle line, keeping the anchor at the left edge.
        List<Integer> line=new ArrayList<>(),ranged=new ArrayList<>(),artillery=new ArrayList<>(),cavalry=new ArrayList<>(),reserve=new ArrayList<>();
        for(int i=0;i<n;i++){
            var role=units.get(i).role();
            if(substitute||frontRank(role))line.add(i);
            else switch(role){
                case ARCHER,GUNNER -> ranged.add(i);
                case ARTILLERY -> artillery.add(i);
                case CAVALRY -> cavalry.add(i);
                default -> reserve.add(i);
            }
        }
        // Pikes guard the outer edges, shields anchor the inner line, infantry fill center.
        line.sort((a,b)->Integer.compare(a,b));
        List<Integer> pikes=new ArrayList<>(),shields=new ArrayList<>(),infantry=new ArrayList<>();
        for(int i:line)switch(units.get(i).role()){
            case PIKE -> pikes.add(i);case SHIELD -> shields.add(i);default -> infantry.add(i);
        }
        List<Integer> arranged=new ArrayList<>(n);
        // Outer pair on each flank; stable original order within the same type.
        int leftP=0,rightP=pikes.size()-1,leftS=0,rightS=shields.size()-1;
        List<Integer> left=new ArrayList<>(),right=new ArrayList<>();
        while(leftP<=rightP){left.add(pikes.get(leftP++));if(leftP<=rightP)right.add(0,pikes.get(rightP--));}
        while(leftS<=rightS){left.add(shields.get(leftS++));if(leftS<=rightS)right.add(0,shields.get(rightS--));}
        arranged.addAll(left);arranged.addAll(infantry);arranged.addAll(right);
        // Columns stop at their cap. Extra drag now spreads the distinct
        // regiments; never stretch intra-regiment ranks to absorb that distance.
        double lineGap=effectiveGap(arranged.size(),length,max);
        double frontlineWidth=0;
        for(int i:arranged)frontlineWidth+=widths[i];
        frontlineWidth+=Math.max(0,arranged.size()-1)*lineGap;
        double originX=ax+acrossX*frontlineWidth*.5,originZ=az+acrossZ*frontlineWidth*.5;
        Placement[] result=new Placement[n];
        double cursor=-frontlineWidth*.5;
        int maxLineRows=0;
        for(int i:arranged){
            double middle=cursor+widths[i]*.5;
            result[i]=new Placement(originX+acrossX*middle-forwardX*(rows[i]*SPACING*.5),
                originZ+acrossZ*middle-forwardZ*(rows[i]*SPACING*.5),cols[i],rows[i],facing);
            cursor+=widths[i]+lineGap;maxLineRows=Math.max(maxLineRows,rows[i]);
        }
        double baseDepth=maxLineRows*SPACING+6;
        placeBack(result,ranged,widths,cols,rows,originX,originZ,acrossX,acrossZ,forwardX,forwardZ,baseDepth,facing,lineGap);
        placeBack(result,artillery,widths,cols,rows,originX,originZ,acrossX,acrossZ,forwardX,forwardZ,baseDepth+19,facing,lineGap);
        placeBack(result,reserve,widths,cols,rows,originX,originZ,acrossX,acrossZ,forwardX,forwardZ,baseDepth+30,facing,lineGap);
        // Cavalry protect and flank the ranged/artillery formation, without blocking firing lanes.
        for(int j=0;j<cavalry.size();j++){
            int i=cavalry.get(j);int side=j%2==0?-1:1;
            double lateral=side*(frontlineWidth*.5+widths[i]*.5+7+(j/2)*(widths[i]+5));
            double back=baseDepth+12;
            result[i]=new Placement(originX+acrossX*lateral-forwardX*back,
                originZ+acrossZ*lateral-forwardZ*back,cols[i],rows[i],facing);
        }
        // Mixed-role selection with just one frontline company has no
        // frontline gap to widen. Keep the first company anchored and spread
        // the rear bodies laterally along the drag without altering their depth.
        if(arranged.size()==1 && n>1 && length>max){
            List<Integer> spreadOrder=new ArrayList<>(n);
            spreadOrder.addAll(arranged);spreadOrder.addAll(ranged);
            spreadOrder.addAll(artillery);spreadOrder.addAll(reserve);
            spreadOrder.addAll(cavalry);
            double extra=length-max;
            for(int j=1;j<spreadOrder.size();j++){
                int i=spreadOrder.get(j);
                Placement p=result[i];
                double shift=extra*j/(spreadOrder.size()-1);
                result[i]=new Placement(p.x()+acrossX*shift,
                    p.z()+acrossZ*shift,p.columns(),p.rows(),p.facing());
            }
        }
        return java.util.Arrays.asList(result);
    }
    private static void placeBack(Placement[] result,List<Integer> members,double[] widths,int[] cols,int[] rows,
            double cx,double cz,double ax,double az,double fx,double fz,double back,double facing,double gap){
        double sum=0;for(int i:members)sum+=widths[i];sum+=Math.max(0,members.size()-1)*gap;
        double at=-sum*.5;
        for(int i:members){double lateral=at+widths[i]*.5;
            result[i]=new Placement(cx+ax*lateral-fx*back,cz+az*lateral-fz*back,cols[i],rows[i],facing);
            at+=widths[i]+gap;
        }
    }
}
