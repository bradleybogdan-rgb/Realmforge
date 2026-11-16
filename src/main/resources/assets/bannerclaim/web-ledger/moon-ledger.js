'use strict';

const moonLedger = {view:'rites', skill:'', node:'base', armed:false, branch:1, reveal:false, path:'', notice:'', failed:false, busy:false, audio:null, sound:false, exercise:0};
const moonViews = {rites:'Moon Rites', range:'Home Range', paths:'Ascendancy', shape:'Beast Shape'};
// All positions are percentages of the matching painted scene or the sky above it.
const moonStones = {
  read_sign:{name:'Trailhead', box:[1,73,13,11], edge:'0 89%, 8% 48%, 34% 15%, 56% 4%, 80% 17%, 95% 43%, 100% 89%, 62% 100%', beam:[8.5,74], hue:'175 226 222'},
  clawwork:{name:'Riven Crag', box:[19,61,13.5,23], edge:'0 94%, 19% 48%, 38% 15%, 47% 3%, 58% 9%, 67% 16%, 73% 18%, 91% 57%, 100% 95%', beam:[26,63], hue:'245 187 146'},
  transform:{name:'Moon Arch', box:[45.5,57.5,9,25.5], edge:'0 98%, 12% 66%, 23% 34%, 30% 17%, 48% 8%, 63% 2%, 77% 11%, 88% 41%, 100% 98%', beam:[50.5,59], hue:'165 229 255'},
  mark_territory:{name:'Boundary Stone', box:[67.5,57,10,29], edge:'0 97%, 13% 67%, 32% 28%, 50% 7%, 88% 1%, 94% 5%, 90% 30%, 79% 63%, 68% 93%', beam:[75,59], hue:'180 224 174'},
  howl:{name:'Echo Cairn', box:[83.5,65,14.5,19], edge:'0 98%, 13% 83%, 16% 72%, 26% 66%, 33% 50%, 39% 39%, 35% 31%, 47% 17%, 44% 9%, 54% 1%, 67% 3%, 72% 10%, 68% 17%, 83% 28%, 78% 36%, 94% 59%, 90% 65%, 100% 94%', beam:[91,66], hue:'215 194 250'}
};

const moonConstellations = {
  read_sign:{name:'The Winding Trail', tile:[0,0], anchors:[[18,29],[50,20],[81,29]]},
  clawwork:{name:'The Riven Claw', tile:[2,0], anchors:[[18,22],[50,30],[81,22]]},
  transform:{name:'The Howling Wolf', tile:[1,0], anchors:[[19,30],[50,19],[80,30]]},
  mark_territory:{name:'The Ring of Stones', tile:[0,1], anchors:[[18,27],[50,17],[81,27]]},
  howl:{name:'The Echo', tile:[1,1], anchors:[[18,26],[50,32],[81,26]]}
};
const moonStarOffsets = [[-8,-8],[0,-10],[8,-8],[-8,8],[0,10],[8,8]];
const moonPhases = [
  ['Full Moon','Look up at the trail stones. A shifted beast carries its presence farthest.'],
  ['Waning Gibbous','Follow the stone line and keep cover within reach.'],
  ['Last Quarter','The trail tightens as the moon wanes.'],
  ['Waning Crescent','Read your route before committing to a long chase.'],
  ['New Moon','Crouch to read close-set trail stones. Your presence carries the shortest distance.'],
  ['Waxing Crescent','The stones spread as the moon returns.'],
  ['First Quarter','Sprint through the intermediate trail stones.'],
  ['Waxing Gibbous','A wide trail and a strong beast presence.']
];
const moonExercises = [
  {clue:'Fresh tracks point east. Ferns are bent eastward and the mud has yet to settle.', options:['Take the eastern trail','Search west'], correct:0},
  {clue:'The tracks cross a stream. Across the water, the right bank has a fresh scrape and wet stones.', options:['Follow the dry left bank','Check the right bank'], correct:1},
  {clue:'You see the quarry facing away. A broken line of brush will hide your approach.', options:['Use the brush to reach its flank','Sprint into the open'], correct:0}
];

