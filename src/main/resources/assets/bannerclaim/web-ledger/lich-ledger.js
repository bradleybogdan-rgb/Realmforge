'use strict';

const ossuary={view:'armillary',skill:'seal',node:0,path:'',notice:'',busy:false,error:false,audio:null,sound:true,browsingPlinths:[0,1,2,3,4]};
const ossuaryTabs={armillary:'Armillary',vessel:'Phylactery',paths:'Ascendancy',journal:'Journal'};
const ossuaryObjects=[
  {id:'ossuary',tile:[0,0],width:13,base:88},
  {id:'epitaph',tile:[1,0],width:16,base:78},
  {id:'seal',tile:[2,0],width:15,base:87},
  {id:'exchange',tile:[0,1],width:15,base:92},
  {id:'unmoor',tile:[1,1],width:14.6,base:94}
];
const ossuaryPlinths=[[12.7,76.4],[29.7,77.8],[50,88],[70.9,80.1],[87.7,80.2]];
const centerPlinth=2;
function cryptLayout(state){
  return state.primary==='lich'?(state.plinths||[0,1,2,3,4]):ossuary.browsingPlinths;
}
const ossuaryEchoes=['Fierce','Still','Hollow'];
const ossuaryGlyphs=['◇','✦','△','⊙','□','✚','▽','⬡'];
const ossuaryRings=['Outer','Middle','Inner'];

function cryptButton(text,fn,cls='',focus=''){
  const node=btn(text,fn,'crypt-button '+cls);
  if(focus)node.dataset.cryptFocus=focus;
  return node;
}

const cryptAudio=(()=>{
  const mix={
    ambience:{gain:.30,in:.75,out:.48,seam:1.3},
    telekinesis:{gain:.36,in:.095,out:.23,seam:.38},
    wheel:{gain:.39,in:.045,out:.14,seam:.26},
    unlock:{gain:.48,in:.022,out:.29},
    pickup:{gain:.60,in:.009,out:.072}
  };
  const buffers=new Map(), loops=new Map(), shots=new Set();
  let active=false, wheelTimer, lastPickup=-1;

  function joinLoop(ctx,buffer,seconds){
    const seam=Math.min(Math.floor(seconds*buffer.sampleRate),Math.floor(buffer.length/3));
    const result=ctx.createBuffer(buffer.numberOfChannels,buffer.length-seam,buffer.sampleRate);
    for(let channel=0;channel<buffer.numberOfChannels;channel++){
      const input=buffer.getChannelData(channel), output=result.getChannelData(channel);
      const tail=buffer.length-seam;
      output.set(input.subarray(seam,tail));
      for(let i=0;i<seam;i++){
        const fade=.5-.5*Math.cos(Math.PI*i/(seam-1));
        output[tail-seam+i]=input[tail+i]*(1-fade)+input[i]*fade;
      }
    }
    return result;
  }
  function load(ctx,name,settings){
    if(!buffers.has(name)){
      const url=window.__RF_OSSUARY_AUDIO?.[name]||'./ossuary-audio/'+name+'.ogg';
      const pending=fetch(url).then(response=>{
        if(!response.ok)throw Error('Ossuary clip unavailable');
        return response.arrayBuffer();
      }).then(data=>ctx.decodeAudioData(data)).then(buffer=>settings.seam?joinLoop(ctx,buffer,settings.seam):buffer);
      buffers.set(name,pending);
      pending.catch(()=>buffers.delete(name));
    }
    return buffers.get(name);
  }
  function fade(voice,seconds){
    if(!voice?.source)return;
    const now=ossuary.audio.currentTime, gain=voice.gain.gain;
    if(gain.cancelAndHoldAtTime)gain.cancelAndHoldAtTime(now);
    else {const current=gain.value;gain.cancelScheduledValues(now);gain.setValueAtTime(current,now);}
    gain.linearRampToValueAtTime(0,now+seconds);
    voice.source.stop(now+seconds+.02);
  }
  async function play(name,kind,loop){
    const ctx=ossuary.audio, settings=mix[kind];
    if(!active||!ossuary.sound||!ctx)return;
    if(loop&&loops.has(kind))return;
    const voice={};
    if(loop)loops.set(kind,voice);else shots.add(voice);
    try{
      const buffer=await load(ctx,name,settings);
      if(!active||!ossuary.sound||(loop?loops.get(kind)!==voice:!shots.has(voice)))return;
      const source=ctx.createBufferSource(), gain=ctx.createGain(), now=ctx.currentTime;
      voice.source=source;voice.gain=gain;
      source.buffer=buffer;source.loop=loop;source.connect(gain);gain.connect(ctx.destination);
      gain.gain.setValueAtTime(0,now);
      gain.gain.linearRampToValueAtTime(settings.gain,now+settings.in);
      if(!loop){
        gain.gain.setValueAtTime(settings.gain,now+Math.max(settings.in,buffer.duration-settings.out));
        gain.gain.linearRampToValueAtTime(0,now+buffer.duration);
      }
      source.onended=()=>{source.disconnect();gain.disconnect();shots.delete(voice);};
      source.start(now);
    }catch(error){
      if(loops.get(kind)===voice)loops.delete(kind);
      shots.delete(voice);
      console.debug('Ossuary clip unavailable',name,error);
    }
  }
  function stop(kind){
    const voice=loops.get(kind);
    loops.delete(kind);
    fade(voice,mix[kind].out);
  }
  function motionOff(){
    clearTimeout(wheelTimer);stop('wheel');stop('telekinesis');
  }
  function wake(){
    if(!active||!ossuary.sound)return;
    const Type=window.AudioContext||window.webkitAudioContext;
    if(!Type)return;
    try{
      if(!ossuary.audio){
        const ctx=ossuary.audio=new Type();
        for(const [name,kind] of [['telekinesis','telekinesis'],['wheel','wheel'],['unlock','unlock'],
          ...Array.from({length:6},(_,i)=>['pickup-'+(i+1),'pickup'])])
          void load(ctx,name,mix[kind]).catch(()=>{});
      }
      if(ossuary.audio.state!=='running')void ossuary.audio.resume().catch(()=>{});
    }catch(error){console.debug('Ossuary audio unavailable',error);}
  }
  function sync(value){
    active=value&&!document.hidden;
    if(active&&ossuary.sound){wake();void play('ambience','ambience',true);}
    else{
      motionOff();stop('ambience');
      for(const shot of shots)fade(shot,.11);
      shots.clear();
    }
  }
  return {
    sync,motionOff,stop,wake,
    toggle(){
      ossuary.sound=!ossuary.sound;
      sync(true);
    },
    unlock(){void play('unlock','unlock',false);},
    lift(){
      lastPickup=(lastPickup+1+Math.floor(Math.random()*5))%6;
      void play('pickup-'+(lastPickup+1),'pickup',false);
      void play('telekinesis','telekinesis',true);
    },
    wheel(milliseconds){
      void play('wheel','wheel',true);
      clearTimeout(wheelTimer);
      wheelTimer=setTimeout(()=>stop('wheel'),milliseconds);
    }
  };
})();
document.addEventListener('visibilitychange',()=>cryptAudio.sync(document.body.classList.contains('lich-ledger-active')));
window.addEventListener('pagehide',()=>cryptAudio.sync(false));
for(const event of ['pointerdown','keydown','click'])document.addEventListener(event,cryptAudio.wake,true);

