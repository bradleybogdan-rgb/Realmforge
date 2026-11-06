package com.bannerclaim;

import java.util.function.IntConsumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** F8: focused pages so resolution and remote-LOD settings remain usable
 * even at ordinary Minecraft GUI scales. All values are client-only. */
public final class RegimentLODSettingsScreen extends Screen {
    private int left,top;
    private final int page;
    public RegimentLODSettingsScreen(){this(0);}
    private RegimentLODSettingsScreen(int page){
        super(Component.literal("BannerAI Dynamic Regiment LOD"));
        this.page=page;
    }
    @Override protected void init(){
        RegimentRenderLOD.loadSettings();
        int w=310,left=(width-w)/2;
        this.left=left;this.top=Math.max(5,(height-390)/2);
        int y=top+33;
        addRenderableWidget(Button.builder(Component.literal("Dynamic LOD: "+(RegimentRenderLOD.enabled?"ON":"OFF")),b->{
            RegimentRenderLOD.enabled=!RegimentRenderLOD.enabled;
            RegimentRenderLOD.resetTransitionStates();
            b.setMessage(Component.literal("Dynamic LOD: "+(RegimentRenderLOD.enabled?"ON":"OFF")));
            RegimentRenderLOD.saveSettings();
        }).bounds(left,y,150,20).build());
        addRenderableWidget(Button.builder(Component.literal("Counters: "+(RegimentRenderLOD.debug?"ON":"OFF")),b->{
            RegimentRenderLOD.debug=!RegimentRenderLOD.debug;
            b.setMessage(Component.literal("Counters: "+(RegimentRenderLOD.debug?"ON":"OFF")));
            RegimentRenderLOD.saveSettings();
        }).bounds(left+158,y,152,20).build());
        y=top+60;
        String[] names={"Quality","Distance","Sprites","Distant","Perf","Bench","Capture"};
        for(int i=0;i<names.length;i++){
            final int selected=i;
            addRenderableWidget(Button.builder(Component.literal((page==i?"[":"")+names[i]+(page==i?"]":"")),b->{
                if(page!=selected && minecraft!=null)minecraft.setScreen(new RegimentLODSettingsScreen(selected));
            }).bounds(left+i*44,y,43,20).build());
        }
        y=top+91;
        if(page==0){
            addRenderableWidget(Button.builder(Component.literal("Nearby physical: "+RegimentRenderLOD.physicalResolution+"px"),b->{
                RegimentRenderLOD.setTierResolution(0,RegimentRenderLOD.nextResolution(RegimentRenderLOD.physicalResolution));
                b.setMessage(Component.literal("Nearby physical: "+RegimentRenderLOD.physicalResolution+"px"));
                RegimentRenderLOD.saveSettings();
            }).bounds(left,y,w,20).build());y+=26;
            addRenderableWidget(Button.builder(Component.literal("Remote physical: "+RegimentRenderLOD.remoteResolution+"px"),b->{
                RegimentRenderLOD.setTierResolution(1,RegimentRenderLOD.nextResolution(RegimentRenderLOD.remoteResolution));
                b.setMessage(Component.literal("Remote physical: "+RegimentRenderLOD.remoteResolution+"px"));
                RegimentRenderLOD.saveSettings();
            }).bounds(left,y,w,20).build());y+=26;
            addRenderableWidget(Button.builder(Component.literal("Virtual regiments: "+RegimentRenderLOD.virtualResolution+"px"),b->{
                RegimentRenderLOD.setTierResolution(2,RegimentRenderLOD.nextResolution(RegimentRenderLOD.virtualResolution));
                b.setMessage(Component.literal("Virtual regiments: "+RegimentRenderLOD.virtualResolution+"px"));
                RegimentRenderLOD.saveSettings();
            }).bounds(left,y,w,20).build());y+=26;
            addRenderableWidget(Button.builder(Component.literal("Iris / shader lighting on sprites: "+(RegimentRenderLOD.irisShaderLighting?"ON":"OFF")),b->{
                RegimentRenderLOD.irisShaderLighting=!RegimentRenderLOD.irisShaderLighting;
                b.setMessage(Component.literal("Iris / shader lighting on sprites: "+(RegimentRenderLOD.irisShaderLighting?"ON":"OFF")));
                RegimentRenderLOD.saveSettings();
            }).bounds(left,y,w,20).build());y+=26;
        }else if(page==1){
            addRenderableWidget(new RangeSlider(left,y,w,20,"Near tier ends at: "," blocks",32,512,32,
                RegimentRenderLOD.distanceNearLimit,v->{
                    RegimentRenderLOD.distanceNearLimit=v;
                    RegimentRenderLOD.normalizeDistanceLimits();RegimentRenderLOD.saveSettings();
                }));y+=26;
            addRenderableWidget(new RangeSlider(left,y,w,20,"Middle tier ends at: "," blocks",64,2048,32,
                RegimentRenderLOD.distanceMidLimit,v->{
                    RegimentRenderLOD.distanceMidLimit=v;
                    RegimentRenderLOD.normalizeDistanceLimits();RegimentRenderLOD.saveSettings();
                }));y+=26;
            addRenderableWidget(Button.builder(Component.literal("Near distance: "+RegimentRenderLOD.distanceNearResolution+"px"),b->{
                RegimentRenderLOD.distanceNearResolution=RegimentRenderLOD.nextResolution(RegimentRenderLOD.distanceNearResolution);
                b.setMessage(Component.literal("Near distance: "+RegimentRenderLOD.distanceNearResolution+"px"));
                RegimentRenderLOD.saveSettings();
            }).bounds(left,y,w,20).build());y+=26;
            addRenderableWidget(Button.builder(Component.literal("Middle distance: "+RegimentRenderLOD.distanceMidResolution+"px"),b->{
                RegimentRenderLOD.distanceMidResolution=RegimentRenderLOD.nextResolution(RegimentRenderLOD.distanceMidResolution);
                b.setMessage(Component.literal("Middle distance: "+RegimentRenderLOD.distanceMidResolution+"px"));
                RegimentRenderLOD.saveSettings();
            }).bounds(left,y,w,20).build());y+=26;
            addRenderableWidget(Button.builder(Component.literal("Far distance: "+RegimentRenderLOD.distanceFarResolution+"px"),b->{
                RegimentRenderLOD.distanceFarResolution=RegimentRenderLOD.nextResolution(RegimentRenderLOD.distanceFarResolution);
                b.setMessage(Component.literal("Far distance: "+RegimentRenderLOD.distanceFarResolution+"px"));
                RegimentRenderLOD.saveSettings();
            }).bounds(left,y,w,20).build());y+=26;
            addRenderableWidget(new RangeSlider(left,y,w,20,"One sprite per regiment beyond "," blocks",256,2048,128,
                RegimentRenderLOD.farGroupDistance,v->{RegimentRenderLOD.farGroupDistance=v;RegimentRenderLOD.saveSettings();}));y+=26;
            addRenderableWidget(Button.builder(Component.literal("Far regiment grouping: "+(RegimentRenderLOD.farGroupEnabled?"ON":"OFF")),b->{
                RegimentRenderLOD.farGroupEnabled=!RegimentRenderLOD.farGroupEnabled;
                b.setMessage(Component.literal("Far regiment grouping: "+(RegimentRenderLOD.farGroupEnabled?"ON":"OFF")));
                RegimentRenderLOD.saveSettings();
            }).bounds(left,y,w,20).build());
        }else if(page==2){
            addRenderableWidget(Button.builder(Component.literal("Clear loaded GPU textures"),b->RegimentRenderLOD.clearCache())
                .bounds(left,y,w,20).build());y+=26;
            addRenderableWidget(Button.builder(Component.literal("Uniform silhouettes near/far: "+(RegimentRenderLOD.uniformSilhouettes?"ON":"OFF")),b->{
                RegimentRenderLOD.uniformSilhouettes=!RegimentRenderLOD.uniformSilhouettes;
                RegimentRenderLOD.resetTransitionStates();
                b.setMessage(Component.literal("Uniform silhouettes near/far: "+(RegimentRenderLOD.uniformSilhouettes?"ON":"OFF")));
                RegimentRenderLOD.saveSettings();
            }).bounds(left,y,w,20).build());y+=26;
            addRenderableWidget(new RangeSlider(left,y,w,20,"Full model until "," blocks",8,96,4,RegimentRenderLOD.nearDistance,v->{
                RegimentRenderLOD.nearDistance=v;
                if(RegimentRenderLOD.farDistance<v+8)RegimentRenderLOD.farDistance=v+8;
                RegimentRenderLOD.saveSettings();
            }));y+=26;
            addRenderableWidget(Button.builder(Component.literal("Impostors cast Iris shadows: "+(RegimentRenderLOD.impostorShadows?"ON":"OFF")),b->{
                RegimentRenderLOD.impostorShadows=!RegimentRenderLOD.impostorShadows;
                b.setMessage(Component.literal("Impostors cast Iris shadows: "+(RegimentRenderLOD.impostorShadows?"ON":"OFF")));
                RegimentRenderLOD.saveSettings();
            }).bounds(left,y,w,20).build());
            y+=26;
            addRenderableWidget(Button.builder(Component.literal("Cached sprite viewing angles: "+RegimentRenderLOD.captureDirections),b->{
                RegimentRenderLOD.setCaptureDirections(RegimentRenderLOD.nextDirections(RegimentRenderLOD.captureDirections));
                b.setMessage(Component.literal("Cached sprite viewing angles: "+RegimentRenderLOD.captureDirections));
                RegimentRenderLOD.saveSettings();
            }).bounds(left,y,w,20).build());

        }else if(page==3){
            addRenderableWidget(Button.builder(Component.literal("Physical remote LODs: "+(RegimentRenderLOD.distantSpritesEnabled?"ON":"OFF")),b->{
                RegimentRenderLOD.distantSpritesEnabled=!RegimentRenderLOD.distantSpritesEnabled;
                b.setMessage(Component.literal("Physical remote LODs: "+(RegimentRenderLOD.distantSpritesEnabled?"ON":"OFF")));
                RegimentRenderLOD.saveSettings();
            }).bounds(left,y,w,20).build());
            y+=26;
            addRenderableWidget(Button.builder(Component.literal("Beyond vanilla view distance: "+(RegimentRenderLOD.beyondViewDistance?"ON":"OFF")),b->{
                RegimentRenderLOD.beyondViewDistance=!RegimentRenderLOD.beyondViewDistance;
                b.setMessage(Component.literal("Beyond vanilla view distance: "+(RegimentRenderLOD.beyondViewDistance?"ON":"OFF")));
                RegimentRenderLOD.saveSettings();
            }).bounds(left,y,w,20).build());
            y+=26;
            addRenderableWidget(new RangeSlider(left,y,w,20,"Distant LOD viewing: "," blocks",256,2048,256,
                RegimentRenderLOD.distantRenderDistance,v->{
                    RegimentRenderLOD.distantRenderDistance=v;RegimentRenderLOD.saveSettings();
                }));
            y+=26;
            addRenderableWidget(Button.builder(Component.literal("Virtual formations: "+(RegimentRenderLOD.virtualRegimentsEnabled?"ON":"OFF")),b->{
                RegimentRenderLOD.virtualRegimentsEnabled=!RegimentRenderLOD.virtualRegimentsEnabled;
                b.setMessage(Component.literal("Virtual formations: "+(RegimentRenderLOD.virtualRegimentsEnabled?"ON":"OFF")));
                RegimentRenderLOD.saveSettings();
            }).bounds(left,y,w,20).build());
            y+=26;
            addRenderableWidget(Button.builder(Component.literal("Virtual detail: "+(RegimentRenderLOD.virtualDensity==0?"Full":RegimentRenderLOD.virtualDensity==1?"Adaptive":"Grouped")),b->{
                RegimentRenderLOD.virtualDensity=(RegimentRenderLOD.virtualDensity+1)%3;
                b.setMessage(Component.literal("Virtual detail: "+(RegimentRenderLOD.virtualDensity==0?"Full":RegimentRenderLOD.virtualDensity==1?"Adaptive":"Grouped")));
                RegimentRenderLOD.saveSettings();
            }).bounds(left,y,w,20).build());
            y+=26;
            addRenderableWidget(Button.builder(Component.literal("Front-camera FOV culling: "+(RegimentRenderLOD.frontFovOnly?"ON":"OFF")),b->{
                RegimentRenderLOD.frontFovOnly=!RegimentRenderLOD.frontFovOnly;
                b.setMessage(Component.literal("Front-camera FOV culling: "+(RegimentRenderLOD.frontFovOnly?"ON":"OFF")));
                RegimentRenderLOD.saveSettings();
            }).bounds(left,y,w,20).build());y+=26;
            addRenderableWidget(new RangeSlider(left,y,w,20,"FOV edge allowance: "," degrees",0,35,1,
                RegimentRenderLOD.fovMarginDegrees,v->{RegimentRenderLOD.fovMarginDegrees=v;RegimentRenderLOD.saveSettings();}));
        }else if(page==4){
            addRenderableWidget(new RangeSlider(left,y,w,20,"LOD switch buffer: "," blocks",0,16,2,RegimentRenderLOD.transitionMargin,v->{
                RegimentRenderLOD.transitionMargin=v;RegimentRenderLOD.saveSettings();
            }));
            y+=26;
            addRenderableWidget(new RangeSlider(left,y,w,20,"View-angle stability: "," degrees",0,24,3,RegimentRenderLOD.angleMargin,v->{
                RegimentRenderLOD.angleMargin=v;RegimentRenderLOD.saveSettings();
            }));
            y+=26;
        }else if(page==5){
            addRenderableWidget(Button.builder(Component.literal("Quick A/B benchmark (~3 min 20 sec)"),b->{
                RegimentBenchmarkRunner.start(true);
            }).bounds(left,y,w,20).build());y+=28;
            addRenderableWidget(Button.builder(Component.literal("Full A/B benchmark (~8 min 10 sec)"),b->{
                RegimentBenchmarkRunner.start(false);
            }).bounds(left,y,w,20).build());y+=28;
            addRenderableWidget(Button.builder(Component.literal("Stop benchmark and export partial results"),b->{
                RegimentBenchmarkRunner.cancel();
                b.setMessage(Component.literal("Benchmark stopped / exported"));
            }).bounds(left,y,w,20).build());y+=30;
            addRenderableWidget(Button.builder(Component.literal("LOD profiler: "+(RegimentLODProfiler.enabled?"ON":"OFF")),b->{
                RegimentLODProfiler.enabled=!RegimentLODProfiler.enabled;
                RegimentLODProfiler.reset();
                b.setMessage(Component.literal("LOD profiler: "+(RegimentLODProfiler.enabled?"ON":"OFF")));
            }).bounds(left,y,w,20).build());
        }
        if(page==6){
            addRenderableWidget(Button.builder(Component.literal(RegimentRenderLOD.registryCapturing()?"Stop full mob registry capture":"Capture ALL registered mob types"),b->{
                if(RegimentRenderLOD.registryCapturing())RegimentRenderLOD.stopRegistryCapture();
                else if(!RegimentRenderLOD.startRegistryCapture() && minecraft!=null && minecraft.player!=null)
                    minecraft.player.displayClientMessage(Component.literal("Enter a world to capture the mob registry."),false);
                b.setMessage(Component.literal(RegimentRenderLOD.registryCapturing()?"Stop full mob registry capture":"Capture ALL registered mob types"));
            }).bounds(left,y,w,20).build());y+=26;
            addRenderableWidget(Button.builder(Component.literal(RegimentRenderLOD.capturingSession()?"Stop loaded-mob capture":"Capture loaded mobs (all types)"),b->{
                RegimentRenderLOD.setCaptureSession(!RegimentRenderLOD.capturingSession());
                b.setMessage(Component.literal(RegimentRenderLOD.capturingSession()?"Stop loaded-mob capture":"Capture loaded mobs (all types)"));
            }).bounds(left,y,w,20).build());y+=26;
            addRenderableWidget(Button.builder(Component.literal("Background auto-capture (advanced): "+(RegimentRenderLOD.autoCaptureRoster?"ON":"OFF")),b->{
                RegimentRenderLOD.autoCaptureRoster=!RegimentRenderLOD.autoCaptureRoster;
                b.setMessage(Component.literal("Background auto-capture (advanced): "+(RegimentRenderLOD.autoCaptureRoster?"ON":"OFF")));
                RegimentRenderLOD.saveSettings();
            }).bounds(left,y,w,20).build());y+=26;
            addRenderableWidget(new RangeSlider(left,y,w,20,"Capture jobs per frame: ","",0,4,1,RegimentRenderLOD.capturePerFrame,v->{
                RegimentRenderLOD.capturePerFrame=v;RegimentRenderLOD.saveSettings();
            }));y+=26;
            addRenderableWidget(new RangeSlider(left,y,w,20,"Far capture-saving from "," blocks",32,192,4,RegimentRenderLOD.farDistance,v->{
                RegimentRenderLOD.farDistance=Math.max(v,RegimentRenderLOD.nearDistance+8);
                RegimentRenderLOD.saveSettings();
            }));y+=26;
            addRenderableWidget(Button.builder(Component.literal("Camera elevation captures: "+RegimentRenderLOD.elevationVariants+" view(s)"),b->{
                RegimentRenderLOD.setElevationVariants(RegimentRenderLOD.elevationVariants==3?1:3);
                b.setMessage(Component.literal("Camera elevation captures: "+RegimentRenderLOD.elevationVariants+" view(s)"));
                RegimentRenderLOD.saveSettings();
            }).bounds(left,y,w,20).build());y+=26;
            addRenderableWidget(Button.builder(Component.literal("Maximum GPU cache entries: "+RegimentRenderLOD.maxAppearances),b->{
                RegimentRenderLOD.maxAppearances=RegimentRenderLOD.maxAppearances>=256?64:RegimentRenderLOD.maxAppearances+32;
                b.setMessage(Component.literal("Maximum GPU cache entries: "+RegimentRenderLOD.maxAppearances));
                RegimentRenderLOD.saveSettings();
            }).bounds(left,y,w,20).build());y+=26;
            addRenderableWidget(Button.builder(Component.literal("Export captured sprite library ("+RegimentSpriteLibrary.storedCount()+")"),b->{
                java.nio.file.Path path=RegimentSpriteLibrary.exportFolder();
                if(minecraft!=null && minecraft.player!=null)minecraft.player.displayClientMessage(
                    Component.literal("Realmforge LOD assets exported to: "+path),false);
            }).bounds(left,y,w,20).build());
        }
        if(page==4){
            addRenderableWidget(Button.builder(Component.literal("LOD profiler: "+(RegimentLODProfiler.enabled?"ON":"OFF")),b->{
                RegimentLODProfiler.enabled=!RegimentLODProfiler.enabled;
                RegimentLODProfiler.reset();
                b.setMessage(Component.literal("LOD profiler: "+(RegimentLODProfiler.enabled?"ON":"OFF")));
            }).bounds(left,top+273,w,20).build());
        }
        addRenderableWidget(Button.builder(Component.literal("Done"),b->onClose()).bounds(left+88,top+302,134,20).build());
    }
    @Override public void render(GuiGraphics gui,int mouseX,int mouseY,float partialTick){
        renderBackground(gui,mouseX,mouseY,partialTick);
        gui.drawCenteredString(font,"BannerAI — Regiment-Only LOD",width/2,top+6,0xFFE8E8E8);
        gui.drawCenteredString(font,"F8 to reopen • changes apply live • client only",width/2,top+20,0xFF9FCAE5);
        super.render(gui,mouseX,mouseY,partialTick);
        if(page==0){
            gui.drawCenteredString(font,"128px masters persist in config/bannerclaim-regiment-lods",width/2,top+333,0xFFAAAAAA);
            gui.drawCenteredString(font,"Export and run tools/package_regiment_lods.py before building",width/2,top+345,0xFFAAAAAA);
        }else if(page==1){
            gui.drawCenteredString(font,"Distance tiers apply to physical, remote and virtual regiment sprites",width/2,top+333,0xFFAAAAAA);
            gui.drawCenteredString(font,"Grouping replaces very far regiments with one formation icon",width/2,top+345,0xFFAAAAAA);
        }else if(page==2){
            gui.drawCenteredString(font,"Uniform silhouettes OFF uses the actual captured equipment",width/2,top+333,0xFFAAAAAA);
            gui.drawCenteredString(font,"Iris shadow casting remains experimental",width/2,top+345,0xFFAAAAAA);
        }else if(page==3){
            gui.drawCenteredString(font,"Distant sprites do not load chunks or spawn entities",width/2,top+333,0xFFAAAAAA);
            gui.drawCenteredString(font,"Offscreen distant sprites are skipped before texture lookup",width/2,top+345,0xFFAAAAAA);
        }else if(page==4){
            gui.drawCenteredString(font,RegimentLODProfiler.enabled?RegimentLODProfiler.timings():"Profiler OFF — timings use CPU wall-clock only",width/2,top+333,0xFFAAAAAA);
            gui.drawCenteredString(font,RegimentLODProfiler.enabled?RegimentLODProfiler.counts():"Turn profiler ON above to collect LOD timings",width/2,top+345,0xFFAAAAAA);
        }else if(page==5){
            gui.drawCenteredString(font,RegimentBenchmarkRunner.status(),width/2,top+242,0xFFAAEED0);
            gui.drawCenteredString(font,"Completed stages: "+RegimentBenchmarkRunner.completedStages()+" / "+RegimentBenchmarkRunner.totalStages(),width/2,top+256,0xFFAAAAAA);
            gui.drawCenteredString(font,RegimentBenchmarkRunner.sceneStatus(),width/2,top+321,0xFFAAEED0);
            gui.drawCenteredString(font,"Stay still; benchmark tests existing soldiers (does not spawn)",width/2,top+333,0xFFAAAAAA);
            gui.drawCenteredString(font,"ZIP exports to instance/bannerclaim-benchmarks",width/2,top+345,0xFFAAAAAA);
        }else if(page==6){
            gui.drawCenteredString(font,RegimentRenderLOD.registryCapturing()
                ? "Registry capture: "+RegimentRenderLOD.registryInspected()+"/"+RegimentRenderLOD.registryTotal()+" inspected | views "+RegimentRenderLOD.registryCaptureCount()
                : "Loaded-mob capture: "+(RegimentRenderLOD.capturingSession()?"ACTIVE":"OFF")+" | new sprites "+RegimentRenderLOD.captureProgress(),
                width/2,top+333,0xFFAAEED0);
            gui.drawCenteredString(font,"Skipped "+RegimentRenderLOD.registrySkipped()+" | failed "+RegimentRenderLOD.registryErrors()+
                " | pending "+RegimentRenderLOD.captureQueueSize()+" | export sprites after finishing",width/2,top+345,0xFFAAAAAA);
        }
    }
    @Override public void onClose(){RegimentRenderLOD.saveSettings();super.onClose();}
    @Override public boolean isPauseScreen(){return false;}
    private static final class RangeSlider extends AbstractSliderButton {
        private final String prefix,suffix;
        private final int min,max,step;
        private final IntConsumer changed;
        RangeSlider(int x,int y,int width,int height,String prefix,String suffix,int min,int max,int step,int value,IntConsumer changed){
            super(x,y,width,height,Component.empty(),(value-min)/(double)(max-min));
            this.prefix=prefix;this.suffix=suffix;this.min=min;this.max=max;this.step=step;this.changed=changed;
            updateMessage();
        }
        private int number(){
            int v=min+(int)Math.round(value*(max-min)/(double)step)*step;
            return Math.max(min,Math.min(max,v));
        }
        @Override protected void updateMessage(){if(prefix!=null)setMessage(Component.literal(prefix+number()+suffix));}
        @Override protected void applyValue(){if(changed!=null){changed.accept(number());updateMessage();}}
    }
}