function moonSound(kind='select') {
  if(!moonLedger.sound)return;
  const Audio=window.AudioContext||window.webkitAudioContext;
  if(!Audio)return;
  try {
    const ctx=moonLedger.audio ||= new Audio();
    if(ctx.state==='suspended')void ctx.resume().catch(()=>{});
    const notes=kind==='error'?[174,130]:kind==='ready'?[293,440,586]:[392,523];
    notes.forEach((frequency,index)=>{
      const start=ctx.currentTime+.075*index, oscillator=ctx.createOscillator(), gain=ctx.createGain();
      oscillator.type=index===0?'sine':'triangle';oscillator.frequency.setValueAtTime(frequency,start);
      gain.gain.setValueAtTime(.0001,start);gain.gain.exponentialRampToValueAtTime(.035,start+.025);
      gain.gain.exponentialRampToValueAtTime(.0001,start+.32);
      oscillator.connect(gain);gain.connect(ctx.destination);oscillator.start(start);oscillator.stop(start+.34);
    });
  } catch(error) {console.debug('Moon Ledger audio unavailable',error);}
}

function moonButton(title,callback,cls='',selected) {
  const button=btn(title,callback,'moon-button '+cls);
  if(selected!==undefined)button.setAttribute('aria-pressed',String(selected));
  return button;
}

function moonRedraw() {
  if(activeTab!=='ascendancy'||openCalling!=='lycanthrope'||pactCategory!=='callings')return;
  const previous=content.querySelector('.moon-page');
  const focus=previous?.contains(document.activeElement)?document.activeElement.dataset.moonFocus:null;
  if(previous)previous.replaceWith(renderMoonLedger());
  else render();
  if(focus)content.querySelector('[data-moon-focus="'+focus+'"]')?.focus({preventScroll:true});
}

async function moonAction(operation,value='',choice=0) {
  if(moonLedger.busy)return;
  moonLedger.busy=true;
  moonLedger.notice='Waiting for the world…';
  moonLedger.failed=false;
  moonRedraw();
  try {
    const result=await request('/api/action',{type:'lycan',operation,value,choice});
    moonLedger.notice=result.message||'Saved.';
    world=await request('/api/state');
    moonSound('ready');
  } catch(error) {
    moonLedger.failed=true;
    moonLedger.notice=error.message;
    moonSound('error');
  } finally {
    moonLedger.busy=false;
    moonRedraw();
  }
}

function moonFocus(button,id) {
  button.dataset.moonFocus=id;
  return button;
}

function moonSwitch(view) {
  moonLedger.view=view;
  moonSound();
  moonRedraw();
  content.querySelector('[data-moon-focus="view-'+view+'"]')?.focus({preventScroll:true});
}

