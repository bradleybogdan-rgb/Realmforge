package net.minecraft.server.level;
import net.minecraft.sounds.SoundSource;
public class ServerLevel {
 public int played;
 public void playSound(Object p,double x,double y,double z,Object sound,SoundSource source,float volume,float pitch){played++;}
}