function cryptRedraw(){
  if(activeTab!=='ascendancy'||pactCategory!=='callings'||openCalling!=='lich')return;
  const old=content.querySelector('.lich-page');
  const focus=old?.contains(document.activeElement)?document.activeElement.dataset.cryptFocus:null;
  if(old){
    const next=renderLichLedger();
    const scene=old.querySelector('.crypt-scene'), incoming=next.querySelector('.crypt-scene');
    if(scene&&incoming){
      cryptUpdateScene(scene,incoming);
      old.firstElementChild.replaceWith(next.firstElementChild);
      while(scene.nextSibling)scene.nextSibling.remove();
      old.append(...[...next.children].filter(child=>child!==incoming));
    }else{
      cryptAudio.motionOff();
      old.replaceWith(next);
    }
  }else render();
  if(focus&&!content.contains(document.activeElement))content.querySelector('[data-crypt-focus="'+focus+'"]')?.focus({preventScroll:true});
}

function cryptUpdateScene(scene,next){
  scene.className=next.className;
  scene.querySelector('.crypt-field').textContent=next.querySelector('.crypt-field').textContent;
  scene.querySelector('.crypt-plinth-hint').textContent=next.querySelector('.crypt-plinth-hint').textContent;
  if(scene.dataset.plinths!==next.dataset.plinths){
    scene.dataset.plinths=next.dataset.plinths;
    scene.querySelector('.crypt-relics').replaceWith(next.querySelector('.crypt-relics'));
  }
  for(const control of scene.querySelectorAll('.crypt-wall-relic'))control.remove();
  scene.append(...next.querySelectorAll('.crypt-wall-relic'));
  const current=scene.querySelector('[data-crypt-wheel]:not(.crypt-wheel-leaving)');
  const target=next.querySelector('[data-crypt-wheel]');
  if(current.dataset.cryptWheel===target.dataset.cryptWheel){
    if(current.classList.contains('crypt-tree')){
      if(current.children.length!==target.children.length)current.replaceChildren(...target.children);
      else for(const [index,node] of [...current.children].entries()){
        const fresh=target.children[index];
        node.textContent=fresh.textContent;
        node.className=fresh.className;
        node.setAttribute('aria-pressed',fresh.getAttribute('aria-pressed'));
      }
    }
    return;
  }
  cryptAudio.stop('wheel');
  for(const leaving of scene.querySelectorAll('.crypt-wheel-leaving'))leaving.remove();
  current.before(target);
  if(matchMedia('(prefers-reduced-motion: reduce)').matches||typeof target.animate!=='function'){
    current.remove();return;
  }
  current.classList.add('crypt-wheel-leaving');
  current.inert=true;
  current.setAttribute('aria-hidden','true');
  current.animate([{opacity:1},{opacity:0}],{duration:180,easing:'ease-out',fill:'forwards'})
    .finished.catch(()=>{}).then(()=>current.remove());
  target.animate([{opacity:0},{opacity:1}],{duration:260,easing:'ease-out'});
}

function cryptMessage(){
  const notice=content.querySelector('.crypt-notice');
  if(!notice)return;
  notice.textContent=ossuary.notice;
  notice.hidden=!ossuary.notice;
  notice.classList.toggle('crypt-error',ossuary.error);
}

