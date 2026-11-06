package com.bannerclaim;

import java.util.Collection;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

/**
 * A single, allocation-light tactical decision core used by Regiment Lab and
 * by real, deployed HYW companies. The caller provides hostile-authority:
 * Lab scenarios provide their opposing roster; deployed companies never
 * invent targets and only use targets authorized by the mob's native AI.
 *
 * This controller decides WHETHER a soldier should stay in ranks, engage a
 * physical contact, or yield to native pursuit. Attacks, damage, abilities,
 * diplomacy, morale and formation locomotion remain with their owning systems.
 */
final class RegimentTacticalController {
    private RegimentTacticalController() {}
    enum Posture { FORMATION, CONTACT, NATIVE_PURSUIT }
    /** Shared regiment-level directional threat rule. 0 front, 1 flank, 2 rear.
     * Geometric pressure alone does not declare a target hostile. */
    static int flankPressure(double fx,double fz,double dx,double dz){
        double length=Math.hypot(dx,dz);
        if(length<.0001)return 0;
        double frontDot=(fx*dx+fz*dz)/length;
        return frontDot<-.40?2:frontDot<.55?1:0;
    }
    /** Frame-owned scratch result: consume immediately, never retain across
     * soldier evaluations. Avoid one heap allocation per soldier per tick. */
    static final class Decision {
        private LivingEntity target;
        private Posture posture=Posture.FORMATION;
        private boolean refreshNavigation;
        LivingEntity target(){return target;}
        Posture posture(){return posture;}
        boolean refreshNavigation(){return refreshNavigation;}
        boolean inCombat(){return posture!=Posture.FORMATION;}
        private Decision set(LivingEntity entity,Posture newPosture,boolean refresh){
            target=entity;posture=newPosture;refreshNavigation=refresh;return this;
        }
    }
    static final class Frame {
        private final RegimentMeleeContacts.Index<Mob> permittedOpponents;
        private final boolean nativeAuthority;
        private final int tick;
        private final Decision scratch=new Decision();
        private final java.util.Map<java.util.UUID,Integer> targetCommitments=new java.util.HashMap<>();
        int decisions,contacts,pursuits,formation,refreshes,distributedAssignments,frontContacts,flankContacts,rearContacts;
        private double threatX,threatZ;
        private int threatCount;
        private Frame(RegimentMeleeContacts.Index<Mob> opponents,boolean nativeAuthority,int tick){
            this.permittedOpponents=opponents;this.nativeAuthority=nativeAuthority;this.tick=tick;
        }
        /** Scenario-targeted lab soldiers: only nearby authorized enemies. */
        static Frame lab(Collection<? extends Mob> enemies,int tick){
            return new Frame(new RegimentMeleeContacts.Index<Mob>(enemies),false,tick);
        }
        /** Production: native HYW diplomacy/AI remains the sole target authority. */
        static Frame deployed(int tick){return new Frame(null,true,tick);}
        Decision decide(Mob soldier,Mob preferred,int slot){
            decisions++;
            LivingEntity target=nativeAuthority?soldier.getTarget():
                permittedOpponents.nearestBalanced(soldier,RegimentMeleeContacts.CONTACT_RADIUS,preferred,targetCommitments);
            if(target==null || !target.isAlive() || target==soldier || target.level()!=soldier.level()){
                formation++;
                return scratch.set(null,Posture.FORMATION,false);
            }
            boolean contact=RegimentMeleeContacts.inNativeContact(soldier,target);
            // Lab restricts candidates to local contact; native AI may pursue its
            // already authorized opponent from farther away, just as before.
            Posture posture=contact?Posture.CONTACT:
                nativeAuthority?Posture.NATIVE_PURSUIT:Posture.FORMATION;
            if(posture==Posture.FORMATION){formation++;return scratch.set(null,posture,false);}
            if(contact){
                contacts++;
                // Contact orientation uses soldier facing, independent of the
                // regiment-facing aggregate pressure calculation.
                double yaw=Math.toRadians(soldier.getYRot());
                int face=flankPressure(-Math.sin(yaw),Math.cos(yaw),
                    target.getX()-soldier.getX(),target.getZ()-soldier.getZ());
                if(face==0)frontContacts++;else if(face==1)flankContacts++;else rearContacts++;
                if(!nativeAuthority)distributedAssignments++;
            }else pursuits++;
            threatX+=target.getX();threatZ+=target.getZ();threatCount++;
            boolean refresh=RegimentMeleeContacts.refreshNavigation(tick,slot);
            if(refresh)refreshes++;
            return scratch.set(target,posture,refresh);
        }
        int threatPressure(double fx,double fz,double centerX,double centerZ){
            if(threatCount==0)return 0;
            return flankPressure(fx,fz,threatX/threatCount-centerX,threatZ/threatCount-centerZ);
        }
        boolean hostileBodiesNear(Collection<? extends Mob> soldiers,double radius){
            return permittedOpponents!=null && permittedOpponents.anyNear(soldiers,radius);
        }
    }
}
