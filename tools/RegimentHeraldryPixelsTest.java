package com.bannerclaim;
public final class RegimentHeraldryPixelsTest {
    static void eq(int actual,int expected,String msg){
        if(actual!=expected)throw new AssertionError(msg+" expected "+Integer.toHexString(expected)+
            " got "+Integer.toHexString(actual));
    }
    public static void main(String[] args){
        eq(RegimentHeraldryPixels.overlay(0,0xB02E26,255),0xFFB02E26,
            "opaque field retains requested red/orange dye");
        eq(RegimentHeraldryPixels.overlay(0xFFB02E26,0xFED83D,0),0xFFB02E26,
            "transparent crest cannot bleach background");
        eq(RegimentHeraldryPixels.overlay(0xFF0000FF,0xFF0000,128),0xFF80007F,
            "semialpha detail blends two real dye values");
        eq(RegimentHeraldryPixels.nativeAbgr(0xFFB02E26),0xFF262EB0,
            "NativeImage channel order is ABGR not ARGB");
        eq(RegimentHeraldryPixels.nativeAbgr(0xFF262EB0),0xFFB02E26,
            "native channel conversion is reversible");
        System.out.println("Royal banner color compositing tests passed");
    }
}