function renderMoonLedger() {
  const state=world?.lycanthrope, design=world?.lycanDesign;
  const root=E('article','moon-page');
  const bar=E('div','moon-topbar');
  const back=window.__RF_MOON_PREVIEW
    ?moonButton('↺ Reset sample',()=>location.reload(),'moon-quiet')
    :moonButton('← All callings',()=>{openCalling='';render();content.querySelector('.calling-card[data-calling=lycanthrope]')?.focus();},'moon-quiet');
  const sound=moonFocus(moonButton(moonLedger.sound?'Sound on':'Sound off',()=>{
    moonLedger.sound=!moonLedger.sound;
    moonSound();
    moonRedraw();
  },'moon-quiet',moonLedger.sound),'sound');
  add(bar,back,sound);
  root.append(bar);
  if(!state||!design)return add(root,E('p','moon-notice','Waiting for the world to send Lycanthrope data.'));
  const bound=state.primary==='lycanthrope';
  const hero=E('header','moon-hero');
  const img=E('img','moon-landscape');
  img.src=window.__RF_PREVIEW_IMAGES?.moon||'./calling-art/moonrange.png';
  img.alt='';
  img.decoding='async';
  const shade=E('div','moon-shade');shade.setAttribute('aria-hidden','true');
  const phase=moonPhases[state.phaseIndex]||moonPhases[0];
  const orbit=E('div','moon-orbit phase-'+state.phaseIndex);
  orbit.setAttribute('aria-hidden','true');
  const heading=add(E('div','moon-heading'),E('span','moon-kicker','The Moon Ledger'),E('h2','','Lycanthrope'),
    E('p','','Read the ground by day. Take the shape of the hunt after dusk.'));
  const celestial=add(E('div','moon-celestial'),orbit,add(E('div'),E('strong','',phase[0]),E('small','',state.night?'Night · shifting possible':'Day · human shape')));
  celestial.title=phase[1];
  add(hero,img,shade,E('div','moon-mist'),heading,celestial);
  hero.classList.add('moon-short');
  root.style.setProperty('--moon-scene','url('+img.src+')');
  root.append(moonLedger.view==='rites'?moonRiteScene(design,state,bound,phase):hero);

  if(bound) {
    const details=E('div','moon-status');
    const form=state.form?(design.forms.find(f=>f.id===state.lineage)?.title||'Beast'):'Human';
    const breath=E('meter');breath.min=0;breath.max=100;breath.value=state.stamina;breath.setAttribute('aria-label','Breath');
    add(details,add(E('div'),E('small','','Shape'),E('strong','',form)),
      add(E('div'),E('small','','Breath'),add(E('strong','moon-breath'),breath,E('span','',state.stamina+'%'))),
      add(E('div'),E('small','','Hunt marks'),E('strong','',state.marks)),
      add(E('div'),E('small','','Rites completed'),E('strong','',state.rites)));
    root.append(details);
  } else {
    const intro=add(E('div','moon-enroll'),add(E('div'),E('h3','',state.primary?'Calling already bound':'Awaken your calling'),
      E('p','',state.primary?'You can browse the Moon Ledger and rehearse reading signs.':'Bind Lycanthrope to unlock the rites and begin keeping a record of your hunts.')));
    if(!state.primary) {
      const choose=moonFocus(moonButton('Bind Lycanthrope',async()=>{
        if(await ledgerConfirm('Bind Lycanthrope as your primary calling?'))void moonAction('choose');
      },'moon-primary'),'enroll');
      choose.disabled=moonLedger.busy;
      intro.append(choose);
    }
    root.append(intro);
  }

  const nav=E('nav','moon-nav');nav.setAttribute('aria-label','Lycanthrope pages');
  for(const [id,name] of Object.entries(moonViews))
    nav.append(moonFocus(moonButton(name,()=>moonSwitch(id),'moon-tab',moonLedger.view===id),'view-'+id));
  root.append(nav);
  const notice=E('p','moon-notice'+(moonLedger.failed?' moon-error':''),moonLedger.notice);
  notice.setAttribute('role','status');
  if(moonLedger.notice)root.append(notice);
  if(state.trial)root.append(moonTrial(state.trial,design));
  const panel=E('section','moon-content');
  if(moonLedger.view==='range')moonRange(panel,state,phase);
  else if(moonLedger.view==='paths')moonPaths(panel,state,design,bound);
  else if(moonLedger.view==='shape')moonShape(panel,state,design,bound);
  else if(moonLedger.skill==='read_sign')panel.append(moonRehearsal());
  if(panel.children.length)root.append(panel);
  return root;
}

