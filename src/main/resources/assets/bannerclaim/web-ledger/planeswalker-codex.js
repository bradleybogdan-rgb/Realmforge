'use strict';

const planarAccents = ['#7de3db', '#bcabfd', '#eac187', '#88bfff', '#ff976e'];
const planarGlyphs = ['◇', '◐', '⬡', '◈', '✦'];
const planarSheets = ['Overworld', 'Nether', 'End'];
const planarBanks = {
  near: {name:'Near Bank', description:'Take the first safe landing past an opening. Useful when you want to stop at nearby cover.'},
  far: {name:'Far Bank', description:'Take the farthest safe landing within Rift Step range. Useful when you want to put distance behind you.'}
};
const planarChartSize = 11;
const planarShiftLimit = 2;
const planar = {
  page:'atlas', catalogue:null, view:null, branch:0, skill:0, modifier:0, star:0,
  practice:null, result:null, busy:false, root:null, audio:null, muted:false, sheet:1, bank:null, readAt:0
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
    planar.readAt = performance.now();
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
    planar.readAt = performance.now();
    planar.result = response;
    if (response.practice) planar.practice = response.practice;
    if (response.success && ['start','practice','seal','cancel'].includes(operation)) {
      planar.sheet = 1;
      planar.bank = null;
    }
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

function planarLandmark(layer, kind) {
  const mark = layer.features.find(feature => feature.kind === kind);
  return [mark.x + layer.offset.x, mark.z + layer.offset.z];
}
function planarMarksMatch(chart, first, second, kind) {
  const left = planarLandmark(chart.layers[first], kind);
  const right = planarLandmark(chart.layers[second], kind);
  return left[0] === right[0] && left[1] === right[1];
}
function shiftPlanarSheet(chart, x, z) {
  const sheet = planar.sheet;
  const old = chart.layers[sheet].offset;
  const clamp = value => Math.max(-planarShiftLimit, Math.min(planarShiftLimit, value));
  const offset = {x:clamp(x), z:clamp(z)};
  if (planar.busy || (offset.x === old.x && offset.z === old.z)) return;
  planar.bank = null;
  if (planar.practice) {
    const layers = chart.layers.map((layer, index) => index === sheet ? {...layer, offset} : layer);
    planar.practice = {...chart, layers, revision:chart.revision + 1};
    planarSound();
    paintPlanarPage();
  } else {
    planarAction('shift', {id:planar.view.puzzle.id, revision:chart.revision, sheet, ...offset});
  }
}
function sealPlanarChart(chart) {
  if (planar.practice) {
    planar.result = {success:true, message:planarBanks[planar.bank].name+' stabilized. Practice complete.'};
    planar.practice = null;
    planar.bank = null;
    planar.sheet = 1;
    planarSound(true);
    paintPlanarPage('practice');
  } else {
    planarAction('seal', {id:planar.view.puzzle.id, revision:chart.revision, crossing:planar.bank});
  }
}
function positionPlanarFeature(node, x, z) {
  node.style.left = ((x+.5)*100/planarChartSize)+'%';
  node.style.top = ((z+.5)*100/planarChartSize)+'%';
}
function choosePlanarBank(bank) {
  planar.bank = bank;
  planarSound();
  paintPlanarPage('bank-'+bank);
}
function drawPlanarChart(chart, aligned) {
  const board = E('div','pw-map');
  const sheets = chart.layers.map((layer, index) => {
    const sheet = E('div','pw-map-sheet pw-map-sheet-'+index+(planar.sheet===index?' pw-map-current':''));
    sheet.setAttribute('aria-hidden','true');
    const {x,z} = layer.offset;
    sheet.style.setProperty('--sheet-x', x*100/planarChartSize+'%');
    sheet.style.setProperty('--sheet-z', z*100/planarChartSize+'%');
    for (const feature of layer.features) {
      const glyphs = {cairn:'◇', fracture:'╳', approach:'', gap:'', near:'●', far:'◆'};
      const tile = E('span','pw-map-feature pw-feature-'+feature.kind,glyphs[feature.kind]);
      positionPlanarFeature(tile,feature.x,feature.z);
      sheet.append(tile);
    }
    board.append(sheet);
    return sheet;
  });
  if (aligned) {
    const {features,offset} = chart.layers[2];
    for (const feature of features.filter(item => item.kind in planarBanks)) {
      const pin = planarChoice(planarBanks[feature.kind].name, planar.bank===feature.kind,
        ()=>choosePlanarBank(feature.kind),'pin-'+feature.kind,'pw-map-pin');
      pin.disabled = planar.busy;
      positionPlanarFeature(pin, feature.x + offset.x, feature.z + offset.z);
      board.append(pin);
    }
  }
  if (planar.busy) return board;
  const offset = chart.layers[planar.sheet].offset;
  const sheet = sheets[planar.sheet];
  const move = (dx,dz)=>shiftPlanarSheet(chart,offset.x+dx,offset.z+dz);
  board.tabIndex = 0;
  board.dataset.planarKey = 'chart';
  const coordinates = (index,kind)=>planarLandmark(chart.layers[index],kind).map(value=>value+1).join(', ');
  const landmarks = planar.sheet === 1
    ? ' Cairn at '+coordinates(1,'cairn')+'. Match Overworld at '+coordinates(0,'cairn')+'.'
    : ' Fracture at '+coordinates(2,'fracture')+'. Match Nether at '+coordinates(1,'fracture')+'.';
  board.setAttribute('role','group');
  board.setAttribute('aria-label',planarSheets[planar.sheet]+' chart. Use arrow keys to shift the sheet.'+landmarks);
  board.addEventListener('keydown', event=>{
    if (event.target!==board) return;
    const directions = {ArrowUp:[0,-1],ArrowDown:[0,1],ArrowLeft:[-1,0],ArrowRight:[1,0]};
    const direction = directions[event.key];
    if (!direction) return;
    event.preventDefault();
    move(...direction);
  });
  let drag = null;
  board.addEventListener('pointerdown', event=>{
    if (drag || event.button!==0 || event.target.closest('button')) return;
    board.focus({preventScroll:true});
    board.setPointerCapture(event.pointerId);
    drag = {id:event.pointerId,x:event.clientX,z:event.clientY,size:board.clientWidth/planarChartSize};
    board.classList.add('pw-map-dragging');
  });
  const dragPosition = event=>{
    const delta = (axis, value)=>Math.max(-planarShiftLimit-offset[axis], Math.min(planarShiftLimit-offset[axis], value));
    return [delta('x',(event.clientX-drag.x)/drag.size),delta('z',(event.clientY-drag.z)/drag.size)];
  };
  board.addEventListener('pointermove', event=>{
    if (drag?.id!==event.pointerId) return;
    const [x,z] = dragPosition(event);
    sheet.style.setProperty('--drag-x',x*drag.size+'px');
    sheet.style.setProperty('--drag-z',z*drag.size+'px');
  });
  const stop = event=>{
    if (drag?.id!==event.pointerId) return;
    const [x,z] = event.type==='pointerup' ? dragPosition(event) : [0,0];
    drag = null;
    board.classList.remove('pw-map-dragging');
    sheet.style.removeProperty('--drag-x');
    sheet.style.removeProperty('--drag-z');
    move(Math.round(x),Math.round(z));
  };
  board.addEventListener('pointerup',stop);
  board.addEventListener('pointercancel',stop);
  board.addEventListener('lostpointercapture',stop);
  return board;
}
function tickPlanarReading(node, ticks, update) {
  const received = planar.readAt;
  const step = () => {
    if (!node.isConnected) return;
    const seconds = Math.max(0, Math.ceil((ticks*50 - (performance.now()-received))/1000));
    update(seconds);
    if (seconds) setTimeout(step, 250);
  };
  queueMicrotask(step);
}
function drawPlanarAlignment() {
  const section = E('section','pw-alignment');
  const chart = planar.practice || planar.view?.puzzle?.chart;
  const controls = E('div','pw-align-controls');
  controls.append(E('h3','','Planar Alignment'));
  if (chart) {
    const cairn = planarMarksMatch(chart,0,1,'cairn');
    const fracture = planarMarksMatch(chart,1,2,'fracture');
    const aligned = cairn && fracture;
    const workbench = E('div','pw-chart-workbench');
    const sheets = E('div','pw-sheet-picker');
    sheets.append(E('span','pw-fixed-sheet','Overworld · fixed'));
    for (const index of [1,2]) {
      const tab = planarChoice(planarSheets[index],planar.sheet===index,()=>{
        planar.sheet=index;
        paintPlanarPage();
      },'sheet-'+index,'pw-sheet-button');
      tab.disabled = planar.busy;
      sheets.append(tab);
    }
    workbench.append(sheets,drawPlanarChart(chart,aligned));
    const guide = E('div','pw-map-guide');
    guide.append(E('span','', '▰ Approach'),E('span','', '▒ Open gap'),E('span','', '◆ Landing'));
    workbench.append(guide);
    section.append(workbench);
    controls.append(E('p','', aligned ? 'The approaches and landings connect. Choose the bank Rift Step should aim for.'
      : 'Slide the Nether chart to match the Overworld cairn. Then slide the End chart to match the Nether fracture.'));
    const checklist = E('ul','pw-matches');
    checklist.append(E('li',cairn?'pw-matched':'','◇ Cairn · '+(cairn?'matched':'Overworld / Nether')),
      E('li',fracture?'pw-matched':'','╳ Fracture · '+(fracture?'matched':'Nether / End')));
    controls.append(checklist);
    if (!planar.practice) {
      const time = E('p','pw-align-time');
      controls.append(time);
      tickPlanarReading(time, planar.view.puzzle.ticksLeft, seconds=>{
        time.textContent = seconds ? seconds+'s remaining' : 'Time elapsed · refresh readings';
      });
    }
    const arrows = E('div','pw-nudges');
    const offset = chart.layers[planar.sheet].offset;
    for (const [symbol,label,x,z] of [['←','left',-1,0],['↑','up',0,-1],['↓','down',0,1],['→','right',1,0]]) {
      const arrow = planarButton(symbol,()=>shiftPlanarSheet(chart,offset.x+x,offset.z+z),'shift-'+label);
      arrow.setAttribute('aria-label','Shift '+planarSheets[planar.sheet]+' '+label);
      arrow.disabled = planar.busy || Math.abs(offset.x+x)>planarShiftLimit || Math.abs(offset.z+z)>planarShiftLimit;
      arrows.append(arrow);
    }
    controls.append(arrows);
    if (aligned) {
      const banks = E('div','pw-banks');
      for (const [key,bank] of Object.entries(planarBanks)) {
        const button = planarChoice(bank.name,planar.bank===key,()=>choosePlanarBank(key),'bank-'+key);
        button.disabled = planar.busy;
        banks.append(button);
      }
      controls.append(banks);
      if (planar.bank) controls.append(E('p','pw-bank-detail',planarBanks[planar.bank].description));
    }
    const seal = planarButton('Stabilize crossing',()=>sealPlanarChart(chart),'seal','pw-primary');
    seal.disabled = planar.busy || !aligned || !planar.bank;
    const leave = planarButton(planar.practice?'End practice':'End session',()=>{
      if (planar.practice) {
        planar.practice=null;
        planar.bank=null;
        planar.sheet=1;
        paintPlanarPage('practice');
      } else planarAction('cancel',{id:planar.view.puzzle.id,revision:chart.revision});
    },'cancel');
    leave.disabled=planar.busy;
    controls.append(seal,leave);
  } else {
    controls.append(E('p','','Overlay the Overworld, Nether, and End charts to trace a crossing. At a wilderness lodestone, Alignment costs 10 Planar Charge and has a 60-second window.'));
    const bank = planarBanks[planar.view?.crossing];
    if (planar.view?.firstAlignment && bank) controls.append(E('p','pw-bank-detail','Stabilized · '+bank.name+'. '+bank.description));
    const start=planarButton('Start at lodestone',()=>planarAction('start'),'start','pw-primary');
    start.disabled=planar.busy||!planar.view?.active||planar.view.alignmentTicks>0;
    if (planar.view?.alignmentTicks) {
      tickPlanarReading(start, planar.view.alignmentTicks, seconds=>{
        start.textContent = seconds ? 'Alignment ready in '+seconds+'s' : 'Start at lodestone';
        start.disabled = planar.busy || seconds>0;
      });
    }
    const practice=planarButton('Practice chart alignment',()=>planarAction('practice'),'practice');
    practice.disabled=planar.busy;
    controls.append(start,practice);
  }
  section.append(controls);
  return section;
}
function drawPlanarCodex(root) {
  root.style.setProperty('--planar-accent', planarAccents[planar.branch]);
  root.replaceChildren();
  const hero = E('header','pw-hero');
  const back = planarButton('← Callings',()=>{openCalling='';render();},'back','pw-back');
  const header = E('div','pw-heading');
  header.append(E('div','pw-kicker','The Planar Atlas'), E('h2','','Planeswalker'),
    E('p','','Trace the five Ascendancy paths. Read the seams between worlds and align their charts at a lodestone.'));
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
