package net.minecraft.client.particle;
import net.minecraft.client.multiplayer.ClientLevel; import net.minecraft.client.renderer.texture.TextureAtlasSprite;
public abstract class TextureSheetParticle extends Particle {
    protected TextureSheetParticle(ClientLevel level,double x,double y,double z){this.x=x;this.y=y;this.z=z;}
    protected void setSprite(TextureAtlasSprite sprite){} protected int getLightColor(float partial){return 0;}
    public abstract ParticleRenderType getRenderType();
}