function moonRiteScene(design,state,bound,phase) {
  const scene=E('section','moon-rite-scene');
  const stage=E('div','moon-rite-stage');
  scene.setAttribute('aria-label','Moon Rites constellation');
  const art=window.__RF_PREVIEW_IMAGES?.moonRites||'./calling-art/moon-rites.png';
  const landscape=E('img','moon-rite-painting');
  landscape.src=art;
  landscape.alt='';
  scene.style.setProperty('--rite-art','url('+art+')');
  const ground=add(E('div','moon-rite-ground'),landscape);
  const caption=add(E('div','moon-rite-heading'),E('h2','','Moon Ledger'));
  const detail=E('div','moon-star-detail');
  detail.setAttribute('role','status');
  const skill=design.skills.find(entry=>entry.id===moonLedger.skill&&!entry.path);
  const show=(title,description,guide='')=>detail.replaceChildren(E('strong','',title),E('span','',description),guide?E('small','',guide):'');
  scene.append(stage);
  const moonLabel=E('span','moon-rite-phase',phase[0]+' · '+(state.night?'Night':'Day'));
  moonLabel.title=phase[1];
  add(stage,ground,caption,moonLabel);
  for(const [id,stone] of Object.entries(moonStones)) {
    const artSkill=design.skills.find(entry=>entry.id===id);
    const [x,y,width,height]=stone.box;
    const frame=E('div','moon-rite-stone-frame');
    frame.style.cssText='left:'+x+'%;top:'+y+'%;width:'+width+'%;height:'+height+'%;--rite-glow:'+stone.hue;
    const active=skill?.id===id;
    const control=moonFocus(moonButton('',()=>{
      moonLedger.skill=active?'':id;
      moonLedger.node='base';
      moonLedger.armed=false;
      moonLedger.branch=state.modulations[id]||1;
      moonLedger.reveal=!active;
      moonSound('ready');
      moonRedraw();
    },'moon-rite-stone',active),'stone-'+id);
    control.style.clipPath='polygon('+stone.edge+')';
    control.style.backgroundSize=(10000/width)+'% '+(10000/height)+'%';
    control.style.backgroundPosition=(100*x/(100-width))+'% '+(100*y/(100-height))+'%';
    control.setAttribute('aria-label',artSkill.title+' · '+stone.name);
    control.setAttribute('aria-expanded',String(active));
    for(const event of ['pointerenter','focus'])control.addEventListener(event,()=>show(artSkill.title,stone.name,active?'Select a star to inspect it.':'Select the stone to reveal its constellation.'));
    frame.append(control);
    ground.append(frame);
  }
  if(!skill) {
    show('Moon Rites','Choose a standing stone to reveal its constellation.');
    return add(scene,detail);
  }
  const stone=moonStones[skill.id], chart=moonConstellations[skill.id];
  const sky=E('div','moon-rite-sky');
  sky.style.setProperty('--rite-glow',stone.hue);
  if(moonLedger.reveal)stage.classList.add('moon-awakening');
  moonLedger.reveal=false;
  const beam=E('div','moon-rite-beam');
  beam.style.cssText='left:'+stone.beam[0]+'%;--beam-foot:'+(1-stone.beam[1]/100)+';--rite-glow:'+stone.hue;
  for(let i=0;i<8;i++){
    const mote=E('i','moon-beam-mote');
    mote.style.cssText='left:'+(27+(i*17)%49)+'%;--delay:'+(i*.23)+'s;--drift:'+((i%2?1:-1)*(5+i))+'px';
    beam.append(mote);
  }
  const apparition=E('div','moon-constellation-art');
  const atlas=window.__RF_PREVIEW_IMAGES?.moonConstellations||'./calling-art/moon-constellations-outline.png';
  const contour=E('span','moon-constellation-contour');
  contour.style.maskImage='url('+atlas+')';
  contour.style.maskPosition=(chart.tile[0]*50)+'% '+(chart.tile[1]*100)+'%';
  apparition.append(contour);
  apparition.setAttribute('aria-hidden','true');
  add(stage,beam,apparition);
  const figure=E('canvas','moon-rite-lines');
  figure.width=1600;figure.height=900;
  figure.setAttribute('aria-hidden','true');
  sky.append(figure);

  const nodes=moonRiteNodes(skill,state,bound,chart);
  const selected=nodes.find(node=>node.id===moonLedger.node)||nodes[0];
  const describe=node=>show(node.title,node.description,node.action
    ?node.status+' '+(node.id===selected.id&&moonLedger.armed?'Select this star again to '+node.action.label+'.':'Select this star to inspect it.')
    :node.status);
  const restore=()=>describe(selected);
  const ctx=figure.getContext('2d');
  if(ctx) {
    // Each modulation owns its own patch of sky. Connect its six stars directly
    // to their hub so each spoke meets another only at the shared center.
    for(const [index,[x,y]] of chart.anchors.entries()) {
      const focused=index+1===moonLedger.branch;
      ctx.lineWidth=focused?1.8:1.15;
      ctx.strokeStyle='rgb('+stone.hue+(focused?' / .52)':' / .28)');
      ctx.beginPath();
      for(const [dx,dy] of moonStarOffsets) {
        ctx.moveTo(x*16,y*9);
        ctx.lineTo((x+dx)*16,(y+dy)*9);
      }
      ctx.stroke();
    }
  }

  for(const node of nodes) {
    const current=node.id===selected.id;
    const focusId='sky-'+node.id;
    const control=moonFocus(moonButton('',()=>{
      if(current&&moonLedger.armed&&node.action&&!moonLedger.busy){
        moonLedger.armed=false;
        void moonAction(node.action.operation,skill.id,node.action.index);
        return;
      }
      moonLedger.node=node.id;
      moonLedger.armed=true;
      if(node.branch)moonLedger.branch=node.branch;
      moonSound();
      moonRedraw();
    },'moon-star moon-star-'+node.kind+(node.branch&&node.branch!==moonLedger.branch?' moon-star-distant':''),current),focusId);
    control.style.cssText='left:'+node.point[0]+'%;top:'+node.point[1]+'%';
    control.setAttribute('aria-label',node.title+(node.status?' · '+node.status:''));
    control.append(E('span','moon-star-light'));
    if(node.kind!=='tertiary')control.append(E('span','moon-star-label',node.kind==='base'?skill.title:node.title));
    if(node.rank)control.append(E('span','moon-star-rank',node.rank));
    for(const event of ['pointerenter','focus'])control.addEventListener(event,()=>describe(node));
    for(const event of ['pointerleave','blur'])control.addEventListener(event,restore);
    sky.append(control);
  }
  caption.append(E('p','',chart.name));
  restore();
  stage.append(sky);
  return add(scene,detail);
}

