package com.bannerclaim;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.core.BlockPos;
/** Small, clearly visible ring at the starting point of a currently previewed patrol circuit. */
public final class V254PatrolMarker {
  private V254PatrolMarker(){}
  public static void draw(BlockPos start,PoseStack pose,VertexConsumer buffer){
    if(start==null)return;
    float x=start.getX()+.5f,y=start.getY()+.2f,z=start.getZ()+.5f;
    final int steps=12;final float radius=.9f;
    for(int i=0;i<steps;i++){
      double a=i*Math.PI*2/steps,b=(i+1)*Math.PI*2/steps;
      RegimentLabClient.line(pose,buffer,x+(float)Math.cos(a)*radius,y,z+(float)Math.sin(a)*radius,
          x+(float)Math.cos(b)*radius,y,z+(float)Math.sin(b)*radius);
    }
    RegimentLabClient.line(pose,buffer,x-.25f,y,z,x+.25f,y,z);
    RegimentLabClient.line(pose,buffer,x,y,z-.25f,x,y,z+.25f);
  }
}
