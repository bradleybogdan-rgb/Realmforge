package com.bannerclaim;

/** Save-stable, versioned procedural hold decisions. Never change v1 math for an existing ID. */
final class HoldVariationPlan {
    private static final String MARK = "_proc1_", STRUCTURAL = "_proc2_", COMPOSITION = "_proc3_", CLEARANCE = "_proc4_", NAVIGATION = "_proc5_", ACCESS = "_proc6_", LANDINGS = "_proc7_";
    private static int marker(String id){return Math.max(id.lastIndexOf(LANDINGS),Math.max(id.lastIndexOf(ACCESS),Math.max(id.lastIndexOf(NAVIGATION),Math.max(id.lastIndexOf(CLEARANCE),Math.max(id.lastIndexOf(COMPOSITION),Math.max(id.lastIndexOf(MARK),id.lastIndexOf(STRUCTURAL)))))));}
    static boolean landings(String id){return procedural(id)&&id.lastIndexOf(LANDINGS)==marker(id);}
    static boolean accessRepair(String id){return landings(id)||(procedural(id)&&id.lastIndexOf(ACCESS)==marker(id));}
    static boolean navigation(String id){return accessRepair(id)||(procedural(id)&&id.lastIndexOf(NAVIGATION)==marker(id));}
    static boolean clearance(String id){return navigation(id)||(procedural(id)&&id.lastIndexOf(CLEARANCE)==marker(id));}
    static boolean composition(String id){return procedural(id)&&id.lastIndexOf(COMPOSITION)==marker(id);}
    static boolean structural(String id){return clearance(id)||composition(id)||(procedural(id)&&id.lastIndexOf(STRUCTURAL)==marker(id));}
    private HoldVariationPlan() {}
    static String base(String id) {
        int i=marker(id);
        if(i<0 || !id.substring(i+MARK.length()).matches("[0-9a-f]{1,16}")) return id;
        return id.substring(0,i);
    }
    static boolean procedural(String id) { return !base(id).equals(id); }
    static long seed(String id) { return Long.parseUnsignedLong(id.substring(marker(id)+MARK.length()),16); }
    static long mix(long n) {
        n=(n^(n>>>30))*0xbf58476d1ce4e5b9L;
        n=(n^(n>>>27))*0x94d049bb133111ebL;
        return n^(n>>>31);
    }
    /** V2 catalog uses culture-specific aliases to the exact authored Riverstone assets.
     * Old keep72 IDs still load against their original bytes and V1 algorithm. */
    static String culturalBase(String culture,int tier){
        return "bannerclaim_"+culture+"_riverstone_tier"+tier+"_"+switch(tier){
            case 1->"outpost";case 2->"fort";case 3->"keep";default->"castle";};
    }
    static boolean riverstoneAlias(String id){return base(id).contains("_riverstone_tier");}
    static String resourceBase(String id){
        String b=base(id);
        int i=b.indexOf("_riverstone_tier");
        return i<0?b:"bannerclaim"+b.substring(i);
    }
    /** Previously chosen same-tier designs, even legacy or staged, stay pinned. */
    static String select(String requestedBase,String current,String dimension,int x,int z) {
        if(requestedBase.equals(base(current))) return current;
        long loc=((long)x<<32) ^ (z&0xffffffffL);
        long seed=mix(loc ^ mix(dimension.hashCode()) ^ mix(requestedBase.hashCode()));
        return requestedBase+(riverstoneAlias(requestedBase)&&requestedBase.contains("_tier3_")?LANDINGS:riverstoneAlias(requestedBase)?ACCESS:MARK)+Long.toUnsignedString(seed,16);
    }
    static int rotation(long seed,int w,int d,int cx,int cz) {
        // Do not displace an off-center claim core or change the footprint.
        return w==d && cx==w/2 && cz==d/2 && (w&1)==1 ? (int)(mix(seed+1)&3) : 0;
    }
    static int x(int x,int z,int w,int r) {
        return switch(r){case 1->w-1-z;case 2->w-1-x;case 3->z;default->x;};
    }
    static int z(int x,int z,int d,int r) {
        return switch(r){case 1->x;case 2->d-1-z;case 3->d-1-x;default->z;};
    }
    /** Repeated architectural cadence within each quadrant, with seeded spacing/height. */
    static int crest(long seed,int x,int z,int w,int d) {
        int sector=(x>=w/2?1:0)+(z>=d/2?2:0);
        long local=mix(seed+0x9e3779b97f4a7c15L*(sector+1));
        int spacing=4+(int)(local&3);
        int phase=(int)((local>>>8)&7);
        int mode=(int)((local>>>12)&3);
        if(Math.floorMod(x+z+phase,spacing)!=0)return 0;
        return mode==0?1:mode==1?2:mode==2?3:1+(int)(mix(local+x*31L+z)&1);
    }
    /** Long facade bands, rather than independently randomized masonry blocks. */
    static boolean trim(long seed,int x,int y,int z) {
        int band=5+(int)(mix(seed+3)&3);
        int phase=(int)(mix(seed+5)&3);
        return Math.floorMod(y+phase,band)==0
            && Math.floorMod(x+z+(int)(mix(seed+7)&7),4)<3;
    }
}