function moonRiteNodes(skill,state,bound,chart) {
  const owned=state.owned.includes('lycan_'+skill.id);
  const chosen=state.modulations[skill.id]||0;
  const ranks=state.ranks[skill.id]||[0,0,0,0,0,0];
  const families=ranks.filter(Boolean).length;
  const ready=bound&&!state.trial&&!moonLedger.busy;
  const trial=(index,label)=>({operation:'trial',index,label});
  const status=moonLedger.busy?'Waiting for the world.':state.trial?'A rite is already in progress.':'Bind Lycanthrope to begin rites.';
  const nodes=[{id:'base',kind:'base',point:[50,48],title:skill.title,description:skill.description,
    status:owned?'Base rite complete. Equip the art from your Ability Wheel.':ready?'Base rite available.':status,
    action:!owned&&ready?trial(0,'begin the base rite'):null}];
  for(const [index,modulation] of skill.modulations.entries()) {
    const branch=index+1, anchor=chart.anchors[index];
    nodes.push({id:'mod-'+branch,kind:'mod',branch,point:anchor,...modulation,
      status:chosen===branch?'Your chosen modulation.':chosen?'Alternative modulation.':!owned?'Complete the base rite first.':ready?'Modulation rite available.':status,
      action:owned&&!chosen&&ready?trial(branch,'begin this modulation rite'):null});
    for(const [family,tertiary] of skill.tertiaries.entries()) {
      const [dx,dy]=moonStarOffsets[family], rank=chosen===branch?ranks[family]:0;
      const cost=rank+1;
      const reason=chosen!==branch?'Learn this modulation to train its stars.':rank>=4?'Mastered · 4 of 4 ranks.':
        families>=2&&!rank?'Two tertiary families are already selected.':state.marks<cost?'Requires '+cost+' hunt marks.':
        'Rank '+rank+' of 4 · Next rank costs '+cost+' '+(cost===1?'mark.':'marks.');
      const available=bound&&!moonLedger.busy&&chosen===branch&&rank<4&&(rank>0||families<2)&&state.marks>=cost;
      nodes.push({id:'rank-'+branch+'-'+family,kind:'tertiary',branch,point:[anchor[0]+dx,anchor[1]+dy],...tertiary,
        rank,status:reason,action:available?{operation:'rank',index:family,label:'train for '+cost+' '+(cost===1?'mark':'marks')}:null});
    }
  }
  return nodes;
}