async function cryptAction(operation,value='',choice=0){
  if(ossuary.busy||ossuary.exchange&&operation!=='arrange')return;
  ossuary.busy=true;
  ossuary.error=false;
  ossuary.notice='Waiting for the vessel…';
  const rotation=operation==='turn';
  if(rotation&&['cw','ccw'].includes(value))cryptAudio.wheel(340);
  if(rotation||operation==='arrange')cryptMessage();else cryptRedraw();
  try{
    const response=await request('/api/action',{type:'lich',operation,value,choice});
    const before=world.lich.circuit;
    world=await request('/api/state');
    if(operation==='start'){
      ossuary.view='armillary';ossuary.skill=value;ossuary.node=choice;
    }
    ossuary.notice=response.message;
    if(rotation&&before&&world.lich.circuit)cryptUpdateCircuit(world.lich.circuit,choice,value==='cw'?1:value==='ccw'?-1:Number(value));
    if(['seal','rank','path','choose'].includes(operation))cryptAudio.unlock();
  }catch(error){
    ossuary.error=true;ossuary.notice=error.message;
  }finally{
    ossuary.busy=false;
    if(rotation&&content.querySelector('.crypt-machine')&&!ossuary.error)cryptMessage();else cryptRedraw();
  }
}

function cryptSelect(art,node=0){
  if(world.lich.circuit)return;
  ossuary.skill=art;ossuary.node=node;
  const tree=content.querySelector('.crypt-tree:not(.crypt-wheel-leaving)');
  const detail=content.querySelector('.crypt-art-detail');
  const design=world.lichDesign;
  if(tree?.dataset.cryptWheel===art&&detail){
    for(const control of tree.querySelectorAll('.crypt-node'))
      control.setAttribute('aria-pressed',String(control.dataset.cryptFocus==='node-'+node));
    detail.replaceWith(cryptArtDetail(world.lich,design,design.skills.find(entry=>entry.id===art),world.lich.primary==='lich'));
  }else cryptRedraw();
}

function renderLichLedger(){
  const root=E('article','lich-page');
  const back=cryptButton(window.__RF_LICH_PREVIEW?'↺ Reset sample':'← All callings',()=>{
    if(window.__RF_LICH_PREVIEW){location.reload();return;}
    openCalling='';render();content.querySelector('.calling-card[data-calling=lich]')?.focus();
  },'crypt-quiet','back');
  const tabs=E('nav','crypt-tabs');
  tabs.setAttribute('aria-label','Lich character pages');
  for(const [id,label] of Object.entries(ossuaryTabs)){
    const tab=cryptButton(label,()=>{ossuary.view=id;cryptRedraw();},'crypt-tab','view-'+id);
    tab.setAttribute('aria-pressed',String(ossuary.view===id));tabs.append(tab);
  }
  const sound=cryptButton(ossuary.sound?'Sound on':'Sound off',()=>{
    cryptAudio.toggle();cryptRedraw();
  },'crypt-quiet','sound');
  sound.setAttribute('aria-pressed',String(ossuary.sound));
  add(root,add(E('div','crypt-top'),back,tabs,sound));
  const state=world?.lich, design=world?.lichDesign;
  if(!state||!design)return add(root,E('p','crypt-notice','Waiting for the Ossuary records.'));
  const bound=state.primary==='lich';
  const notice=E('p','crypt-notice'+(ossuary.error?' crypt-error':''),ossuary.notice);
  notice.setAttribute('role','status');notice.hidden=!ossuary.notice;
  if(ossuary.view==='armillary'){
    const advanced=design.skills.find(entry=>entry.id===ossuary.skill&&entry.path);
    const id=state.circuit?.skill||advanced?.id||ossuaryObjects[cryptLayout(state)[centerPlinth]].id;
    const art=design.skills.find(entry=>entry.id===id)||design.skills[0];
    root.append(cryptScene(state,design,art));
    root.append(cryptReadout(state));
    if(state.circuit)root.append(cryptCircuitPanel(state.circuit,art));
    else root.append(cryptArtDetail(state,design,art,bound));
  }else{
    root.append(cryptReadout(state));
    if(ossuary.view==='vessel')root.append(cryptVessel(state,design,bound));
    if(ossuary.view==='paths')root.append(cryptPaths(state,design,bound));
    if(ossuary.view==='journal')root.append(cryptJournal(state));
  }
  root.append(notice);
  if(!bound){
    const invitation=add(E('aside','crypt-invitation'),E('p','',state.primary?'Your primary calling is already bound. The Ossuary is open for study.':'Bind the Lich calling to build your phylactery and begin inscribing arts.'));
    if(!state.primary)invitation.append(cryptButton('Awaken as a Lich',async()=>{
      if(await ledgerConfirm('Bind Lich as your primary calling?'))void cryptAction('choose');
    },'crypt-gold','bind'));
    root.append(invitation);
  }
  return root;
}

