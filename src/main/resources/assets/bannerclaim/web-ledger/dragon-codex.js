'use strict';

const dragonChapters = ['nests','breath','wings','scales','claws'];
const dragonRoman = ['I','II','III','IV','V','VI','VII'];
const dragonMarks = [
  ['Call eight blocks farther','Shelter two blocks farther','Longer shelter recovery','Shorter call recovery','Heal the dragon when signaling nearby','Faster mounted movement'],
  ['Extend reach by two blocks','Widen the cone','Longer burn or steam slowdown','Shorter breath recovery','One more point of direct breath damage','Charge the Bellows sooner'],
  ['Keep the wings open longer','More forward speed','Gain more height with Vault','Shorter Wingbeat recovery','Faster Crosswind dash','Sneak to tuck a Mantle glide early'],
  ['Absorb more force','Absorb a little more force','Hold the brace one second longer','Shorter brace recovery','Widen Laminate’s release','Store more Laminate force per hit'],
  ['Reach a wall from farther away','Reach creatures from farther away','Hold a wall or continue a rush longer','Shorter Clawgrip recovery','Deal two more points of damage','Shorten recovery further']
];
const dragonCare = [
  'Tend the egg with a bone at the lit research desk.',
  'Feed the hatchling raw cod.',
  'Feed the fledgling raw beef.',
  'Rest together by a lit campfire, go out under open sky, and share a cooked steak.'
];
const dragonVariantMarks = {
  '0:1':{1:'Recover a little beside your dragon when you signal',2:'Extend the signal’s recovery effect and heal your dragon'},
  '0:2':{1:'Recover a little beside your dragon when you signal',2:'Extend the signal’s recovery effect and heal your dragon'},
  '1:2':{2:'Make steam linger longer',4:'Increase the steam’s slowing effect',5:'Vent again sooner'},
  '1:3':{2:'Lift enemies higher during the pull',4:'Pull enemies harder',5:'Recover from a backdraft sooner'},
  '2:1':{2:'Gain a little extra height when opening the wings',4:'Improve forward movement'},
  '2:2':{4:'Improve forward movement',5:'Sneak to fold the wings early'},
  '2:3':{2:'Lift slightly during the dash',5:'Sneak to fold the wings early'},
  '3:1':{4:'Briefly slow a hostile attacker',5:'Absorb a little more impact'},
  '3:3':{4:'Briefly slow a hostile attacker',5:'Absorb a little more impact'}
};
let dragonLeaf = null;
let dragonTurn = 0;
let dragonMessage = '';
let dragonError = false;
let dragonBusy = false;
let dragonParts = [];
let dragonSelection = -1;
let dragonSelectedForm = 0;
let dragonDetails = false;
let dragonAudio;

function dragonInkSound(unlock=false) {
  try {
    const Audio = window.AudioContext || window.webkitAudioContext;
    if(!Audio)return;
    dragonAudio ??= new Audio();
    dragonAudio.resume().catch(()=>{});
    const now=dragonAudio.currentTime;
    const steps=unlock?[293.66,440,587.33]:[165,187];
    steps.forEach((hz,index)=>{
      const osc=dragonAudio.createOscillator(), gain=dragonAudio.createGain();
      const start=now+index*.045;
      osc.type=unlock?'sine':'triangle';
      osc.frequency.setValueAtTime(hz,start);
      gain.gain.setValueAtTime(.0001,start);
      gain.gain.exponentialRampToValueAtTime(unlock?.065:.024,start+.025);
      gain.gain.exponentialRampToValueAtTime(.0001,start+(unlock?.65:.16));
      osc.connect(gain).connect(dragonAudio.destination);
      osc.start(start);osc.stop(start+(unlock?.68:.18));
    });
  }catch(error){ console.debug('Codex audio unavailable',error); }
}

function dragonRefresh() {
  if(activeTab==='ascendancy'&&openCalling==='dragonborn')render();
}

