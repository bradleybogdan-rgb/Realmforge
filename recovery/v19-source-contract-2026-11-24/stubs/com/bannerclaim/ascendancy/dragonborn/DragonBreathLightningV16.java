package com.bannerclaim.ascendancy.dragonborn;
import java.util.*;
import net.minecraft.world.phys.Vec3;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
public final class DragonBreathLightningV16 {
 public static final List<Vec3[]> arcs=new ArrayList<>();
 public static final List<Float> widths=new ArrayList<>();
 public static void ribbon(VertexConsumer s,Vec3 c,Vec3 a,Vec3 b,float w,TextureAtlasSprite t,float r,float g,float blue,float alpha){arcs.add(new Vec3[]{a,b});widths.add(w);}
 public static void solidRibbon(VertexConsumer s,Vec3 c,Vec3 a,Vec3 b,float w,TextureAtlasSprite t,float r,float g,float blue,float alpha){arcs.add(new Vec3[]{a,b});widths.add(w);}
}