function cryptScene(state,design,art){
  const stage=E('section','crypt-scene'+(state.circuit?' crypt-circuit-open':''));
  stage.dataset.plinths=cryptLayout(state).join(',');
  stage.setAttribute('aria-label','Ossuary and interactive armillary');
  const plate=E('img','crypt-art');
  plate.src=window.__RF_PREVIEW_IMAGES?.ossuary||'./calling-art/ossuary-plinths.png';
  plate.alt='';
  const mist=E('div','crypt-mist');
  mist.setAttribute('aria-hidden','true');
  const heading=add(E('header','crypt-title'),E('span','','Lich'),E('h2','','The Ossuary'));
  const seal=E('span','crypt-field',state.fieldState);
  const floor=cryptPlinths(state,design);
  heading.append(E('p','crypt-plinth-hint',state.circuit?'Swap the center object to release this circuit.':'Lift an object onto the center plinth.'));
  add(stage,plate,mist,heading,seal,floor);
  (state.shelf||[]).forEach((artifact,index)=>{
    if(!artifact)return;
    const relic=cryptButton('✧',()=>{ossuary.view='vessel';cryptRedraw();},'crypt-wall-relic wall-'+index,'wall-'+index);
    relic.setAttribute('aria-label',artifact.name+' · '+artifact.effect);
    relic.title=artifact.name+' · '+artifact.effect;
    stage.append(relic);
  });
  if(state.circuit)stage.append(cryptMachine(state.circuit));
  else stage.append(cryptTree(art,state));
  return stage;
}

function cryptPlinths(state,design){
  const floor=E('nav','crypt-relics');
  const stage=()=>floor.closest('.crypt-scene');
  floor.setAttribute('aria-label','Core art objects and center plinth');
  const atlas=window.__RF_PREVIEW_IMAGES?.ossuaryObjects||'./calling-art/ossuary-objects.png';
  const layout=cryptLayout(state);
  const target=E('span','crypt-drop-target');
  target.setAttribute('aria-hidden','true');
  floor.append(target);
  let moving=false;
  let drag=null;
  const place=(node,x,y)=>{node.style.left=x+'%';node.style.top=y+'%';};
  const motion=matchMedia('(prefers-reduced-motion: reduce)').matches;
  function puff(x,y,delay=0){
    if(motion)return;
    const mist=E('i','crypt-mote');
    place(mist,x,y);
    mist.style.animationDelay=delay+'ms';
    floor.append(mist);
    setTimeout(()=>mist.remove(),560+delay);
  }
  function fly(node,from,to,arc,duration,delay=0){
    node.classList.add('crypt-flying');
    const {width,height}=stage().getBoundingClientRect();
    const dx=(to[0]-from[0])*width/100, dy=(to[1]-from[1])*height/100;
    if(motion||typeof node.animate!=='function'){
      place(node,...to);
      node.classList.remove('crypt-flying');
      return Promise.resolve();
    }
    for(let i=1;i<=7;i++){
      const t=i/8;
      puff(from[0]+(to[0]-from[0])*t,from[1]+(to[1]-from[1])*t-Math.sin(Math.PI*t)*arc/height*100-3,delay+duration*t);
    }
    const animation=node.animate([
      {transform:'translate3d(0,0,0)'},
      {transform:'translate3d('+dx*.44+'px,'+(dy*.44-arc)+'px,0)',offset:.46},
      {transform:'translate3d('+dx+'px,'+dy+'px,0)'}
    ],{duration,delay,easing:'cubic-bezier(.32,.08,.2,1)',fill:'both'});
    return animation.finished.catch(()=>{}).then(()=>{
      place(node,...to);animation.cancel();node.classList.remove('crypt-flying');
    });
  }
  const nodes=layout.map((entry,slot)=>{
    const object=ossuaryObjects[entry], skill=design.skills.find(item=>item.id===object.id);
    const control=cryptButton('',event=>{
      if(event.detail===0&&slot!==centerPlinth)void swap(slot,ossuaryPlinths[slot],true);
    },'crypt-relic','art-'+object.id);
    place(control,...ossuaryPlinths[slot]);
    control.style.setProperty('--object-width',object.width+'%');
    control.style.setProperty('--object-base','-'+object.base+'%');
    control.setAttribute('aria-pressed',String(slot===centerPlinth));
    control.setAttribute('aria-label',skill.title+(slot===centerPlinth?' · center plinth':' · lift to center'));
    const sprite=E('span','crypt-object-sprite');
    sprite.setAttribute('aria-hidden','true');
    const image=E('img');
    image.src=atlas;
    image.alt='';
    image.draggable=false;
    image.style.left=(-object.tile[0]*100)+'%';
    image.style.top=(-object.tile[1]*100)+'%';
    sprite.append(image);
    add(control,sprite,E('span','crypt-relic-label',skill.title));
    floor.append(control);
    if(slot!==centerPlinth){
      control.addEventListener('pointerdown',event=>{
        if(event.button!==0||moving||drag||ossuary.busy)return;
        const rect=stage().getBoundingClientRect();
        drag={slot,id:event.pointerId,x:event.clientX,y:event.clientY,rect,last:0,active:false,point:ossuaryPlinths[slot]};
        control.setPointerCapture(event.pointerId);
      });
      control.addEventListener('pointermove',event=>{
        if(!drag||drag.id!==event.pointerId)return;
        const dx=event.clientX-drag.x,dy=event.clientY-drag.y;
        if(!drag.active&&Math.hypot(dx,dy)<5)return;
        if(!drag.active)cryptAudio.lift();
        drag.active=true;
        const {rect}=drag;
        drag.point=[ossuaryPlinths[slot][0]+dx*100/rect.width,ossuaryPlinths[slot][1]+dy*100/rect.height-2];
        control.classList.add('crypt-flying','crypt-gripped');
        floor.classList.add('crypt-carrying');
        place(control,...drag.point);
        target.classList.toggle('crypt-accepting',accepts(event,drag));
        if(performance.now()-drag.last>30){puff(drag.point[0],drag.point[1]-3);drag.last=performance.now();}
      });
      const release=(event,commit)=>{
        if(!drag||drag.id!==event.pointerId)return;
        const moved=drag;
        drag=null;
        floor.classList.remove('crypt-carrying');
        target.classList.remove('crypt-accepting');
        control.classList.remove('crypt-gripped');
        if(!moved.active)return;
        if(commit&&accepts(event,moved))void swap(slot,moved.point,false);
        else {
          moving=true;
          void fly(control,moved.point,ossuaryPlinths[slot],8,330).finally(()=>{moving=false;cryptAudio.stop('telekinesis');});
        }
      };
      control.addEventListener('pointerup',event=>release(event,true));
      control.addEventListener('pointercancel',event=>release(event,false));
      control.addEventListener('lostpointercapture',event=>release(event,false));
    }
    return control;
  });
  function accepts(event,held){
    const x=(event.clientX-held.rect.left)*100/held.rect.width;
    const y=(event.clientY-held.rect.top)*100/held.rect.height;
    return (x>=40&&x<=60&&y>=66&&y<=95)
      ||(held.point[0]>=41&&held.point[0]<=59&&held.point[1]>=79&&held.point[1]<=96);
  }
  async function swap(slot,start,keyboard){
    if(moving||ossuary.busy||ossuary.exchange)return;
    moving=true;
    ossuary.exchange=true;
    if(keyboard)cryptAudio.lift();
    if(!motion)setTimeout(()=>{if(floor.isConnected&&target.classList.contains('crypt-accepting'))cryptAudio.lift();},85);
    const center=ossuaryPlinths[centerPlinth], origin=ossuaryPlinths[slot];
    target.classList.add('crypt-accepting');
    const rise=stage().getBoundingClientRect().height*.11;
    try{
      await Promise.all([
        fly(nodes[centerPlinth],center,origin,rise,660),
        fly(nodes[slot],start,center,keyboard?rise*.54:7,keyboard?560:360,130)
      ]);
      if(!floor.isConnected)return;
      target.classList.remove('crypt-accepting');
      ossuary.skill=ossuaryObjects[layout[slot]].id;
      ossuary.node=0;
      if(world.lich.primary==='lich')await cryptAction('arrange','',slot);
      else {
        [layout[slot],layout[centerPlinth]]=[layout[centerPlinth],layout[slot]];
        cryptRedraw();
      }
      if(floor.isConnected){
        place(nodes[centerPlinth],...center);
        place(nodes[slot],...origin);
      }
    }finally{
      cryptAudio.stop('telekinesis');
      moving=false;
      ossuary.exchange=false;
    }
  }
  return floor;
}

