package com.bannerclaim;
final class NpcSiegeStagesAudit {
    static void require(boolean value,String message){if(!value)throw new AssertionError(message);}
    public static void main(String[] args){
        for(int size:new int[]{3,5,6,9,12,16,20}){
            int[] previous=null;
            for(int i=0;i<size;i++){
                int[] pos=NpcSiegeStages.chunk(size,100,200,i);
                if(i==0)require(pos[0]==100-size/2+(size%2==0?1:0) && pos[1]==200-size/2,"start " +size);
                if(previous!=null)require(Math.abs(pos[0]-previous[0])+Math.abs(pos[1]-previous[1])==1,"adjacency " + size+" stage "+i);
                previous=pos;
            }
            require(previous[0]==100&&previous[1]==200,"final stage reaches core " +size);
            require(NpcSiegeStages.stage(size,size*100-1)==size-1,"final active stage "+size);
        }
        require(NpcSiegeStages.virtualMeter(120,true)==60,"fortified inverse meter");
        require(NpcSiegeStages.physicalMeter(60,true)==120,"fortified physical meter");
        System.out.println("NPC siege stage audit passed: 3/5/6/9/12/16/20-wide connected paths, core finish, fortified progress conversion");
    }
}
