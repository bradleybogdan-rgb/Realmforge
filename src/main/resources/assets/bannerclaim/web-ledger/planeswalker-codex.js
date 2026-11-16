'use strict';

const planarAccents = ['#7de3db', '#bcabfd', '#eac187', '#88bfff', '#ff976e'];
const planarGlyphs = ['◇', '◐', '⬡', '◈', '✦'];
const planarCompass = ['N', 'E', 'S', 'W'];
const planarRingNames = ['Inner', 'Middle', 'Outer'];
const planar = {
  page:'atlas', catalogue:null, view:null, branch:0, skill:0, modifier:0, star:0,
  practice:null, result:null, busy:false, root:null, audio:null, muted:false, lastAngles:null
};

function planarButton(label, handler, key, css='') {
  const button = E('button', 'pw-button '+css, label);
  button.type = 'button';
  button.dataset.planarKey = key;
  button.addEventListener('click', handler);
  return button;
}
function planarChoice(label, selected, handler, key, css='') {
  const button = planarButton(label, handler, key, css);
  button.setAttribute('aria-pressed', String(selected));
  return button;
}
function planarSound(success=false) {
  if (planar.muted) return;
  try {
    const Audio = window.AudioContext || window.webkitAudioContext;
    if (!Audio) return;
    planar.audio ??= new Audio();
    const audio = planar.audio;
    audio.resume().catch(()=>{});
    const notes = success ? [293.66, 440, 659.25] : [220, 329.63];
    notes.forEach((hz, index)=>{
      const start = audio.currentTime + .034 * index;
      const voice = audio.createOscillator();
      const gain = audio.createGain();
      voice.type = 'sine';
      voice.frequency.value = hz;
      gain.gain.setValueAtTime(.0001, start);
      gain.gain.exponentialRampToValueAtTime(.05, start + .013);
      gain.gain.exponentialRampToValueAtTime(.0001, start + .21);
      voice.connect(gain).connect(audio.destination);
      voice.start(start);
      voice.stop(start + .22);
    });
  } catch (_) { /* Audio is optional. */ }
}