function cryptTree(art,state){
  const glyph=E('div','crypt-tree');
  glyph.dataset.cryptWheel=art.id;
  glyph.setAttribute('aria-label',art.title+' inscription tree');
  const chosen=state.modulations[art.id]||0;
  const keys=[{node:0,title:art.title,label:'◆',style:'left:50%;top:50%'}];
  art.modulations.forEach((mod,index)=>{
    const placement=[[18,46],[50,12],[82,46]][index];
    keys.push({node:index+1,title:mod.title,label:['◈','✦','⟐'][index],style:'left:'+placement[0]+'%;top:'+placement[1]+'%'});
  });
  if(chosen){
    for(let i=0;i<6;i++){
      const angle=Math.PI*(.14+i*.145);
      keys.push({node:i+4,title:art.tertiaries[i].title,label:(state.ranks[art.id]?.[i]||0)||'·',
        style:'left:'+(50+48*Math.cos(angle))+'%;top:'+(47+47*Math.sin(angle))+'%'});
    }
  }
  for(const key of keys){
    const control=cryptButton(key.label,()=>cryptSelect(art.id,key.node),'crypt-node'+(key.node>=4?' crypt-small':''),
      'node-'+key.node);
    control.style.cssText=key.style;
    control.setAttribute('aria-label',key.title);
    control.setAttribute('aria-pressed',String(ossuary.node===key.node));
    if(chosen===key.node&&chosen>0)control.classList.add('crypt-carved');
    glyph.append(control);
  }
  return glyph;
}

function cryptMachine(circuit){
  const machine=E('div','crypt-machine'+(circuit.aligned?' crypt-aligned':''));
  machine.dataset.cryptWheel='circuit:'+circuit.skill+':'+circuit.choice+':'+circuit.target.join(',');
  machine.setAttribute('aria-label','Three-ring soul circuit');
  machine.cryptAngles=circuit.rings.slice();
  for(let i=0;i<3;i++){
    const gear=E('div','crypt-gear gear-'+i);
    const target=E('div','crypt-gear-target');
    target.style.setProperty('--angle',circuit.target[i]*45+'deg');
    target.append(E('span','',ossuaryGlyphs[circuit.target[i]]));
    const ring=E('div','crypt-gear-turn');
    ring.style.setProperty('--angle',circuit.rings[i]*45+'deg');
    const turn=cryptButton('',event=>{
      if(!machine.classList.contains('crypt-dragged'))void cryptAction('turn',event.shiftKey?'ccw':'cw',i);
    },'crypt-ring-turn','gear-'+i);
    turn.addEventListener('contextmenu',event=>{event.preventDefault();void cryptAction('turn','ccw',i);});
    turn.append(E('span','',ossuaryGlyphs[circuit.rings[i]]));
    turn.setAttribute('aria-label','Turn '+ossuaryRings[i].toLowerCase()+' ring clockwise');
    ring.append(turn);
    add(gear,target,ring);
    machine.append(gear);
  }
  const crystal=cryptButton('◆',()=>cryptAction('seal'),'crypt-crystal','seal');
  crystal.setAttribute('aria-label','Seal the aligned inscription');
  crystal.disabled=!circuit.aligned;
  machine.append(crystal);
  cryptDragRings(machine);
  return machine;
}

