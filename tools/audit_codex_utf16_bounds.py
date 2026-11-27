#!/usr/bin/env python3
"""Compile and execute the boundedText method extracted from Codex source."""
from pathlib import Path
import subprocess, tempfile
ROOT=Path(__file__).resolve().parents[1]
NETWORK=ROOT/"src/main/java/com/bannerclaim/ascendancy/dragonborn/DragonCodexNetwork.java"

def extract_method(src):
    marker="private static String boundedText(String value, int max)"
    start=src.index(marker)
    opening=src.index("{",start)
    depth=0
    for i in range(opening,len(src)):
        if src[i]=="{": depth+=1
        elif src[i]=="}":
            depth-=1
            if depth==0: return src[start:i+1]
    raise AssertionError("boundedText method body not balanced")

def main():
    method=extract_method(NETWORK.read_text(encoding="utf-8"))
    java=f'''import java.util.Random;
public final class CodexUtf16BoundsAudit {{
{method}
    private static int assertions=0;
    private static String oracle(String input,int cap) {{
        if(input==null||cap<=0)return "";
        StringBuilder out=new StringBuilder();
        int remaining=cap;
        for(int i=0;i<input.length();) {{
            char current=input.charAt(i);
            if(Character.isHighSurrogate(current)) {{
                if(i+1>=input.length()||!Character.isLowSurrogate(input.charAt(i+1)))break;
            }} else if(Character.isLowSurrogate(current)) break;
            int cp=input.codePointAt(i); int units=Character.charCount(cp);
            if(units>remaining)break;
            out.appendCodePoint(cp); remaining-=units; i+=units;
        }}
        return out.toString();
    }}
    private static void check(String input,int cap,String expected,String label) {{
        String actual=boundedText(input,cap);
        assertions++;
        if(!expected.equals(actual)) throw new AssertionError(label+" expected "+expected.length()+" units, got "+actual.length());
        assertions++;
        if(cap>=0 && actual.length()>cap) throw new AssertionError(label+" exceeded UTF-16 cap "+cap+" with "+actual.length());
        assertions++;
        if(cap>=0 && actual.codePointCount(0,actual.length())>cap) throw new AssertionError(label+" exceeded codepoint cap");
        assertions++;
        for(int i=0;i<actual.length();i++) {{
            char c=actual.charAt(i);
            if(Character.isHighSurrogate(c)) {{ if(i+1>=actual.length()||!Character.isLowSurrogate(actual.charAt(i+1)) ) throw new AssertionError(label+" split high surrogate"); i++; }}
            else if(Character.isLowSurrogate(c)) throw new AssertionError(label+" orphan low surrogate");
        }}
    }}
    private static int randomCodePoint(Random r) {{
        int cp;
        do {{ cp=r.nextInt(0x110000); }} while(cp>=0xD800&&cp<=0xDFFF);
        return cp;
    }}
    private static int randomCodeUnit(Random r) {{ return r.nextInt(0x10000); }}
    public static void main(String[] args) {{
        check(null,64,"","null");
        check("abc",3,"abc","exact BMP cap");
        check("abcdef",3,"abc","ASCII truncation");
        check("😀".repeat(64),64,"😀".repeat(32),"supplementary cap");
        check("😀".repeat(32),64,"😀".repeat(32),"supplementary exact units");
        check("a".repeat(63)+"😀",64,"a".repeat(63),"pair doesn't split at final unit");
        check("a".repeat(62)+"😀",64,"a".repeat(62)+"😀","pair fits exact units");
        check("a😀b".repeat(32),64,"a😀b".repeat(16),"mixed cap");
        check("😀".repeat(256),256,"😀".repeat(128),"prophecy cap");
        check("😀".repeat(255),256,"😀".repeat(128),"prophecy odd pair boundary");
        check("x😀y",0,"","zero cap");
        check("x😀y",-1,"","negative cap");
        check("x😀y",1,"x","single UTF-16 unit cap");
        check("x😀y",2,"x","two-unit cap");
        check("x😀y",3,"x😀","three-unit cap");
        check("x😀y",4,"x😀y","four-unit cap");
        check(String.valueOf((char)0xD800)+"abc",64,"","orphan high surrogate at start");
        check("abc"+String.valueOf((char)0xD800),64,"abc","orphan high surrogate at end");
        check("abc"+String.valueOf((char)0xDC00)+"def",64,"abc","orphan low surrogate");
        check("a"+String.valueOf((char)0xD800)+"b",64,"a","high surrogate before BMP");
        check("a"+String.valueOf((char)0xDC00)+"b",64,"a","low surrogate before BMP");
        check("a"+new String(Character.toChars(0x1F600))+"b",64,"a"+new String(Character.toChars(0x1F600))+"b","valid supplementary pair");
        Random r=new Random(0xC0DE_2026L);
        for(int n=0;n<25000;n++) {{
            int length=r.nextInt(700);
            StringBuilder input=new StringBuilder();
            for(int i=0;i<length;i++) input.appendCodePoint(randomCodePoint(r));
            int cap=r.nextInt(257);
            if((n%97)==0) cap=-1;
            String value=input.toString();
            check(value,cap,oracle(value,cap),"fuzz-"+n);
        }}
        Random raw=new Random(0xBADC0DE2026L);
        for(int n=0;n<25000;n++) {{
            int length=raw.nextInt(700);
            StringBuilder input=new StringBuilder(length);
            for(int i=0;i<length;i++) input.append((char)randomCodeUnit(raw));
            int cap=raw.nextInt(257);
            if((n%97)==0) cap=-1;
            String value=input.toString();
            check(value,cap,oracle(value,cap),"raw-utf16-"+n);
        }}
        System.out.println("PASS "+assertions+" assertions; extracted boundedText method compiled with Java 21; 25,000 valid-Unicode + 25,000 raw-UTF16 fuzz cases");
    }}
}}'''
    with tempfile.TemporaryDirectory(prefix="codex-utf16-") as td:
        p=Path(td)/"CodexUtf16BoundsAudit.java"
        p.write_text(java,encoding="utf-8")
        subprocess.run(["javac","--release","21",str(p)],check=True)
        subprocess.run(["java","-cp",td,"CodexUtf16BoundsAudit"],check=True)
if __name__=="__main__": main()