async function dragonAction(operation,value='',choice=0,confirm='') {
  if(dragonBusy)return;
  if(confirm&&!(await ledgerConfirm(confirm)))return;
  if(dragonBusy)return;
  dragonBusy=true;
  try {
    const response=await request('/api/action',{type:'dragon',operation,value,choice});
    if(operation!=='customize_native'&&operation!=='train_native')world=await request('/api/state');
    dragonMessage=response.message||'Recorded.';
    dragonError=false;
    if(operation==='seal'){dragonParts=[];dragonInkSound(true);}
  }catch(error){dragonMessage=error.message;dragonError=true;}
  finally{dragonBusy=false;dragonRefresh();}
}

function dragonPage(index) {
  if(index===dragonLeaf)return;
  dragonTurn=index>dragonLeaf?1:-1;
  dragonLeaf=index;
  dragonParts=[];
  dragonSelection=-1;
  dragonDetails=false;
  dragonMessage='';
  dragonInkSound();
  dragonRefresh();
  content.querySelector('.dragon-ribbon[aria-current="page"]')?.focus({preventScroll:true});
}

function dragonButton(text,click,disabled=false,kind='') {
  const control=btn(text,click,'dragon-action '+kind);
  control.disabled=disabled;
  return control;
}

function dragonPlate(index,awakened) {
  const plate=E('div','dragon-plate dragon-plate-'+index+(awakened?' dragon-plate-awakened':''));
  if(awakened&&index<5)plate.append(E('i','dragon-ink-motion'));
  plate.setAttribute('aria-hidden','true');
  return plate;
}

function dragonArrange(plate,view,index,right) {
  const box=E('div','dragon-assembly');
  const tray=E('div','dragon-fragments');
  const slots=E('div','dragon-slots');
  const track=E('p','dragon-instruction','Drag each impression into place, or select a piece and choose a slot.');
  const setPart=(slot,part)=>{
    if(![0,1,2].includes(part))return;
    const oldSlot=dragonParts.indexOf(part);
    if(oldSlot>=0)delete dragonParts[oldSlot];
    dragonParts[slot]=part;
    dragonSelection=-1;
    dragonInkSound();
    paint();
    slots.children[slot]?.focus();
  };
  function paint() {
    tray.replaceChildren();
    slots.replaceChildren();
    plate.fragments.forEach((piece,i)=>{
      const part=dragonButton(piece.name,()=>{dragonSelection=i;paint();tray.children[i]?.focus();},false,'dragon-fragment');
      part.draggable=true;
      part.addEventListener('dragstart',event=>{event.dataTransfer.setData('text/plain',String(i));event.dataTransfer.effectAllowed='move';});
      part.title=piece.clue;
      part.setAttribute('aria-pressed',String(dragonSelection===i));
      part.append(E('small','',piece.clue));
      tray.append(part);
    });
    for(let i=0;i<3;i++){
      const piece=plate.fragments[dragonParts[i]];
      const slot=dragonButton(piece?.name||dragonRoman[i],()=>{
        if(dragonSelection>=0)setPart(i,dragonSelection);
        else if(piece){delete dragonParts[i];paint();slots.children[i]?.focus();}
      },false,'dragon-slot'+(piece?' filled':''));
      slot.setAttribute('aria-label','Position '+(i+1)+(piece?' · '+piece.name:' · empty'));
      slot.addEventListener('dragover',e=>{e.preventDefault();e.dataTransfer.dropEffect='move';});
      slot.addEventListener('drop',e=>{e.preventDefault();const data=e.dataTransfer.getData('text/plain');if(/^[012]$/.test(data))setPart(i,Number(data));});
      slots.append(slot);
    }
    seal.disabled=[0,1,2].some(i=>dragonParts[i]===undefined)||!view.desk?.nearby||view.chapter!==index;
  }
  const seal=dragonButton('Seal the plate',()=>dragonAction('seal',dragonParts.join('')),true,'dragon-wax');
  add(box,track,tray,slots,seal);
  paint();
  right.append(box);
}