function cryptDragRings(machine){
  let drag=null;
  const measure=event=>{
    const rect=machine.getBoundingClientRect();
    const x=event.clientX-(rect.left+rect.width/2), y=event.clientY-(rect.top+rect.height/2);
    return {angle:Math.atan2(y,x),radius:Math.hypot(x,y)/rect.width};
  };
  const paint=(index,steps)=>{
    for(let i=0;i<3;i++){
      const linked=i===index||index===0&&i===1?steps:index===2&&i===0?-steps:0;
      machine.querySelector('.gear-'+i+' .crypt-gear-turn').style.setProperty('--angle',(machine.cryptAngles[i]+linked)*45+'deg');
    }
  };
  machine.addEventListener('pointerdown',event=>{
    if(drag||ossuary.busy||event.button!==0||event.target.closest('.crypt-crystal'))return;
    const point=measure(event);
    const glyph=event.target.closest('.crypt-ring-turn');
    const distances=[.46,.302,.19].map(radius=>Math.abs(radius-point.radius));
    const index=glyph?Number(glyph.dataset.cryptFocus.slice(5)):distances.indexOf(Math.min(...distances));
    if(!glyph&&distances[index]>.065)return;
    machine.classList.remove('crypt-dragged');
    drag={id:event.pointerId,index,angle:point.angle,total:0,capture:event.target};
    event.target.setPointerCapture(event.pointerId);
  });
  machine.addEventListener('pointermove',event=>{
    if(!drag||drag.id!==event.pointerId)return;
    const {angle}=measure(event);
    const delta=angle-drag.angle;
    drag.angle=angle;
    drag.total=Math.max(-7*Math.PI/4,Math.min(7*Math.PI/4,drag.total+Math.atan2(Math.sin(delta),Math.cos(delta))));
    if(Math.abs(drag.total)>.065)machine.classList.add('crypt-dragged');
    if(machine.classList.contains('crypt-dragged')){
      machine.classList.add('crypt-grabbing');
      if(Math.abs(delta)>.008)cryptAudio.wheel(180);
      paint(drag.index,drag.total/(Math.PI/4));
    }
  });
  const finish=(event,commit)=>{
    if(!drag||drag.id!==event.pointerId)return;
    const {index,total}=drag;
    drag=null;
    machine.classList.remove('crypt-grabbing');
    cryptAudio.stop('wheel');
    const steps=commit?Math.round(total/(Math.PI/4)):0;
    paint(index,steps);
    if(steps)void cryptAction('turn',String(steps),index);
    setTimeout(()=>machine.classList.remove('crypt-dragged'),0);
  };
  machine.addEventListener('pointerup',event=>finish(event,true));
  machine.addEventListener('pointercancel',event=>finish(event,false));
  machine.addEventListener('lostpointercapture',event=>finish(event,false));
}

function cryptUpdateCircuit(next,gear,steps){
  const machine=content.querySelector('.crypt-machine:not(.crypt-wheel-leaving)');
  if(!machine)return;
  for(let i=0;i<3;i++){
    const offset=i===gear||gear===0&&i===1?steps:gear===2&&i===0?-steps:0;
    const expected=machine.cryptAngles[i]+offset;
    machine.cryptAngles[i]=next.rings[i]+8*Math.round((expected-next.rings[i])/8);
    const rotor=machine.querySelector('.gear-'+i+' .crypt-gear-turn');
    rotor.style.setProperty('--angle',machine.cryptAngles[i]*45+'deg');
    rotor.querySelector('button span').textContent=ossuaryGlyphs[next.rings[i]];
  }
  machine.classList.toggle('crypt-aligned',next.aligned);
  machine.querySelector('.crypt-crystal').disabled=!next.aligned;
  const panel=content.querySelector('.crypt-circuit-panel');
  if(panel){
    panel.querySelector('.crypt-panel-head p').textContent=cryptCircuitHint(next);
    [...panel.querySelectorAll('.crypt-gear-card')].forEach((card,index)=>{
      const current=next.rings[index],target=next.target[index];
      const glyph=card.querySelector('strong');
      card.classList.toggle('aligned',current===target);
      glyph.textContent=ossuaryGlyphs[current]+' → '+ossuaryGlyphs[target];
      glyph.setAttribute('aria-label','Position '+(current+1)+' of 8, target '+(target+1)+' of 8');
    });
  }
}

function cryptCircuitHint(circuit){
  return circuit.aligned?'The seals are aligned. Touch the crystal to bind the inscription.':
    'Grab a ring and drag it to its brass seal. The outer gear pulls the middle. The inner gear counterturns the outer.';
}