function paintPlanarPage(key=document.activeElement?.dataset?.planarKey) {
  if (!planar.root?.isConnected) return;
  drawPlanarCodex(planar.root);
  if (key) planar.root.querySelector('[data-planar-key="'+key+'"]:not(:disabled)')?.focus({preventScroll:true});
}
async function loadPlanarCodex() {
  if (planar.busy) return;
  const focusKey = document.activeElement?.dataset?.planarKey;
  planar.busy = true;
  paintPlanarPage();
  try {
    if (!planar.catalogue) {
      const catalog = await request('/api/planeswalker/catalog');
      planar.catalogue = catalog.ascendancies;
    }
    const reply = await request('/api/action', {type:'planeswalker', operation:'view'});
    planar.view = reply.view;
    planar.result = null;
  } catch (error) {
    planar.result = {message:error.message, success:false};
  } finally {
    planar.busy = false;
    paintPlanarPage(focusKey);
  }
}
async function planarAction(operation, extra={}) {
  if (planar.busy) return;
  const focusKey = document.activeElement?.dataset?.planarKey;
  planarSound();
  planar.busy = true;
  paintPlanarPage();
  try {
    const response = await request('/api/action', {type:'planeswalker', operation, ...extra});
    planar.view = response.view;
    planar.result = response;
    if (response.success && operation === 'seal') planarSound(true);
  } catch (error) {
    planar.result = {message:error.message, success:false};
  } finally {
    planar.busy = false;
    paintPlanarPage(operation === 'seal' && planar.view?.firstAlignment ? 'atlas' : focusKey);
  }
}
function setPlanarBranch(index) {
  planar.branch = index;
  planar.skill = planar.modifier = planar.star = 0;
  planarSound();
  paintPlanarPage();
}
function planarMeter(label, value, css) {
  const wrap = E('div','pw-meter '+css);
  const line = E('div','pw-meter-label');
  const number = Number.isInteger(value) ? value : 0;
  line.append(E('span','',label), E('strong','',Number.isInteger(value)?value+' / 100':'—'));
  const meter = E('meter');
  meter.min = 0;
  meter.max = 100;
  meter.value = number;
  meter.setAttribute('aria-label', label);
  wrap.append(line, meter);
  return wrap;
}
function planarStatus() {
  const status = E('section','pw-instruments');
  status.setAttribute('aria-label','Planar resources');
  status.append(planarMeter('Planar Charge',planar.view?.charge,'pw-charge'),
    planarMeter('Instability',planar.view?.instability,'pw-instability'));
  const details = E('div','pw-readings');
  details.append(E('strong','',planar.view?.active ? 'Farstrider trial' : 'Codex study'));
  if (planar.view?.active) {
    const seconds = Math.ceil((planar.view.riftStepTicks||0)/20);
    const status = !planar.view.riftStep ? 'Rift Step locked' : seconds ? 'Rift Step ready in '+seconds+'s' : 'Rift Step ready';
    details.append(E('span','',(planar.view.band||'').toLowerCase()+' · '+status));
  } else if (planar.view?.canStartTrial) {
    const start = planarButton('Begin Farstrider trial',async ()=>{
      if (await ledgerConfirm('Begin the Farstrider trial on this character? This sets their primary Calling.')) {
        await planarAction('trial');
      }
    },'trial','pw-primary');
    start.disabled = planar.busy;
    details.append(start);
  } else {
    details.append(E('span','','Practice Alignment or explore the Ascendancy paths.'));
  }
  const update = planarButton('Refresh readings',loadPlanarCodex,'refresh','pw-minor');
  update.disabled = planar.busy;
  status.append(details,update);
  return status;
}
function drawPlanarAtlas() {
  const branch = planar.catalogue[planar.branch];
  const skill = branch.skills[planar.skill];
  const modifier = skill.modifiers[planar.modifier];
  const tertiary = modifier.tertiaries[planar.star];
  const realized = skill.id === 'planeswalker/farstrider/rift_step';
  const isSlipstream = modifier.id === 'planeswalker/farstrider/rift_step/slipstream';
  const slipstream = planar.view?.slipstream;
  const layout = E('div','pw-atlas');
  const diagram = E('section','pw-chart');
  diagram.setAttribute('aria-label','Ascendancy constellation');
  const orbit = E('div','pw-orbit');
  for(let i=0;i<5;i++){
    const ring = E('div','pw-orbit-ring');
    ring.style.setProperty('--ring-inset', (8+i*8)+'%');
    ring.style.setProperty('--ring-period', (34+i*13)+'s');
    orbit.append(ring);
  }
  const core = E('div','pw-orbit-core');
  core.append(E('span','',planarGlyphs[planar.branch]), E('strong','',branch.name));
  orbit.append(core);
  branch.skills.forEach((node,index)=>{
    const angle = index * Math.PI * 2 / branch.skills.length - Math.PI / 2;
    const dot = planarChoice(node.name,index===planar.skill,()=>{
      planar.skill=index; planar.modifier=planar.star=0; planarSound(); paintPlanarPage();
    },'skill'+index,'pw-skill');
    dot.style.left = (50+39*Math.cos(angle))+'%';
    dot.style.top = (50+38*Math.sin(angle))+'%';
    orbit.append(dot);
  });
  diagram.append(orbit);
  const paths = E('nav','pw-paths');
  paths.setAttribute('aria-label','Ascendancy paths');
  planar.catalogue.forEach((path,index)=>{
    const button = planarChoice(path.name,index===planar.branch,()=>setPlanarBranch(index),'branch'+index);
    button.style.setProperty('--path-accent',planarAccents[index]);
    paths.append(button);
  });
  diagram.append(paths, E('p','pw-branch-theme',branch.theme));

  const detail = E('section','pw-detail');
  detail.append(E('div','pw-kicker',branch.name), E('h3','',skill.name),
    E('p','pw-description',skill.base_mechanic));
  if(realized) {
    if (planar.view?.riftStep) {
      const variant = slipstream?.equipped ? 'Slipstream equipped' : 'Base Rift Step equipped';
      detail.append(E('p','pw-availability',variant+' · Use Rift Step on the unified ability wheel.'));
    } else if (planar.view?.firstAlignment && planar.view.active) {
      const unlock = planarButton('Unlock Rift Step',()=>planarAction('unlock_rift_step'),'unlock','pw-primary');
      unlock.disabled = planar.busy;
      detail.append(E('p','pw-availability','First Alignment complete.'),unlock);
    } else {
      detail.append(E('p','pw-availability','Complete a live Farstrider Alignment to earn Rift Step.'));
    }
  } else {
    detail.append(E('p','pw-availability pw-pending','In development'));
  }
  const pathsList = E('div','pw-modifiers');
  pathsList.setAttribute('aria-label','Skill modifiers');
  skill.modifiers.forEach((option,index)=>pathsList.append(planarChoice(option.name,index===planar.modifier,()=>{
    planar.modifier=index; planar.star=0; planarSound(); paintPlanarPage();
  },'modifier'+index)));
  detail.append(E('h4','','Modifiers'), pathsList, E('p','pw-description',modifier.behavior));
  if (isSlipstream && planar.view?.riftStep) {
    if (!slipstream?.learned) {
      detail.append(E('p','pw-description','Rift Step across an open gap to complete the Gap Study.'));
      const learn = planarButton('Learn Slipstream',()=>planarAction('learn_slipstream'),'learn-slipstream','pw-primary');
      learn.disabled = planar.busy || !slipstream?.gapStudy;
      detail.append(learn);
    } else {
      const equip = planarButton(slipstream.equipped ? 'Equip base Rift Step' : 'Equip Slipstream',
        ()=>planarAction(slipstream.equipped ? 'equip_base' : 'equip_slipstream'),'equip-slipstream');
      equip.disabled = planar.busy;
      detail.append(equip, E('p','pw-description','Study points: '+slipstream.studyPoints+'. Earn one per live Alignment after the Gap Study.'));
    }
    detail.append(E('small','pw-pending','Look at a wilderness lodestone before opening the Ledger to configure Rift Step.'));
  }
  const stars = E('div','pw-stars');
  stars.setAttribute('aria-label','Tertiary upgrades');
  modifier.tertiaries.forEach((option,index)=>{
    const star = planarChoice(option.name,index===planar.star,()=>{
      planar.star=index; planarSound(); paintPlanarPage();
    },'star'+index);
    star.prepend(E('span','pw-star-symbol','✦'));
    star.firstChild.setAttribute('aria-hidden','true');
    if (isSlipstream && slipstream?.learnedNodes?.includes(option.id)) {
      star.classList.add('pw-learned');
      star.setAttribute('aria-label', option.name+' · Learned');
    }
    stars.append(star);
  });
  const note = E('div','pw-node');
  note.append(E('strong','',tertiary.name), E('p','',tertiary.effect),
    E('small','','Requires '+modifier.name+' · '+tertiary.default_point_cost+' point'));
  if (isSlipstream && slipstream?.learned) {
    const learned = slipstream.learnedNodes.includes(tertiary.id);
    const buy = planarButton(learned ? 'Learned' : 'Learn '+tertiary.name,
      ()=>planarAction('learn_slipstream_node',{node:tertiary.id}),'learn-tertiary','pw-primary');
    buy.disabled = planar.busy || learned || slipstream.studyPoints < tertiary.default_point_cost;
    const control = E('div','pw-tertiary-action');
    control.append(buy);
    note.append(control);
  }
  detail.append(E('h4','','Tertiaries'), stars, note);
  if (!isSlipstream) detail.append(E('small','pw-pending','Modifier and tertiary gameplay is in development.'));
  layout.append(diagram,detail);
  return layout;
}

