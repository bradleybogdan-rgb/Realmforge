package com.bannerclaim;

/**
 * Immutable formation geometry for the single-brain BannerFlow controller.
 * All selected formation TYPES retain their original slot arrangement.
 * Right-drag changes the requested frontage and final heading, never forces
 * a rectangle, column, or different combat stance onto the regiment.
 */
final class BannerFlowLayout {
    record Offset(double side,double depth,double pathBehind) {}
    private final Offset[] positions;
    final String formation;
    final int columns,rows;
    final double minDepth,maxDepth;
    private BannerFlowLayout(String formation,int columns,int rows,Offset[] positions,
                             double minDepth,double maxDepth){
        this.formation=formation;this.columns=columns;this.rows=rows;
        this.positions=positions;this.minDepth=minDepth;this.maxDepth=maxDepth;
    }
    static BannerFlowLayout build(String formation,int columns,int soldiers){
        int width=Math.max(1,columns),count=Math.max(1,soldiers);
        int rows=(count+width-1)/width;
        double[][] geometry=new double[count][2];
        double min=Double.POSITIVE_INFINITY,max=Double.NEGATIVE_INFINITY;
        for(int i=0;i<count;i++){
            double[] p=RegimentFormationGeometry.slotOffset(
                formation,i,i/width,width,rows,count);
            geometry[i][0]=p[0];geometry[i][1]=p[1];
            min=Math.min(min,p[1]);max=Math.max(max,p[1]);
        }
        Offset[] offsets=new Offset[count];
        for(int i=0;i<count;i++)
            offsets[i]=new Offset(geometry[i][0],geometry[i][1],
                Math.max(.5,geometry[i][1]-min+.5));
        return new BannerFlowLayout(formation,width,rows,offsets,min,max);
    }
    int size(){return positions.length;}
    Offset at(int index){return positions[Math.min(Math.max(0,index),positions.length-1)];}
    static BannerFlowSlots.Target atHeading(
            double centerX,double centerZ,double heading,double across,double depth){
        double forwardX=Math.sin(heading),forwardZ=Math.cos(heading);
        return new BannerFlowSlots.Target(
            centerX+across*forwardZ-depth*forwardX,
            centerZ-across*forwardX-depth*forwardZ);
    }
    /** Blend travel-facing into final order-facing over the last few blocks.
     * Positions stay FIXED; only the appearance changes, so the drag-slot
     * fix cannot be undone by moving the target during the turn. */
    static double arrivalFacing(double travel,double finalHeading,double distanceToSlot){
        double amount=Math.max(0,Math.min(1,(5.5-distanceToSlot)/4.7));
        amount=amount*amount*(3-2*amount);
        double difference=Math.atan2(Math.sin(finalHeading-travel),
            Math.cos(finalHeading-travel));
        return travel+difference*amount;
    }
    static double approachHeading(double from,double to,double maxRadians){
        double delta=Math.atan2(Math.sin(to-from),Math.cos(to-from));
        double step=Math.max(-maxRadians,Math.min(maxRadians,delta));
        return from+step;
    }
}