function cryptCircuitPanel(circuit,art){
  const panel=E('section','crypt-panel crypt-circuit-panel');
  const title=circuit.choice?art.modulations[circuit.choice-1].title:art.title;
  add(panel,add(E('header','crypt-panel-head'),add(E('div'),E('h3','',title),E('p','',cryptCircuitHint(circuit))),
    E('span','crypt-cost',circuit.cost+' '+circuit.echo+' '+(circuit.cost===1?'echo':'echoes'))));
  const controls=E('div','crypt-gears-list');
  for(let i=0;i<3;i++){
    const current=circuit.rings[i], target=circuit.target[i];
    const turn=cryptButton('↻',()=>cryptAction('turn','cw',i),'crypt-tiny','cw-'+i);
    turn.setAttribute('aria-label','Turn '+ossuaryRings[i].toLowerCase()+' ring clockwise');
    const reverse=cryptButton('↺',()=>cryptAction('turn','ccw',i),'crypt-tiny','ccw-'+i);
    reverse.setAttribute('aria-label','Turn '+ossuaryRings[i].toLowerCase()+' ring counterclockwise');
    const glyph=E('strong','',ossuaryGlyphs[current]+' → '+ossuaryGlyphs[target]);
    glyph.setAttribute('aria-label','Position '+(current+1)+' of 8, target '+(target+1)+' of 8');
    add(controls,add(E('div','crypt-gear-card'+(current===target?' aligned':'')),E('span','',ossuaryRings[i]),reverse,glyph,turn));
  }
  const release=cryptButton('Release circuit',()=>cryptAction('cancel'),'crypt-quiet','release');
  add(panel,controls,release);
  return panel;
}

function cryptReadout(state){
  const strip=E('div','crypt-readout');
  const meter=E('meter');meter.min=0;meter.max=100;meter.value=state.coherence;meter.setAttribute('aria-label','Coherence');
  strip.append(add(E('div'),E('small','','Coherence'),add(E('strong','',state.coherence+'% '),meter)));
  ossuaryEchoes.forEach((kind,index)=>strip.append(add(E('div','crypt-echo echo-'+index),E('small','',kind+' echoes'),E('strong','',state.echoes[index]))));
  return add(strip,add(E('div'),E('small','','Grave ink'),E('strong','',state.ink)),
    add(E('div'),E('small','','Sealed returns'),E('strong','',state.reserve+' / 2')));
}

function cryptArtDetail(state,design,art,bound,forceNode){
  const node=forceNode??ossuary.node;
  const owned=state.owned.includes('lich_'+art.id);
  const selected=state.modulations[art.id]||0;
  const index=design.skills.indexOf(art);
  const allowed=bound&&(art.path===''||state.ascendancy===art.path);
  const nearby=Boolean(state.vessel?.nearby);
  const panel=E('section','crypt-panel crypt-art-detail');
  const choice=node===0?art:node<4?art.modulations[node-1]:art.tertiaries[node-4];
  const heading=add(E('div'),E('h3','',choice?.title||art.title),E('p','',choice?.description||art.description));
  const head=add(E('header','crypt-panel-head'),heading);
  if(node<4){
    const echo=(index+node)%3, cost=node===0?1:2;
    const known=node===0?owned:node===selected;
    const ready=allowed&&nearby&&!state.circuit&&(node===0?!owned:owned&&!selected);
    if(known)head.append(E('span','crypt-cost','Inscribed'));
    else if(node>0&&selected)head.append(E('span','crypt-cost','Alternative modulation'));
    else{
      const inscription=cryptButton('Open circuit',()=>cryptAction('start',art.id,node),'crypt-gold','start-'+art.id+'-'+node);
      inscription.disabled=!ready||state.echoes[echo]<cost||ossuary.busy;
      const requirements=E('small','',cost+' '+ossuaryEchoes[echo]+' '+(cost===1?'echo':'echoes'));
      if(!nearby)requirements.textContent+=' · requires nearby vessel';
      else if(node>0&&!owned)requirements.textContent+=' · inscribe base art first';
      head.append(add(E('div','crypt-inscribe'),requirements,inscription));
    }
  }else{
    const ranks=state.ranks[art.id]||[0,0,0,0,0,0];
    const rank=ranks[node-4]||0, cost=rank+1;
    const invested=ranks.filter(Boolean).length;
    const train=cryptButton('Train · '+cost+' ink',()=>cryptAction('rank',art.id,node-4),'crypt-gold','train-'+art.id+'-'+(node-4));
    train.disabled=!allowed||!nearby||!selected||rank>=4||state.ink<cost||(invested>=2&&!rank)||ossuary.busy;
    head.append(add(E('div','crypt-inscribe'),E('small','',rank===4?'Mastered':rank+' / 4 · '+invested+' / 2 families'),rank<4?train:null));
  }
  panel.append(head);
  if(bound&&!state.vessel)panel.append(cryptButton('Prepare your phylactery',()=>{
    ossuary.view='vessel';cryptRedraw();
  },'crypt-quiet','prepare-vessel'));
  if(owned&&node===0)panel.append(E('p','crypt-tip','Equip this art from the Ability Wheel. Without Iron’s Spells, the default wheel and cast bindings are V and R.'));
  return panel;
}

