import javax.tools.*;
import com.sun.source.util.JavacTask;
import java.io.*;
import java.util.*;
/** Syntax-only Java 21 parse without requiring NeoForge dependencies. */
public final class ParseJavaSyntax {
    public static void main(String[] paths) throws Exception {
        var compiler=ToolProvider.getSystemJavaCompiler();
        var diagnostics=new DiagnosticCollector<JavaFileObject>();
        try (var manager=compiler.getStandardFileManager(diagnostics,Locale.ROOT,null)) {
            var files=manager.getJavaFileObjectsFromStrings(Arrays.asList(paths));
            var task=(JavacTask)compiler.getTask(null,manager,diagnostics,List.of("-proc:none","--release","21"),null,files);
            int total=0;
            for(var tree:task.parse())total++;
            boolean failed=false;
            for(var d:diagnostics.getDiagnostics())if(d.getKind()==Diagnostic.Kind.ERROR){
                failed=true;System.err.println(d);
            }
            if(failed)System.exit(1);
            System.out.println("PASS: parsed "+total+" Java files without syntax errors (not a mod compilation).");
        }
    }
}