function moonTrial(trial,design) {
  const panel=E('aside','moon-trial');
  const skill=design.skills.find(entry=>entry.id===trial.skill);
  const pips=E('div','moon-trial-pips');
  pips.setAttribute('aria-label',trial.step+' of '+trial.total+' stations reached');
  for(let i=0;i<trial.total;i++)pips.append(E('span',i<trial.step?'complete':''));
  const title=trial.modulation?skill?.modulations[trial.modulation-1]?.title:skill?.title;
  const cancel=moonFocus(moonButton('Put rite aside',()=>moonAction('cancel'),'moon-quiet'),'cancel');
  cancel.disabled=moonLedger.busy;
  const sync=moonFocus(moonButton('Refresh',()=>refresh(true),'moon-quiet'),'sync-trial');
  add(panel,add(E('div'),E('span','moon-kicker','Rite in progress'),E('h3','',title||'Moon rite'),pips),
    add(E('div'),E('p','',trial.instruction),E('small','','Close the Ledger and follow the silver sparks in Minecraft.')),
    add(E('div','moon-actions'),sync,cancel));
  return panel;
}

function moonArt(skill,state,bound,location) {
  const owned=state.owned.includes('lycan_'+skill.id), selected=state.modulations[skill.id]||0;
  const ranks=state.ranks[skill.id]||[0,0,0,0,0,0];
  const invested=ranks.filter(Boolean).length;
  const panel=E('section','moon-art');
  const head=add(E('header','moon-detail-head'),add(E('div'),E('span','moon-kicker',location),E('h3','',skill.title),
    E('p','',skill.description)));
  if(!owned) {
    const begin=moonFocus(moonButton('Begin base rite',()=>moonAction('trial',skill.id,0),'moon-primary'),'base-'+skill.id);
    begin.disabled=!bound||Boolean(state.trial)||moonLedger.busy;
    head.append(begin);
  } else head.append(E('strong','moon-complete','✓ Base rite complete'));
  panel.append(head);
  if(owned){
    const controls=add(E('details','moon-controls'),E('summary','','Equip this art'),
      E('p','','Open the Ability Wheel and right-click a slot to cycle through your learned arts. Select the slot, then use your Cast binding. Defaults without Iron’s Spells are V and R.'));
    panel.append(controls);
  }
  const mods=E('div','moon-cards moon-modulations');
  skill.modulations.forEach((entry,index)=>{
    const choice=index+1;
    const card=add(E('article','moon-card'+(selected===choice?' chosen':'')),
      E('h5','',entry.title),E('p','',entry.description));
    if(selected===choice)card.append(E('strong','moon-complete','✓ Your modulation'));
    else if(!selected){
      const button=moonFocus(moonButton('Begin rite',()=>moonAction('trial',skill.id,choice),'moon-secondary'),'mod-'+skill.id+'-'+choice);
      button.disabled=!bound||!owned||Boolean(state.trial)||moonLedger.busy;
      card.append(button);
    } else card.append(E('small','moon-muted','Alternative modulation'));
    mods.append(card);
  });
  add(panel,add(E('div','moon-label-row'),E('h4','','Modulations'),E('small','','Complete one rite to specialize.')),mods);

  const tiers=E('div','moon-cards moon-tertiaries');
  skill.tertiaries.forEach((entry,index)=>{
    const level=ranks[index]||0;
    const meter=E('div','moon-rank');
    meter.setAttribute('aria-label',level+' of 4 ranks');
    for(let i=0;i<4;i++)meter.append(E('span',i<level?'complete':''));
    const card=add(E('article','moon-card'+(level?' chosen':'')),add(E('header'),E('h5','',entry.title),meter),E('p','',entry.description));
    if(level===4)card.append(E('strong','moon-complete','Mastered'));
    else {
      const rank=moonFocus(moonButton('Train · '+(level+1)+' '+(level?'marks':'mark'),()=>moonAction('rank',skill.id,index),'moon-secondary'),'rank-'+skill.id+'-'+index);
      rank.disabled=!bound||!selected||state.marks<level+1||(invested>=2&&!level)||moonLedger.busy;
      card.append(rank);
    }
    tiers.append(card);
  });
  return add(panel,add(E('div','moon-label-row'),E('h4','','Tertiaries'),E('small','',invested+' of 2 families · four ranks each')),tiers);
}

