package com.bannerclaim;

public final class HoldingCatalogueReadinessAudit {
    private static int checks;
    private static void check(boolean ok,String label){checks++;if(!ok)throw new AssertionError(label);}
    private static void failsRead(String label){
        try{HoldingCatalogue.read(null);}catch(Exception expected){check(true,label);return;}
        throw new AssertionError("Expected disabled RFH1 read");
    }
    public static void main(String[] args){
        check(HoldingCatalogue.metadataCount()==HoldingCatalogue.EXPECTED_FIXTURES,"metadata count");
        check(HoldingCatalogue.cultures().length==22,"culture count");
        check(HoldingCatalogue.verifiedPackCount()>=0&&HoldingCatalogue.verifiedPackCount()<=264,"verified pack bounds");
        check(HoldingCatalogue.assetComplete()==(HoldingCatalogue.verifiedPackCount()==264),"asset completeness");
        check(!HoldingCatalogue.runtimeReady(),"explicit runtime activation remains closed");
        check(HoldingCatalogue.get("organic-ashspire-l1-trade-31-1007-axial-retain-ridge-304")==null,"get is gated");
        check(HoldingCatalogue.fixtures().isEmpty(),"fixture list is gated");
        check(HoldingCatalogue.choose(HoldingCatalogue.cultures()[0],1,"audit-key","").isEmpty(),"selection is gated");
        check(HoldingCatalogue.isCulture(HoldingCatalogue.cultures()[0]),"metadata culture query remains available");
        check(!HoldingCatalogue.isCulture("not-a-culture"),"invalid culture rejected");
        failsRead("read gate");
        System.out.println("V80a catalogue readiness audit passed: metadata="+HoldingCatalogue.metadataCount()+", verified packs="+HoldingCatalogue.verifiedPackCount()+"/264, runtime disabled, checks="+checks);
    }
}
