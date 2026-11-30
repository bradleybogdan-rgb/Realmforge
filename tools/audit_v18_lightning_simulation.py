#!/usr/bin/env python3
"""Compile and simulate the recovered V18 trunk method against small API stubs."""
from pathlib import Path
import subprocess
import tempfile

SOURCE_PATH = Path("src/main/java/com/bannerclaim/ascendancy/dragonborn/DragonBreathLightningV16.java")

def extract_block(source: str, signature: str) -> str:
    start = source.find(signature)
    if start < 0:
        raise AssertionError(f"missing signature: {signature}")
    brace = source.find("{", start)
    if brace < 0:
        raise AssertionError(f"missing block: {signature}")
    depth = 0
    for pos in range(brace, len(source)):
        if source[pos] == "{":
            depth += 1
        elif source[pos] == "}":
            depth -= 1
            if depth == 0:
                return source[start:pos + 1]
    raise AssertionError(f"unbalanced block: {signature}")

STUBS = r'''import java.util.*;
class Vec3 {
  final double x,y,z;
  Vec3(double x,double y,double z){this.x=x;this.y=y;this.z=z;}
  Vec3 add(Vec3 v){return new Vec3(x+v.x,y+v.y,z+v.z);}
  Vec3 scale(double s){return new Vec3(x*s,y*s,z*s);}
  Vec3 subtract(Vec3 v){return new Vec3(x-v.x,y-v.y,z-v.z);}
  Vec3 cross(Vec3 v){return new Vec3(y*v.z-z*v.y,z*v.x-x*v.z,x*v.y-y*v.x);}
  Vec3 normalize(){double l=Math.sqrt(lengthSqr());return l==0?new Vec3(0,0,0):scale(1/l);}
  double lengthSqr(){return x*x+y*y+z*z;}
}
class ClientLevel {long tick; long getGameTime(){return tick;}}
class TextureAtlasSprite {final int id; TextureAtlasSprite(int id){this.id=id;}}
interface SpriteSet {TextureAtlasSprite get(int a,int b);}
class SimpleSpriteSet implements SpriteSet {public TextureAtlasSprite get(int a,int b){return new TextureAtlasSprite(a);}}
class CompanionBreath {static Vec3 crosswind(Vec3 aim){Vec3 side=aim.cross(new Vec3(0,1,0)).normalize();return side.lengthSqr()<.01?new Vec3(1,0,0):side;}}
class Minecraft {static final Engine engine=new Engine(); static final Minecraft INSTANCE=new Minecraft(); Engine particleEngine=engine; static Minecraft getInstance(){return INSTANCE;}}
class Engine {final List<TrunkSparkV18> particles=new ArrayList<>(); void add(TrunkSparkV18 p){particles.add(p);}}
class TrunkSparkV18 {final Vec3 pos;final TextureAtlasSprite sprite;final float size; TrunkSparkV18(ClientLevel l,Vec3 p,TextureAtlasSprite s,float size,float alpha,float r,float g,float b){pos=p;sprite=s;this.size=size;}}
'''
TEST = r''' private static int checks;
 private static void check(boolean b,String s){checks++;if(!b)throw new AssertionError(s);}
 private static int steps(Vec3 a,Vec3 b){return Math.min(112,Math.max(1,(int)Math.ceil(Math.sqrt(b.subtract(a).lengthSqr())/.52)));}
 private static void run(Vec3 a,Vec3 b,int expectedSteps,String label){
   Minecraft.engine.particles.clear();ClientLevel l=new ClientLevel();l.tick=37;
   pulseVisibleTrunk(l,a,b,new SimpleSpriteSet(),.7f,11);
   List<TrunkSparkV18> ps=Minecraft.engine.particles;int n=steps(a,b);int halo=0,white=0;
   for(TrunkSparkV18 p:ps){if(p.sprite.id==20)halo++;if(p.sprite.id==19)white++;}
   int expected=n+1+n/2+1;
   check(n==expectedSteps,label+" segment count");check(ps.size()==expected,label+" total particle count");
   check(halo==n/2+1,label+" halo count");check(white==n+1,label+" white count");
   check(ps.get(0).pos.subtract(a).lengthSqr()<1e-12,label+" mouth endpoint");
   check(ps.get(ps.size()-1).pos.subtract(b).lengthSqr()<1e-10,label+" hit endpoint");
   Vec3 axis=b.subtract(a).normalize();
   for(TrunkSparkV18 p:ps){
     check(Double.isFinite(p.pos.x)&&Double.isFinite(p.pos.y)&&Double.isFinite(p.pos.z),label+" finite position");
     Vec3 offset=p.pos.subtract(a);double along=offset.x*axis.x+offset.y*axis.y+offset.z*axis.z;
     Vec3 lateral=offset.subtract(axis.scale(along));
     check(lateral.lengthSqr()<=.31*.31+1e-10,label+" bounded lateral jitter");
   }
   List<Vec3> snapshot=new ArrayList<>();for(TrunkSparkV18 p:ps)snapshot.add(p.pos);
   Minecraft.engine.particles.clear();pulseVisibleTrunk(l,a,b,new SimpleSpriteSet(),.7f,11);
   List<TrunkSparkV18> again=Minecraft.engine.particles;
   check(again.size()==snapshot.size(),label+" deterministic count");
   for(int i=0;i<again.size();i++)check(again.get(i).pos.subtract(snapshot.get(i)).lengthSqr()<1e-12,label+" deterministic geometry");
 }
 public static void main(String[]args){
  Minecraft.engine.particles.clear();pulseVisibleTrunk(new ClientLevel(),new Vec3(0,0,0),new Vec3(.19,0,0),new SimpleSpriteSet(),.5f,1);check(Minecraft.engine.particles.isEmpty(),"short path suppressed");
  run(new Vec3(0,0,0),new Vec3(.2,0,0),1,"minimum");
  run(new Vec3(0,0,0),new Vec3(48,0,0),93,"48-block reach");
  run(new Vec3(0,0,0),new Vec3(200,0,0),112,"hard segment cap");
  run(new Vec3(0,0,0),new Vec3(0,48,0),93,"vertical basis fallback");
  run(new Vec3(0,0,0),new Vec3(.05,48,0),93,"near-vertical fallback");
  run(new Vec3(0,0,0),new Vec3(24,24,24),80,"diagonal basis");
  // Deterministic randomized endpoint sweep: direction, length and translated origins.
  Random rng=new Random(0x5631384c49474854L);
  for(int i=0;i<2000;i++){
    double u=rng.nextDouble()*2-1,phi=rng.nextDouble()*Math.PI*2;
    double radial=Math.sqrt(Math.max(0,1-u*u));
    Vec3 dir=new Vec3(radial*Math.cos(phi),u,radial*Math.sin(phi));
    double length=.201+rng.nextDouble()*250;
    Vec3 start=new Vec3(rng.nextDouble()*1000-500,rng.nextDouble()*500-250,rng.nextDouble()*1000-500);
    Vec3 end=start.add(dir.scale(length));
    run(start,end,steps(start,end),"fuzz-"+i);
  }
  System.out.println("V18 fallback simulation passed: "+checks+" assertions; six path cases + 2,000 random endpoints");
 }
'''

def main() -> int:
    source = SOURCE_PATH.read_text(encoding="utf-8")
    method = extract_block(source, "private static void pulseVisibleTrunk")
    with tempfile.TemporaryDirectory(prefix="realmforge-v18-compile-") as tmp:
        tmp = Path(tmp)
        java = tmp / "V18Harness.java"
        java.write_text(STUBS + "\npublic final class V18Harness {\n static final int ATLAS_LAST=22;\n" + method + "\n" + TEST + "}\n", encoding="utf-8")
        subprocess.run(["javac", "--release", "21", "-d", str(tmp), str(java)], check=True)
        subprocess.run(["java", "-cp", str(tmp), "V18Harness"], check=True)
    return 0

if __name__ == "__main__":
    raise SystemExit(main())