function planarPractice() {
  const opening = [1,2,3].map(()=>Math.floor(Math.random()*4));
  if(opening.every(value=>value===0))opening[0]=1;
  planar.practice = {inner:opening[0],middle:opening[1],outer:opening[2],turnsLeft:10};
  planar.result = null;
  planarSound();
  paintPlanarPage();
}
function turnPlanarRing(puzzle, ring) {
  if(planar.practice){
    const fields = ['inner','middle','outer'];
    const next = {...puzzle, turnsLeft:puzzle.turnsLeft-1};
    const neighbor = fields[(ring+1)%fields.length];
    next[fields[ring]] = (puzzle[fields[ring]]+1)%4;
    next[neighbor] = (puzzle[neighbor]+2)%4;
    planar.practice=next;
    planarSound();
    paintPlanarPage();
  } else {
    planarAction('turn',{id:puzzle.id,revision:puzzle.revision,ring});
  }
}
function sealPlanarRings(puzzle) {
  if (planar.practice) {
    const solved = puzzle.inner === 0 && puzzle.middle === 0 && puzzle.outer === 0;
    planar.result = {success:solved, message:solved?'All rings aligned. Practice complete.':'The rings were out of alignment. Try another practice round.'};
    planar.practice = null;
    planarSound(solved);
    paintPlanarPage();
  } else {
    planarAction('seal',{id:puzzle.id,revision:puzzle.revision});
  }
}
function drawPlanarAlignment() {
  const section = E('section','pw-alignment');
  const dial = E('div','pw-align-dial');
  dial.setAttribute('aria-hidden','true');
  dial.append(E('div','pw-north','N'),E('div','pw-needle','◈'));
  const puzzle = planar.practice || planar.view?.puzzle;
  const angles = puzzle ? [puzzle.inner,puzzle.middle,puzzle.outer] : [2,3,1];
  const oldAngles = planar.lastAngles;
  planar.lastAngles = angles;
  angles.forEach((angle,index)=>{
    const ring = E('div','pw-align-ring');
    ring.style.setProperty('--align-inset',(33-index*11)+'%');
    ring.style.setProperty('--angle',(angle*90)+'deg');
    const advance = oldAngles ? (angle-oldAngles[index]+4)%4 : 0;
    ring.style.setProperty('--previous-angle',((angle-advance)*90)+'deg');
    ring.classList.toggle('pw-aligned',angle===0);
    ring.append(E('span','pw-ring-gem','◆'));
    dial.append(ring);
  });
  if (puzzle && !planar.busy && puzzle.turnsLeft > 0) {
    dial.classList.add('pw-clickable');
    dial.addEventListener('click', event => {
      const bounds = dial.getBoundingClientRect();
      const radius = Math.hypot(event.clientX - bounds.left - bounds.width / 2,
        event.clientY - bounds.top - bounds.height / 2) / bounds.width;
      const ring = [.17, .28, .39].findIndex(target => Math.abs(target - radius) < .052);
      if (ring >= 0) turnPlanarRing(puzzle, ring);
    });
  }
  const controls = E('div','pw-align-controls');
  controls.append(E('div','pw-kicker',planar.practice ? 'Practice' : 'Ground Instability'),
    E('h3','','Planar Alignment'),
    E('p','','Turn all three rings north. Each turn rotates the next ring two positions.'));
  if(puzzle){
    controls.append(E('strong','pw-turn-budget',puzzle.turnsLeft+' turns remaining'));
    const buttons = E('div','pw-rings');
    angles.forEach((angle,index)=>{
      const button = planarButton(planarRingNames[index]+' · '+planarCompass[angle],
        ()=>turnPlanarRing(puzzle,index),'turn'+index);
      button.disabled=planar.busy||puzzle.turnsLeft<=0;
      button.setAttribute('aria-label','Turn '+planarRingNames[index]+' ring clockwise. Currently '+planarCompass[angle]);
      buttons.append(button);
    });
    controls.append(buttons);
    const seal = planarButton('Seal alignment',()=>sealPlanarRings(puzzle),'seal','pw-primary');
    const leave = planarButton('End session',()=>{
      if(planar.practice){planar.practice=null;paintPlanarPage();}
      else planarAction('cancel',{id:puzzle.id,revision:puzzle.revision});
    },'cancel');
    seal.disabled=leave.disabled=planar.busy;
    controls.append(seal,leave);
  }else{
    controls.append(E('p','','For a live alignment, look at a lodestone in the wilderness before opening the Ledger. Starting costs 10 Planar Charge.'));
    const start=planarButton(planar.view?.alignmentTicks ? 'Alignment cooling down' : 'Start at lodestone',
      ()=>planarAction('start'),'start','pw-primary');
    start.disabled=planar.busy||!planar.view?.active||planar.view.alignmentTicks>0;
    const practice=planarButton('Practice rings',planarPractice,'practice');
    practice.disabled=planar.busy;
    controls.append(start,practice);
  }
  section.append(dial,controls);
  return section;
}
function drawPlanarCodex(root) {
  root.style.setProperty('--planar-accent', planarAccents[planar.branch]);
  root.replaceChildren();
  const hero = E('header','pw-hero');
  const back = planarButton('← Callings',()=>{openCalling='';render();},'back','pw-back');
  const header = E('div','pw-heading');
  header.append(E('div','pw-kicker','The Planar Atlas'), E('h2','','Planeswalker'),
    E('p','','Trace the five Ascendancy paths. Read the seams between worlds, then put the atlas to work at the astrolabe.'));
  hero.append(back,header);
  const tabs = E('nav','pw-tabs');
  tabs.setAttribute('aria-label','Planeswalker pages');
  for(const [id,label] of [['atlas','Ascendancy Atlas'],['alignment','Alignment']]) {
    tabs.append(planarChoice(label,planar.page===id,()=>{
      planar.page=id;
      planar.result=null;
      planarSound();
      paintPlanarPage();
      if(id==='alignment'&&!planar.practice&&!planar.busy) loadPlanarCodex();
    },id));
  }
  const sound = planarChoice('Sound', !planar.muted, ()=>{
    planar.muted=!planar.muted;
    planarSound();
    paintPlanarPage();
  },'sound','pw-sound');
  tabs.append(sound);
  root.append(hero,tabs,planarStatus());
  const feedback = E('p','pw-feedback',planar.result?.message || (planar.busy?'Contacting the world…':''));
  feedback.setAttribute('role','status');
  feedback.classList.toggle('pw-error',planar.result?.success===false);
  root.append(feedback);
  if(planar.page==='alignment')root.append(drawPlanarAlignment());
  else if(planar.catalogue)root.append(drawPlanarAtlas());
  else root.append(E('p','pw-loading',planar.busy?'Unfolding the atlas…':'Refresh the readings to load the atlas.'));
}
function renderPlaneswalkerCodex() {
  const root=E('article','pw-codex');
  planar.root=root;
  drawPlanarCodex(root);
  if(!planar.busy)queueMicrotask(()=>{if(root.isConnected)loadPlanarCodex();});
  return root;
}
