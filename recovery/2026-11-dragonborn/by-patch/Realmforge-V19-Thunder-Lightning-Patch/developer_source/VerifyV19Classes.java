import java.nio.file.*;
import jdk.internal.org.objectweb.asm.*;
import jdk.internal.org.objectweb.asm.util.CheckClassAdapter;
public class VerifyV19Classes {
 public static void main(String[] args)throws Exception {
  for(String s:args){byte[] data=Files.readAllBytes(Paths.get(s));
   ClassReader reader=new ClassReader(data);ClassWriter writer=new ClassWriter(0);
   reader.accept(new CheckClassAdapter(writer,false),ClassReader.EXPAND_FRAMES);
   byte[] out=writer.toByteArray(); if(out.length<128)throw new IllegalStateException("empty class: "+s);
   System.out.println("OK "+reader.getClassName()+"  "+data.length+" bytes");
  }
 }
}