function cryptVessel(state,design,bound){
  const panel=E('section','crypt-panel crypt-vessel');
  add(panel,E('h3','','Phylactery'),E('p','','Set a soul lantern on chiseled deepslate. Look at the structure, then open the Ledger and bind it.'));
  const vessel=state.vessel;
  const bind=cryptButton(vessel?'Bind current structure':'Bind phylactery',()=>cryptAction('anchor'),'crypt-gold','anchor');
  bind.disabled=!bound||ossuary.busy;
  const location=vessel?vessel.x+' / '+vessel.y+' / '+vessel.z+' · '+vessel.dimension.split(':').pop():'No phylactery bound';
  const detail=vessel?(vessel.nearby?'Within inscription range.':vessel.intact?'Away from vessel.':'Vessel out of reach or structure damaged.'):'The first binding grants one Fierce echo for Ossuary.';
  const anchor=add(E('div','crypt-vessel-card'),E('h4','','Anchor'),E('strong','',location),E('p','',detail),bind);
  const reserve=cryptButton('Seal one return',()=>cryptAction('reserve'),'crypt-gold','reserve');
  reserve.disabled=!bound||!vessel?.nearby||state.reserve>=2||state.echoes.some(n=>n<1)||ossuary.busy;
  const returns=add(E('div','crypt-vessel-card'),E('h4','','Reformation'),E('p','','Seal one Fierce, Still and Hollow echo. On death, a prepared return reforms you at the vessel if its structure and footing hold. Your dropped gear stays where you fell.'),reserve);
  const finishes=add(E('div','crypt-finishes'),E('h4','','Vessel finish'));
  for(const finish of design.finishes){
    const control=cryptButton(finish.title,()=>cryptAction('finish',finish.id),'crypt-finish','finish-'+finish.id);
    control.style.setProperty('--finish',finish.color);
    control.disabled=!bound||ossuary.busy;
    control.setAttribute('aria-pressed',String(state.finish===finish.id));
    finishes.append(control);
  }
  const shelf=add(E('section','crypt-shelf'),E('h4','','Artifact alcoves'),
    E('p','','Hold an Echo Shard, Heart of the Sea, or Recovery Compass in your main hand. Use an alcove here or right-click your phylactery to display it. Crouch and right-click with an empty hand to retrieve the last artifact.'));
  const alcoves=E('div','crypt-columns');
  for(let i=0;i<2;i++){
    const stored=state.shelf?.[i];
    const action=cryptButton(stored?'Retrieve artifact':'Display held artifact',()=>cryptAction(stored?'retrieve':'display','',i),'crypt-gold','shelf-'+i);
    action.disabled=!bound||!vessel?.nearby||ossuary.busy||(!stored&&!state.offered);
    alcoves.append(add(E('div','crypt-vessel-card'),E('h4','',stored?.name||'Empty alcove'),
      E('p','',stored?.effect||state.offered?.effect||'Awaiting an artifact.'),action));
  }
  shelf.append(alcoves);
  return add(panel,add(E('div','crypt-columns'),anchor,returns),shelf,finishes);
}

function cryptPaths(state,design,bound){
  const panel=E('section','crypt-panel crypt-paths');
  const nav=E('nav','crypt-path-switch');nav.setAttribute('aria-label','Lich Ascendancies');
  const path=design.paths.find(entry=>entry.id===ossuary.path)||design.paths.find(entry=>entry.id===state.ascendancy)||design.paths[0];
  const ready=design.skills.filter(art=>!art.path).every(art=>state.owned.includes('lich_'+art.id))
    &&design.skills.filter(art=>!art.path&&state.modulations[art.id]).length>=2;
  for(const entry of design.paths){
    const tab=cryptButton(entry.title,()=>{ossuary.path=entry.id;cryptRedraw();},'crypt-tab','path-'+entry.id);
    tab.setAttribute('aria-pressed',String(path.id===entry.id));nav.append(tab);
  }
  add(panel,E('h3','','Ascendancy'),E('p','','Inscribe all five core arts and two modulations to swear one path.'),nav);
  const head=add(E('div','crypt-panel-head'),add(E('div'),E('h4','',path.title),E('p','',path.description)));
  if(!state.ascendancy){
    const swear=cryptButton('Swear this path',async()=>{
      if(await ledgerConfirm('Swear to '+path.title+' as your exclusive Ascendancy?'))void cryptAction('path',path.id);
    },'crypt-gold','swear');
    swear.disabled=!bound||!ready||!state.vessel?.nearby||ossuary.busy;
    head.append(swear);
  }else if(state.ascendancy===path.id)head.append(E('strong','crypt-cost','Sworn path'));
  panel.append(head);
  for(const id of path.skills){
    const art=design.skills.find(entry=>entry.id===id);
    const detail=E('details','crypt-path-art');
    detail.append(E('summary','',art.title));
    detail.append(E('p','',art.description));
    const open=cryptButton('View in the armillary',()=>{
      ossuary.view='armillary';ossuary.skill=id;ossuary.node=0;cryptRedraw();
    },'crypt-quiet','view-art-'+id);
    open.disabled=Boolean(state.circuit);
    detail.append(open);
    panel.append(detail);
  }
  return panel;
}

function cryptJournal(state){
  const panel=E('section','crypt-panel crypt-journal');
  add(panel,E('h3','','Field Journal'),E('p','','Crouch over an echo before it dissipates. Hunt a living hostile for Fierce, a wild animal for Still, or an undead hostile for Hollow. Each recovery also grants grave ink.'));
  if(!state.journal.length)panel.append(E('p','','Your inscriptions and recovered echoes will be recorded here.'));
  for(const note of state.journal)add(panel,add(E('article','crypt-entry'),E('h4','',note.title),E('p','',note.text)));
  return panel;
}
