/* Bounded, viewport-sized flow and locally synthesized sound. No texture masks. */
(()=>{
  const read=(key,fallback)=>{try{return JSON.parse(localStorage.getItem(key))??fallback;}catch{return fallback;}};
  const save=(key,value)=>{try{localStorage.setItem(key,JSON.stringify(value));}catch{}};
  const routes=(window.RF_ATLAS_FLOW_DATA||[]).map(r=>{
    const p=r.points,d=[0];for(let i=1;i<p.length;i++)d.push(d.at(-1)+Math.hypot(p[i][0]-p[i-1][0],p[i][1]-p[i-1][1]));
    return {...r,d,length:d.at(-1),bounds:[Math.min(...p.map(v=>v[0])),Math.min(...p.map(v=>v[1])),Math.max(...p.map(v=>v[0])),Math.max(...p.map(v=>v[1]))]};
  });
  let context=null,buffers=null,unlockedOnce=false;
  async function audioBuffers(c){
    const entries=await Promise.all(Object.entries(window.RF_ATLAS_AUDIO||{}).map(async([key,data])=>{const raw=atob(data),bytes=new Uint8Array(raw.length);for(let i=0;i<raw.length;i++)bytes[i]=raw.charCodeAt(i);return [key,await c.decodeAudioData(bytes.buffer)];}));
    const result=Object.fromEntries(entries);result.clicks=entries.filter(([key])=>/^click\d+$/.test(key)).map(([,buffer])=>buffer);if(!result.clicks.length)result.clicks=[result.click];return result;
  }
  window.RF_AtlasEffects={attach({root,viewport,heart,toolbar,view}){
    let alive=true,frame=0,last=0,enabled=read('rf.flow.enabled',true),sound=read('rf.sound.enabled',true),volume=read('rf.sound.volume.v2',.5),musicOn=read('rf.sound.music.v2',true),unlocked=false,timer=0,epoch=0,beat=0,loops=[],voices=new Set(),costs=[],frames=0,drawn=0,autoStopped=false,focused=true;
    const audioEvents={heart:0,click:0},heardClicks=new Set();let lastClick=-1;
    const canvas=document.createElement('canvas');canvas.className='bw2-flow-canvas';canvas.setAttribute('aria-hidden','true');root.querySelector('.bw2-flow-slot').append(canvas);
    const ctx=canvas.getContext('2d',{alpha:true}),motion=matchMedia('(prefers-reduced-motion: reduce)');
    const controls=document.createElement('div');controls.className='bw2-effects-controls';
    const button=(name,fn)=>{const b=document.createElement('button');b.type='button';b.textContent=name;b.onclick=fn;controls.append(b);return b;};
    const flowButton=button('Flow on',()=>{enabled=!enabled;autoStopped=false;costs=[];save('rf.flow.enabled',enabled);paintControls();wake();});
    const audioButton=button('Enable sound',async()=>{sound=!unlocked||!sound;save('rf.sound.enabled',sound);await unlock();if(!sound)stopAudio();else startAudio();paintControls();});
    const label=document.createElement('label');label.textContent='Volume ';const slider=document.createElement('input');slider.type='range';slider.min='0';slider.max='100';slider.value=String(Math.round(volume*100));slider.setAttribute('aria-label','Atlas sound volume');label.append(slider);controls.append(label);
    slider.oninput=()=>{volume=Number(slider.value)/100;save('rf.sound.volume.v2',volume);if(master)master.gain.setTargetAtTime(sound?volume:0,context.currentTime,.04);};
    const musicButton=button('Music off',async()=>{musicOn=!musicOn;save('rf.sound.music.v2',musicOn);await unlock();restartLoops();paintControls();});toolbar.after(controls);
    let master=null,ambienceGain=null,musicGain=null;
    function paintControls(){flowButton.textContent=enabled&&!autoStopped&&!motion.matches?'Flow on':'Flow off';flowButton.disabled=motion.matches;flowButton.setAttribute('aria-pressed',String(enabled&&!autoStopped&&!motion.matches));audioButton.textContent=!unlocked?'Enable sound':sound?'Mute sound':'Sound muted';audioButton.setAttribute('aria-pressed',String(unlocked&&sound));musicButton.textContent=musicOn?'Music on':'Music off';musicButton.setAttribute('aria-pressed',String(musicOn));}
    async function unlock(){if(!alive)return;try{const Class=window.AudioContext||window.webkitAudioContext;if(!Class)return;context ||=new Class();buffers ||=audioBuffers(context);buffers=await buffers;if(!alive)return;if(!master){master=context.createGain();master.gain.value=volume;const limiter=context.createDynamicsCompressor();limiter.threshold.value=-12;limiter.ratio.value=4;master.connect(limiter);limiter.connect(context.destination);master._limiter=limiter;}await context.resume();if(!alive)return;unlocked=true;unlockedOnce=true;startAudio();paintControls();}catch{audioButton.textContent='Audio unavailable';}}
    function play(buffer,at,gain=1,rate=1){if(!context||!master||!sound||!alive||document.hidden||!focused)return;const s=context.createBufferSource(),g=context.createGain();s.buffer=buffer;s.playbackRate.value=rate;g.gain.value=gain*2;s.atlasGain=g.gain;s.connect(g);g.connect(master);voices.add(s);s.onended=()=>{voices.delete(s);s.disconnect();g.disconnect();};s.start(at);if(buffer===buffers.thud)audioEvents.heart++;if(buffer===buffers.click||buffers.clicks?.includes(buffer))audioEvents.click++;return s;}
    function restartLoops(){for(const s of loops){try{s.stop();}catch{}}loops=[];if(!unlocked||!sound||document.hidden||!alive)return;const loop=(buffer,gain)=>{const s=play(buffer,context.currentTime,gain);if(s){s.loop=true;loops.push(s);}};loop(buffers.hum,.65);if(musicOn)loop(buffers.music,.32);}
    function startAudio(){if(!unlocked||!sound||document.hidden||!focused||!alive)return;master.gain.setTargetAtTime(volume,context.currentTime,.05);if(timer)return;const anim=heart.getAnimations()[0],phase=((anim?.currentTime||0)/1000)%2.15;epoch=context.currentTime-phase;beat=Math.floor(phase/2.15);restartLoops();const tick=()=>{const now=context.currentTime;while(epoch+beat*2.15+.667<now)beat++;for(let n=beat;n<=beat+1;n++)for(const [offset,gain,key]of [[.258,.85,'a'],[.667,.57,'b']]){const at=epoch+n*2.15+offset,id=n+key;if(at>=now&&at<now+.18&&!scheduled.has(id)){scheduled.add(id);play(buffers.thud,at,gain,key==='a'?1:.86);}}for(const id of scheduled)if(parseInt(id)<beat-2)scheduled.delete(id);};scheduled.clear();tick();timer=setInterval(tick,80);if(purchasePhase!=='stop')purchaseAudio(purchasePhase);}
    let purchasePhase = 'stop';
    let purchaseLoop;
    function purchaseAudio(phase) {
      if (phase === 'release' || phase === 'arrival') {
        const release = () => {
          const buffer = buffers?.[phase === 'arrival' ? 'purchaseArrival' : 'purchaseRelease'];
          if (alive && unlocked && buffer) play(buffer, context.currentTime, phase === 'arrival' ? .49 : .48);
        };
        if (unlocked) release();
        else if (context && sound) unlock().then(release);
        return;
      }
      purchasePhase = phase;
      if (purchaseLoop) {
        const now = context.currentTime;
        purchaseLoop.atlasGain.setTargetAtTime(0, now, .025);
        try {purchaseLoop.stop(now + .12);} catch {}
        purchaseLoop = null;
      }
      if (phase === 'stop' || !sound) return;
      const start = () => {
        if (!alive || !unlocked || purchasePhase !== phase || purchaseLoop) return;
        const buffer = buffers?.[phase === 'charge' ? 'purchaseCharge' : 'purchaseTravel'];
        if (!buffer) return;
        const now = context.currentTime;
        purchaseLoop = play(buffer, now, 0);
        if (purchaseLoop) {
          purchaseLoop.loop = true;
          purchaseLoop.atlasGain.setTargetAtTime(phase === 'charge' ? .58 : .47, now, .065);
        }
      };
      if (unlocked) start();
      else if (context) unlock().then(start);
    }
    const scheduled=new Set();
    function stopAudio(){clearInterval(timer);timer=0;for(const s of voices){try{s.stop();}catch{}}voices.clear();loops=[];purchaseLoop=null;if(master&&context)master.gain.setValueAtTime(0,context.currentTime);}
    function nodeSound(){if(!alive||!context||!buffers?.clicks?.length||!sound)return;const bank=buffers.clicks;lastClick=bank.length===1?0:(lastClick+1+Math.floor(Math.random()*(bank.length-1)))%bank.length;heardClicks.add(lastClick);play(bank[lastClick],context.currentTime,.65,.98+Math.random()*.04);}
    function click(e){if(!e.target.closest('.bw2-hit,[data-purchase]'))return;if(!unlocked){if(sound)unlock().then(nodeSound);}else nodeSound();}
    root.addEventListener('click',click,true);root.addEventListener('keydown',keyClick);
    function keyClick(e){if((e.key==='Enter'||e.key===' ')&&e.target.closest('.bw2-hit'))click(e);}
    function clear(){ctx.setTransform(1,0,0,1,0,0);ctx.clearRect(0,0,canvas.width,canvas.height);}
    function wake(){const run=alive&&root.isConnected&&enabled&&!motion.matches&&!document.hidden&&focused&&!autoStopped;if(!run){if(motion.matches)paintControls();if(frame)cancelAnimationFrame(frame);frame=0;clear();return;}if(!frame)frame=requestAnimationFrame(draw);}
    function sample(r,d){let lo=0,hi=r.d.length-1;while(lo+1<hi){const m=(lo+hi)>>1;if(r.d[m]<d)lo=m;else hi=m;}const a=r.points[lo],b=r.points[hi],f=Math.max(0,Math.min(1,(d-r.d[lo])/(r.d[hi]-r.d[lo]||1)));return [a[0]+(b[0]-a[0])*f,a[1]+(b[1]-a[1])*f,a[2]+(b[2]-a[2])*f];}
    for(const r of routes)if(!r.segments){r.segments=[];for(let d=0;d<r.length;d+=5){const p=sample(r,d),q=sample(r,Math.min(r.length,d+5));r.segments.push({p,q,d,half:Math.min(p[2],q[2])});}}
    function draw(time){frame=0;if(!alive||!root.isConnected)return;if(document.hidden||!focused||!enabled||motion.matches||autoStopped){if(motion.matches)paintControls();clear();return;}if(time-last<1000/30){wake();return;}last=time;const start=performance.now(),v=view(),dpr=Math.min(1.25,window.devicePixelRatio||1),w=Math.round(v.w*dpr),h=Math.round(v.h*dpr);if(canvas.width!==w||canvas.height!==h){canvas.width=w;canvas.height=h;}clear();ctx.setTransform(v.zoom*dpr,0,0,v.zoom*dpr,-v.left*v.zoom*dpr,-v.top*v.zoom*dpr);ctx.strokeStyle='#ee7b70';ctx.lineCap='round';const right=v.left+v.w/v.zoom,bottom=v.top+v.h/v.zoom,t=time/1000,pressure=.82+.16*Math.pow(Math.max(0,Math.cos((t%2.15-.258)*Math.PI*2/2.15)),4);ctx.globalAlpha=pressure;drawn=0;
      for(const r of routes){if(v.scope==='core'&&r.region!=='core')continue;const b=r.bounds;if(b[2]<v.left||b[0]>right||b[3]<v.top||b[1]>bottom)continue;if((r.kind==='modifier'||r.kind==='capillary')&&v.zoom<.55)continue;const spacing=r.kind==='major'?210:155,speed=r.kind==='major'?100:70,offset=(t*speed)%spacing;
        // Broad, overlapping density waves replace the old hard-ended packets.
        // Color and width drift together inside the baked vessel lumen: no masks,
        // particles, blur filters, or extra canvases are needed.
        const surge=spacing*1.18,batches=new Map();
        for(let at=offset-spacing*2;at<r.length;at+=spacing){const from=Math.max(0,at),to=Math.min(r.length,at+surge);if(to<=from)continue;
          for(let i=Math.ceil(from/5);i<r.segments.length&&r.segments[i].d<to;i++){const {p,q,d,half}=r.segments[i];if(half<.15||p[0]<v.left-8||p[0]>right+8||p[1]<v.top-8||p[1]>bottom+8)continue;
            const u=Math.min(1,(d+2.5-at)/surge),envelope=Math.pow(Math.sin(Math.PI*u),2),density=.78+.14*Math.sin(d*.043-t*2.1)+.08*Math.sin(d*.097-t*3.3),a=Math.round(envelope*density*12),width=Math.floor(half*(1.65+.15*envelope)*4);
            if(!a||!width)continue;const key=a*32+width;let batch=batches.get(key);if(!batch){batch={a,width,path:new Path2D()};batches.set(key,batch);}batch.path.moveTo(p[0],p[1]);batch.path.lineTo(q[0],q[1]);drawn++;
          }
        }
        // Reuse each batched path for a darker body and warmer translucent interior.
        for(const {a,width,path}of batches.values()){ctx.globalAlpha=pressure*a/12;ctx.strokeStyle='#df4940';ctx.lineWidth=width/4;ctx.stroke(path);ctx.globalAlpha=pressure*a/12*.82;ctx.strokeStyle='#ff9270';ctx.lineWidth=width/6;ctx.stroke(path);}
      }frames++;costs.push(performance.now()-start);if(costs.length>120)costs.shift();if(costs.length===120&&costs.reduce((a,b)=>a+b,0)/120>12){autoStopped=true;enabled=false;save('rf.flow.enabled',false);flowButton.title='Flow paused to keep the menu responsive';paintControls();}wake();}
    function visibility(){if(document.hidden){stopAudio();context?.suspend().catch(()=>{});}else if(unlocked&&sound&&focused)context.resume().then(startAudio).catch(()=>{});wake();}
    function blur(){focused=false;stopAudio();wake();}function focus(){focused=true;if(unlocked&&sound)context.resume().then(startAudio).catch(()=>{});wake();}function motionChanged(){paintControls();wake();}
    document.addEventListener('visibilitychange',visibility);window.addEventListener('blur',blur);window.addEventListener('focus',focus);window.addEventListener('pagehide',blur);motion.addEventListener('change',motionChanged);paintControls();wake();if(unlockedOnce&&sound)unlock();
    return {purchaseAudio,metrics:()=>({frames,drawn,meanDrawMs:costs.reduce((a,b)=>a+b,0)/Math.max(1,costs.length),autoStopped,canvasPixels:canvas.width*canvas.height,flowRunning:!!frame,audioRunning:!!timer,voices:voices.size,audioEvents:{...audioEvents},clickVariantsHeard:heardClicks.size,lastClickVariant:lastClick}),dispose(){alive=false;cancelAnimationFrame(frame);stopAudio();root.removeEventListener('click',click,true);root.removeEventListener('keydown',keyClick);document.removeEventListener('visibilitychange',visibility);window.removeEventListener('blur',blur);window.removeEventListener('focus',focus);window.removeEventListener('pagehide',blur);motion.removeEventListener('change',motionChanged);if(master){master.disconnect();master._limiter.disconnect();}canvas.remove();controls.remove();}};
  }};
})();
