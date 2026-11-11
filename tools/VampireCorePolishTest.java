import com.bannerclaim.ascendancy.ability.VampireCorePolishRules;

/** Run without Minecraft: javac -d out VampireCorePolishRules.java tools/VampireCorePolishTest.java && java -cp out VampireCorePolishTest */
public final class VampireCorePolishTest {
    private static int checked;
    private static void require(boolean ok,String label){checked++;if(!ok)throw new AssertionError(label);}
    public static void main(String[] args){
        require(!VampireCorePolishRules.isWounded(20,20),"healthy enemy ignored");
        require(!VampireCorePolishRules.isWounded(18,20),"90 percent is not wounded enough");
        require(VampireCorePolishRules.isWounded(17.9f,20),"genuine wounded enemy revealed");
        require(!VampireCorePolishRules.isWounded(-1,20),"dead enemy ignored");
        require(!VampireCorePolishRules.isWounded(1,0),"invalid health ignored");
        require(!VampireCorePolishRules.isWounded(Float.NaN,20),"invalid health rejected");
        require(VampireCorePolishRules.guardedDamage(10,true)==6f,"braced reduction");
        require(VampireCorePolishRules.guardedDamage(10,false)==10f,"unbraced unchanged");
        require(VampireCorePolishRules.guardedDamage(0,true)==0,"no negative damage");
        System.out.println("Vampire core polish: "+checked+" assertions passed");
    }
}