function dragonExpedition(index,view,plate,left,right) {
  const complete=Boolean(view.completed&(1<<index));
  const evidence=view.evidence[index];
  add(left,E('span','dragon-caption','Expedition '+dragonRoman[index]),E('h2','',plate.title),E('p','dragon-hand',plate.story));
  add(left,dragonPlate(index,complete),E('p','dragon-fig','Plate '+dragonRoman[index]+' · '+plate.gift));
  if(!view.desk){
    add(left,E('p','dragon-instruction','Set a lectern on chiseled stone bricks, with a decorated pot to its east and west and a lit campfire within four blocks. Face the lectern and register it.'),dragonButton('Register the desk',()=>dragonAction('anchor')));
  }else{
    left.append(E('p','dragon-instruction',view.desk.nearby?'At the lit research desk':'Research desk · '+[view.desk.x,view.desk.y,view.desk.z].join(', ')+' · '+view.desk.dimension));
  }
  if(!complete){
    right.append(E('h3','','Field impressions'));
    const steps=E('ol','dragon-surveys');
    plate.surveys.forEach((task,i)=>{
      const done=Boolean(evidence&(1<<i));
      const line=E('li',done?'recorded':'',(done?'Recorded · ':'')+task);
      if(done&&world.dragonNotes?.[index]?.[i])line.append(E('small','dragon-field-note',world.dragonNotes[index][i]));
      steps.append(line);
    });
    right.append(steps);
    if(view.chapter!==index){
      right.append(dragonButton('Begin this expedition',()=>dragonAction('chapter',plate.id),!view.desk));
    }else if(evidence!==7){
      right.append(E('p','dragon-instruction','Travel at least 24 blocks from the desk. Aim at the specimen and sneak-right-click with an empty main hand.'));
      right.append(dragonButton('Record the block I’m facing',()=>dragonAction('survey'),!view.desk));
    }else if(view.memory!==index||view.memoryStep!==3){
      right.append(E('p','dragon-hand',view.memory===index?'Follow the impressions around the lectern in Minecraft. Return when all three have answered.':'The impressions fit an old memory. Leave space to walk around the lectern before you open it.'));
      const controls=E('div','dragon-inline');
      add(controls,dragonButton(view.memory===index?'Restart memory':'Enter memory',()=>dragonAction('memory',plate.id),!view.desk?.nearby),
        dragonButton('Check memory',async()=>{try{world=await request('/api/state');dragonRefresh();}catch(error){status(error.message,true);}}));
      right.append(controls);
    }else{
      right.append(E('h3','','Reconstruct the plate'));
      dragonArrange(plate,view,index,right);
    }
    return;
  }
  right.append(E('h3','',plate.gift));
  if(index===0) {
    right.append(dragonButton('Open Husbandry',()=>dragonPage(7)));
  }
  right.append(E('h3','','Interpretations'));
  const mods=E('div','dragon-interpretations');
  plate.modulations.forEach((mode,i)=>{
    const chosen=view.modulation[index]===i+1;
    const trial=view.trial===index&&view.trialMod===i+1;
    const row=E('div','dragon-mode'+(chosen?' chosen':''));
    const name=E('strong','',mode.name);
    const trialLabel=chosen?'Proved':trial?'Trial active':'Begin trial';
    add(row,name,E('small','',mode.description),
      dragonButton(trialLabel,()=>dragonAction('trial',plate.id,i+1),chosen||trial||!view.desk?.nearby),
      E('small','dragon-trial',trial?mode.trial:''));
    mods.append(row);
  });
  right.append(mods);
  if(view.modulation[index]>0) dragonRefinementPanel(index,view,plate,right);
}

