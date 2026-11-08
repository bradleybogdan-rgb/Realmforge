package com.bannerclaim;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/** Regiment Lab + deployed-company formation kernel. Stable original slot indices are
 * never globally renumbered when a soldier dies or a chunk unloads. */
final class RegimentFormationKernel {
    private RegimentFormationKernel(){}
    static int columns(int originalCount){return Math.max(1,(int)Math.ceil(Math.sqrt(originalCount*1.3)));}
    static int rows(int originalCount,int columns){return (originalCount+columns-1)/columns;}
    static double[] slotOffset(String formation,int index,int effectiveRow,int columns,int rows,int originalCount){
        return RegimentFormationGeometry.slotOffset(formation,index,effectiveRow,columns,rows,originalCount);
    }
    static Bounds bounds(String formation,int columns,int rows,int originalCount){
        var bounds=RegimentFormationGeometry.bounds(formation,columns,rows,originalCount);
        return new Bounds(bounds.minAcross(),bounds.maxAcross(),bounds.minDepth(),bounds.maxDepth());
    }
    record Bounds(double minAcross,double maxAcross,double minDepth,double maxDepth){}
    /** Physical slot correction budget used by the Lab and production controller.
     * No hidden speed increase during a wheel; the shared turn solver uses the
     * same sprint cap. */
    static double runningStep(double distance,double routeLag,boolean turning,double sprintLimit){
        double running=.27+Math.min(sprintLimit-.27,
            Math.max(0,distance-1.25)*.045+Math.min(.10,routeLag*.012));
        if(turning && distance>1.0)
            running=Math.max(running,Math.min(sprintLimit,.27+(distance-1.0)*.28));
        return Math.min(distance,Math.max(0,running));
    }
    /** Lab's exact collision-resolved slot locomotion, generalized for any ground Mob. */
    static boolean moveWithTerrainStep(ServerLevel level,Mob mob,double dx,double dz,int groundAhead){
        double nx=mob.getX()+dx,nz=mob.getZ()+dz;
        if(!level.hasChunkAt(BlockPos.containing(nx,mob.getY(),nz)))return false;
        double oldX=mob.getX(),oldY=mob.getY(),oldZ=mob.getZ();
        double drop=Math.max(0,mob.getY()-groundAhead);
        double downward=Math.min(1.10,Math.max(.22,.22+drop*.28));
        double rise=groundAhead-mob.getY(),vertical=-downward;
        boolean swimming=mob.isInWaterOrBubble();
        // Real infantry may climb a one-block ledge, but never perform a
        // 2-3 block "assisted step" in a single movement call. The old
        // special-case used a raised AABB to silently lift a soldier onto a
        // battlement whenever nearby stairs existed, bypassing the physical
        // path followed by the rest of its company. Large creatures retain
        // their own documented locomotion adapter.
        if(!swimming && rise>1.1 && mob.getBbWidth()<=1.6
            && mob.getBbHeight()<=3.2)return false;
        if(swimming){
            // Water travel needs buoyancy: a compulsory downwards movement used
            // to drag the entire front rank under the shore block.
            vertical=Math.min(.42,Math.max(-.08,rise*.48));
        }
        if(rise>.15 && rise<=1.1 && (swimming || mob.onGround() ||
            Math.abs(mob.getY()-RegimentGroundHeight.near(level,
                (int)Math.floor(mob.getX()),(int)Math.floor(mob.getZ()),mob.getY()))<.16)){
            // A shallow .4-block rise alongside horizontal motion cannot scale
            // a full Minecraft block. The ordinary Mob step height is ~.6.
            // Only perform a full safe step when the ENTIRE raised bounding box
            // and its horizontal destination are clear. Blocks remain solid.
            double step=swimming?Math.min(1.1,Math.max(.20,rise+.04)):
                rise>.70?rise+.04:Math.min(.65,Math.max(.12,rise*.40));
            var raised=mob.getBoundingBox().move(0,step,0);
            // noCollision(Entity,AABB) may reject fellow soldiers' entity
            // hitboxes even though formation movement deliberately permits
            // allied overlap. Check BLOCK collision only; Entity.move still
            // resolves ordinary solid blocks and Minecraft world boundaries.
            if(!level.getBlockCollisions(mob,raised).iterator().hasNext()
                && !level.getBlockCollisions(mob,raised.move(dx,0,dz)).iterator().hasNext())
                vertical=step;
            else if(swimming && !level.getBlockCollisions(mob,raised).iterator().hasNext()){
                // If the bank side is still blocking horizontal travel, climb
                // vertically inside the water before moving forward next tick.
                // Never phase through the bank or its overhang.
                mob.move(MoverType.SELF,new Vec3(0,Math.min(step,.42),0));
                return Math.abs(mob.getY()-oldY)>.002;
            }
        }
        mob.move(MoverType.SELF,new Vec3(dx,vertical,dz));
        return Math.hypot(mob.getX()-oldX,mob.getZ()-oldZ)>.002 || Math.abs(mob.getY()-oldY)>.002;
    }
}