function moonRange(panel,state,phase) {
  const heading=add(E('div','moon-detail-head'),add(E('div'),E('span','moon-kicker','Field journal'),E('h3','','Home Range'),
    E('p','',state.fieldNote||phase[1])),moonFocus(moonButton('Refresh signs',()=>refresh(true),'moon-secondary'),'sync-range'));
  const cols=E('div','moon-cards moon-range-columns');
  const marks=add(E('section','moon-card'),E('h4','','Boundary marks'));
  if(!state.range.length)marks.append(E('p','','Use Mark Territory to leave a marker and watch for passing animals.'));
  const signals=add(E('section','moon-card'),E('h4','','Recent signs'));
  if(!state.signs.length)signals.append(E('p','','Cast Read Sign where animals or monsters have crossed recently.'));
  for(const mark of state.range){
    const place=String(mark.dimension).split(':').pop().replaceAll('_',' ');
    marks.append(add(E('div','moon-log-entry'),E('strong','',mark.x+' / '+mark.y+' / '+mark.z+' · '+place),
      E('span','',mark.passages+' passages'+(mark.latest?' · '+mark.latest:''))));
  }
  for(const sign of state.signs)signals.append(add(E('div','moon-log-entry'),E('strong','',sign.creature+' · '+sign.direction),
    E('span','',(sign.faint?'Faint · ':'Fresh · ')+Math.max(0,sign.age)+'s ago')));
  add(cols,marks,signals);
  add(panel,heading,cols);
  const journal=add(E('section','moon-journal'),E('h4','','Recorded deeds'));
  if(!state.journal.length)journal.append(E('p','','Awaken your calling to start the journal.'));
  else for(const note of state.journal)journal.append(add(E('div','moon-log-entry'),
    E('strong','',note.kind),E('span','',note.text),E('small','','Day '+(note.day+1))));
  panel.append(journal);
}

function moonPaths(panel,state,design,bound) {
  const core=design.skills.filter(entry=>!entry.path);
  const rites=core.filter(skill=>state.owned.includes('lycan_'+skill.id)).length;
  const mods=core.filter(skill=>state.modulations[skill.id]>0).length;
  const canBind=bound&&rites===core.length&&mods>=2&&!state.ascendancy;
  const selected=design.paths.find(path=>path.id===state.ascendancy);
  const path=design.paths.find(entry=>entry.id===moonLedger.path)||selected||design.paths[0];
  panel.append(add(E('header','moon-detail-head'),add(E('div'),E('span','moon-kicker','Swear one path'),
    E('h3','','Ascendancy'),E('p','',selected?'You have sworn to '+selected.title+'.':'Complete the five core rites and two modulation rites to swear one path.')),
    E('strong','moon-complete',rites+' / '+core.length+' core · '+Math.min(2,mods)+' / 2 modulations')));
  const nav=E('nav','moon-cards moon-paths');nav.setAttribute('aria-label','Ascendancy paths');
  for(const entry of design.paths){
    const button=moonFocus(moonButton(entry.title,()=>{
      moonLedger.path=entry.id;
      moonSound();
      moonRedraw();
    },'moon-path',entry.id===path.id),'path-'+entry.id);
    if(entry.id===state.ascendancy)button.classList.add('moon-earned');
    nav.append(button);
  }
  panel.append(nav);
  const detail=add(E('div','moon-path-detail'),add(E('div'),E('h4','',path.title),E('p','',path.description)));
  if(canBind)detail.append(moonFocus(moonButton('Swear this path',async()=>{
    if(await ledgerConfirm('Swear to '+path.title+' as your exclusive Ascendancy?'))void moonAction('path',path.id);
  },'moon-primary'),'bind-path'));
  panel.append(detail);
  for(const id of path.skills) {
    const skill=design.skills.find(entry=>entry.id===id);
    const accordion=E('details','moon-path-art');
    accordion.open=moonExpandedArts.has(id);
    accordion.addEventListener('toggle',()=>{if(accordion.open)moonExpandedArts.add(id);else moonExpandedArts.delete(id);});
    add(accordion,E('summary','',skill.title),moonArt(skill,state,bound&&state.ascendancy===path.id,path.title));
    panel.append(accordion);
  }
}