function dragonHusbandry(view,left,right) {
    add(left,E('span','dragon-caption','Dragonkeeping'),E('h2','','Husbandry'),dragonPlate(0,view.hasCompanion));
    right.append(E('h3','','Your companion'));
    if(!(view.completed&1)&&!view.hasCompanion) {
      right.append(E('p','dragon-instruction','Reconstruct The Empty Nest to create an egg.'),dragonButton('Open Nests',()=>dragonPage(0)));
      return;
    }
    const life=view.stage===0?'Incubation':view.stage===1?'Hatchling':view.stage===2?'Fledgling':'Adult · bond '+view.care+'/3';
    const careText=view.survivalInstalled&&view.stage<3
      ?(view.stage===0?'Place moss, blackstone, or prismarine on all four sides of the block directly under the egg. Those nests hatch Forest, Cave, or Sea dragons. Tend the egg with a bone.':'Your companion grows over time. Feed it to speed up growth.')
      :dragonCare[view.stage];
    add(right,E('p','dragon-hand',view.hasCompanion?life:'The cradle is empty.'),E('p','dragon-instruction',view.hasCompanion?careText:'Recreate a single egg at your lit research desk.'));
    if(!view.hasCompanion)right.append(dragonButton('Recreate egg',()=>dragonAction('egg'),!view.desk?.nearby));
    if(view.hasCompanion&&view.stage>0)right.append(E('p','dragon-instruction',
      'Hold right-click on your dragon with an empty main hand to open its order wheel.'));
    if(view.follower) dragonFollower(view,right);
}

function dragonRefinementPanel(index,view,plate,right) {
    const details=E('details','dragon-refinements');
    details.open=dragonDetails;
    details.addEventListener('toggle',()=>{dragonDetails=details.open;});
    details.append(E('summary','','Refinements · '+view.merit[index]+' practice marks'));
    const list=E('div','dragon-refinement-grid');
    const rank=view.modulation[index];
    const names=world.dragonRefinements?.[index]?.[rank-1]||plate.refinements;
    names.forEach((name,i)=>{
      const engraved=Boolean(view.refinements[index]&(1<<((view.modulation[index]-1)*6+i)));
      const node=dragonButton(name,()=>dragonAction('refine',plate.id,i),engraved||view.merit[index]<2||!view.desk?.nearby);
      node.append(E('small','',(dragonVariantMarks[index+':'+rank]?.[i]||dragonMarks[index][i])+(engraved?' · Engraved':'')));
      list.append(node);
    });
    details.append(list);
    right.append(details);
}

function dragonFollower(view,right) {
  const follower=view.follower;
  const prettyId=id=>id.split(':').at(-1).replaceAll('_',' ');
  const profile=E('section','dragon-refinements');
  add(profile,E('h3','',prettyId(follower.species)),
      E('p','dragon-instruction',prettyId(follower.age)+' · '+follower.percent+'% through this stage'),
      E('p','dragon-instruction','Combat level '+follower.level+' · '+follower.experience+'/100 XP'));
  if(view.stage===3)profile.append(E('p','dragon-instruction',(follower.airborne?'Airborne':'Grounded')+' · Hunt: '+follower.hunt));
  const choices=E('div','dragon-inline');
  add(choices,dragonButton('Customize',()=>dragonAction('customize_native')),
    dragonButton('Train',()=>dragonAction('train_native')));
  profile.append(choices);
  right.append(profile);
}

function dragonAnatomy(view,plates,left,right) {
  add(left,E('span','dragon-caption','Comparative anatomy'),E('h2','','The blood remembers'));
  const diagram=E('div','dragon-body-diagram');
  diagram.append(dragonPlate(5,view.completed!==0));
  plates.forEach((plate,i)=>{
    const learned=Boolean(view.completed&(1<<i));
    const note=dragonButton(learned?'◆':'◇',()=>dragonPage(i),false,'dragon-annotation mark-'+i+(learned?' engraved':''));
    note.title=learned?plate.gift:plate.title;
    note.setAttribute('aria-label',note.title);
    diagram.append(note);
  });
  add(left,diagram,E('p','dragon-fig','Select an anatomical mark to open its plate'));
  right.append(E('h3','','The keeper’s prophecy'));
  for(const verse of view.prophecy)right.append(E('p','dragon-verse',verse));
}

function dragonAscend(view,forms,left,right) {
  const active=forms.findIndex(form=>'dragon_'+form.id===view.ascendancy);
  const form=forms[active<0?dragonSelectedForm:active];
  add(left,E('span','dragon-caption','The soul bond'),E('h2','','Greater bloodlines'),dragonPlate(5,active>=0));
  left.append(E('p','dragon-hand','Two lives will share a shape. Your companion stays by your side as you take on a greater form of your own.'));
  right.append(E('h3','',form.name));
  add(right,E('span','dragon-caption',form.domain+' · '+form.power),E('p','dragon-hand',form.description));
  if(active>=0){right.append(E('p','dragon-instruction','Soul bond sealed. Equip Greater Shape and Bloodline Gift in the ability wheel.'));return;}
  const choices=E('div','dragon-lineages');
  forms.forEach((line,i)=>{
    const pick=dragonButton(line.name,()=>{dragonSelectedForm=i;dragonInkSound();dragonRefresh();},false,i===dragonSelectedForm?'engraved':'');
    pick.setAttribute('aria-pressed',String(i===dragonSelectedForm));
    choices.append(pick);
  });
  add(right,choices,E('p','dragon-instruction','Reconstruct all five plates, raise your dragon to adulthood, complete all three bond activities, and return together to the lit research desk.'));
  right.append(dragonButton('Seal the soul bond',()=>dragonAction('bond',form.id,0,'Bind permanently to '+form.name+'?'),
    view.completed!==31||view.care<3||!view.desk?.nearby||!view.companionNearby,'dragon-wax'));
}

function renderDragonCodex() {
  const root=E('section','dragon-codex');
  const view=world?.dragonborn, plates=world?.dragonDesign, forms=world?.dragonForms;
  const bar=E('div','dragon-bar');
  add(bar,btn('← Callings',()=>{openCalling='';dragonLeaf=null;dragonMessage='';render();},'dragon-back'),E('h2','','Dragon Codex'));
  root.append(bar);
  if(!view||!plates?.length||!forms?.length){root.append(info('The Dragon Codex is unavailable in this world.'));return root;}
  if(dragonLeaf===null)dragonLeaf=view.chapter;
  const bound=view.primary==='dragonborn';
  const tabs=E('nav','dragon-ribbons');
  tabs.setAttribute('aria-label','Codex pages');
  [...dragonChapters,'Anatomy','Bloodlines','Husbandry'].forEach((name,index)=>{
    const b=btn(name,()=>dragonPage(index),'dragon-ribbon');
    b.setAttribute('aria-current',index===dragonLeaf?'page':'false');
    tabs.append(b);
  });
  if(bound)root.append(tabs);
  const stage=E('div','dragon-book');
  const spread=E('div','dragon-spread');
  const left=E('article','dragon-leaf dragon-verso');
  const right=E('article','dragon-leaf dragon-recto');
  if(dragonTurn){
    const turn=E('div','dragon-turn '+(dragonTurn<0?'reverse':''));
    turn.setAttribute('aria-hidden','true');
    stage.append(turn);
    dragonTurn=0;
  }
  if(!bound) {
    add(left,E('span','dragon-caption','The lost lineage'),E('h2','','The first Dragonborn'),dragonPlate(5,true));
    add(right,E('h3','','Awakening'),E('p','dragon-hand','You were born human. The old field notes describe blood that wakes through discovery. Follow their expeditions, reconstruct an egg, and raise the creature the keepers left behind.'));
    if(!view.primary)right.append(dragonButton('Awaken as Dragonborn',()=>dragonAction('choose','',0,'Bind Dragonborn as your primary calling?'),false,'dragon-wax'));
    else right.append(E('p','dragon-instruction','Your calling is already bound to '+pretty(view.primary)+'.'));
  }else if(dragonLeaf===5)dragonAnatomy(view,plates,left,right);
  else if(dragonLeaf===6)dragonAscend(view,forms,left,right);
  else if(dragonLeaf===7)dragonHusbandry(view,left,right);
  else dragonExpedition(dragonLeaf,view,plates[dragonLeaf],left,right);
  const illustration=[...left.children].find(node=>node.matches('.dragon-plate,.dragon-body-diagram'));
  if(illustration){
    const frame=E('div','dragon-verso-art');
    illustration.replaceWith(frame);
    frame.append(illustration);
  }
  add(spread,left,right);
  stage.prepend(spread);
  root.append(stage);
  const note=E('p','dragon-status'+(dragonError?' error':''),dragonMessage);
  note.setAttribute('role','status');
  root.append(note);
  return root;
}