const moonExpandedArts=new Set();
function moonShape(panel,state,design,bound) {
  panel.append(add(E('header','moon-detail-head'),add(E('div'),E('span','moon-kicker','Lineage and pelt'),E('h3','','Beast Shape'),
    E('p','','Bind a lineage while human. Transform and its modulations use the lineage you choose.'))));
  const glyphs={wolf:'⌁',bear:'⬟',lynx:'◇'};
  const forms=E('div','moon-cards moon-forms');
  for(const form of design.forms){
    const current=state.lineage===form.id;
    const button=moonFocus(moonButton(current?'Bound lineage':'Bind '+form.title,()=>moonAction('lineage',form.id),'moon-secondary',current),'form-'+form.id);
    button.disabled=!bound||current||state.form!==0||moonLedger.busy;
    forms.append(add(E('article','moon-card moon-form moon-form-'+form.id+(current?' chosen':'')),
      E('span','moon-form-glyph',glyphs[form.id]),E('h4','',form.title),E('p','',form.description),button));
  }
  panel.append(forms);
  const coats=E('div','moon-cards moon-coats');
  for(const coat of design.coats){
    const button=moonFocus(moonButton(coat.title,()=>moonAction('coat',coat.id),'moon-swatch',state.coat===coat.id),'coat-'+coat.id);
    button.disabled=!bound||state.coat===coat.id||moonLedger.busy;
    const sample=E('span','moon-coat-sample');sample.style.setProperty('--pelt',coat.color);sample.setAttribute('aria-hidden','true');
    button.prepend(sample);
    coats.append(button);
  }
  add(panel,add(E('div','moon-label-row'),E('h4','','Pelt'),E('small','','Visible to nearby players')),coats);
}

function moonRehearsal(){
  const exercise=moonExercises[moonLedger.exercise];
  const root=E('details','moon-rehearsal');
  root.open=moonLedger.rehearsalOpen||false;
  root.addEventListener('toggle',()=>{moonLedger.rehearsalOpen=root.open;});
  root.append(E('summary','','Rehearse a trail'));
  const row=E('div','moon-exercise');
  row.append(E('p','',exercise?exercise.clue:'Trail complete. Practice these cues in your world to earn your first rite.'));
  if(moonLedger.exerciseNote)row.append(E('strong','moon-complete',moonLedger.exerciseNote));
  const actions=E('div','moon-actions');
  if(exercise)exercise.options.forEach((label,index)=>{
    actions.append(moonButton(label,()=>{
      if(index===exercise.correct){moonLedger.exercise++;moonLedger.exerciseNote='Sign read correctly.';moonSound('ready');}
      else {moonLedger.exerciseNote='Look again at the freshest evidence.';moonSound('error');}
      moonRedraw();
      content.querySelector('.moon-rehearsal summary')?.focus({preventScroll:true});
    },'moon-secondary'));
  });
  else actions.append(moonButton('Run it again',()=>{
    moonLedger.exercise=0;moonLedger.exerciseNote='';moonRedraw();
  },'moon-secondary'));
  add(root,add(row,actions));
  return root;
}
