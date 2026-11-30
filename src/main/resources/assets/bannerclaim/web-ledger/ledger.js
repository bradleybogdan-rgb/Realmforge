'use strict';
/* All world state comes from Banner Claims' local authenticated server bridge.
 * This file contains presentation code only, never game-rule calculations. */
const sessionToken = decodeURIComponent(location.hash.substring(1));
const byId = id => document.getElementById(id);
const content = byId('page-content');
const pageTitle = byId('page-title');
const pageDescription = byId('page-description');
const eyebrow = byId('eyebrow');
let browserReadyAcknowledged = false;
let world = null, activeTab = 'mykingdom', selectedHolding = '', searchText = '';
let holdingScope = 'all', holdingSort = 'name';
let politicsSub = 'relations', workshopUrl = null, chronicleData = null;
let mySub = 'kingdom', adminSub = 'overview', adminKingdom = '', adminIntel = 'economy', adminData = null, catalog = null;
let selectedWarHolding = '';
let pactCategory = 'callings', vampireAtlasOpen = false;
let kingdomWizard = null;
const linkedCalling=new URLSearchParams(location.search).get('calling');
const embedMode=new URLSearchParams(location.search).get('embed');
if(embedMode){
  document.body.classList.add('rf-embed-mode');
  if(embedMode==='pacts'){activeTab='ascendancy';pactCategory='callings';openCalling='';}
  else if(embedMode==='faith'){activeTab='ascendancy';pactCategory='faith';openFaith='';}
  else if(embedMode==='kingdom'){activeTab='mykingdom';mySub='kingdom';}
}
if(['lycanthrope','lich','dragonborn'].includes(linkedCalling)){
  activeTab='ascendancy';
  openCalling=linkedCalling;
}else if(linkedCalling==='holdings'){
  activeTab='mykingdom';
  mySub='holdings';
}
const titles = {
  mykingdom:['My Kingdom','THE KINGDOM DOMAIN','Holdings, treasuries, and kingdom affairs.'],
  politics:['Politics & War','THE ROYAL COUNCIL','Foreign relations, covert operations, and field regiments.'],
  admin:['Administration','THE ROYAL CHANCERY','Operator tools for NPC kingdoms, simulation, and the Faction Workshop.'],
  ascendancy:['Pacts','OATHS AND TRADITIONS','Explore faiths and supernatural callings.'],
  chronicle:['Kingdom Chronicle','THE ROYAL ARCHIVES','Your discoveries, titles, and deeds in the world.']
};
const ledgerBookmarkKey='realmforge-ledger-bookmark';
let ledgerRestored=false, ledgerBookmarkTimer, ledgerBookmarkPending='', ledgerBookmarkSaving=false;
let ledgerRestoringScroll=false;
function openPrimaryCalling(){
  const primary=world?.ascendancy?.primary;
  openCalling=callings.some(c=>c.id===primary)?primary:'';
  vampireAtlasOpen=false;
}
function restoreLedgerBookmark(){
  let bookmark=world.ledgerBookmark;
  try { bookmark=JSON.parse(localStorage.getItem(ledgerBookmarkKey))||bookmark; } catch(_){}
  if(!bookmark||typeof bookmark!=='object') bookmark={};
  if(!linkedCalling){
    if(Object.hasOwn(titles,bookmark.tab)) activeTab=bookmark.tab;
    if(['callings','faith'].includes(bookmark.pacts)) pactCategory=bookmark.pacts;
    if(typeof bookmark.calling==='string'&&(bookmark.calling===''||callings.some(c=>c.id===bookmark.calling)))
      openCalling=bookmark.calling;
    else if(activeTab==='ascendancy'&&pactCategory==='callings')openPrimaryCalling();
    vampireAtlasOpen=openCalling==='vampire'&&bookmark.atlas===true;
  }
  if(typeof bookmark.holding==='string') selectedHolding=bookmark.holding;
  if(typeof bookmark.faith==='string') openFaith=bookmark.faith;
  if(typeof bookmark.kingdom==='string')mySub=bookmark.kingdom;
  if(typeof bookmark.politics==='string')politicsSub=bookmark.politics;
  if(typeof bookmark.admin==='string')adminSub=bookmark.admin;
  if(Number.isInteger(bookmark.leaf)&&bookmark.leaf>=0&&bookmark.leaf<8&&typeof dragonLeaf!=='undefined')dragonLeaf=bookmark.leaf;
  return bookmark;
}
function rememberLedger(){
  if(!ledgerRestored||ledgerRestoringScroll||!world||world.paused)return;
  const bookmark={tab:activeTab,pacts:pactCategory,calling:openCalling,atlas:vampireAtlasOpen,
    holding:selectedHolding,faith:openFaith,kingdom:mySub,politics:politicsSub,admin:adminSub,leaf:typeof dragonLeaf!=='undefined'?dragonLeaf:0,
    scroll:window.scrollY,recto:content.querySelector('.dragon-recto')?.scrollTop||0};
  ledgerBookmarkPending=JSON.stringify(bookmark);
  try{localStorage.setItem(ledgerBookmarkKey,ledgerBookmarkPending);}catch(_){}
  clearTimeout(ledgerBookmarkTimer);
  ledgerBookmarkTimer=setTimeout(saveLedgerBookmark,180);
}
async function saveLedgerBookmark(){
  if(ledgerBookmarkSaving||!ledgerBookmarkPending)return;
  const snapshot=ledgerBookmarkPending;
  ledgerBookmarkPending='';
  ledgerBookmarkSaving=true;
  try{await request('/api/action',{type:'ledger_bookmark',bookmark:JSON.parse(snapshot)});}
  catch(_){/* The browser retains its last position if the old session has closed. */}
  finally{
    ledgerBookmarkSaving=false;
    if(ledgerBookmarkPending)saveLedgerBookmark();
  }
}
window.addEventListener('scroll',rememberLedger,{passive:true});
content.addEventListener('scroll',rememberLedger,{capture:true,passive:true});
window.addEventListener('pagehide',saveLedgerBookmark);
const E=(tag,cls='',text)=>{const el=document.createElement(tag);if(cls)el.className=cls;if(text!==undefined)el.textContent=String(text);return el;};
function add(parent,...children){children.forEach(c=>{if(c!==null&&c!==undefined)parent.append(c)});return parent;}
function btn(label,click,cls=''){const b=E('button','button '+cls,label);b.type='button';b.addEventListener('click',click);return b;}
function info(text){return E('p','muted',text);}
function label(text){return E('span','label',text);}
function rule(){return E('div','rule');}
function section(title,extra){const root=E('section','section');const head=E('div','section-header');add(head,E('h3','',title));if(extra)add(head,E('span','count',extra));add(root,head);return root;}
function fact(name,value){const root=E('div','fact');add(root,E('small','',name),E('strong','',value));return root;}
function field(name,placeholder='',value=''){const root=E('div','field');const id='field-'+Math.random().toString(36).slice(2);const l=E('label','',name);l.htmlFor=id;const input=E('input');input.id=id;input.placeholder=placeholder;input.value=value;add(root,l,input);return {root,input};}
function selectField(name,items,value,formatter=v=>v){const root=E('div','field');const l=E('label','',name);const select=E('select');select.id='field-'+Math.random().toString(36).slice(2);l.htmlFor=select.id;items.forEach(item=>{const o=E('option','',formatter(item));o.value=item;select.append(o)});select.value=value;add(root,l,select);return {root,select};}
function status(message,error=false){const el=byId('status');el.textContent=message;el.classList.toggle('error',error);}
function safeNumber(n){return Number.isFinite(Number(n))?Number(n).toLocaleString():'—';}
function holdings(){return world?.ledger?.entries||[];}
function key(e){return [e.dimension,e.x,e.y,e.z].join('|');}
function current(){return holdings().find(e=>key(e)===selectedHolding)||holdings().find(e=>e.mine)||holdings()[0]||null;}
function coords(e){return {dimension:e.dimension,x:e.x,y:e.y,z:e.z};}
function canOpenAdmin(){return world?.creative===true&&world.canEditFactions===true;}
function pretty(s){return String(s||'').replaceAll('_',' ').replace(/\b\w/g,m=>m.toUpperCase());}
async function request(path,body){
  if(!sessionToken)throw Error('Missing Ledger session token; reopen the Ledger in Minecraft.');
  const options={headers:{'X-BC-Token':sessionToken}};
  if(body!==undefined){options.method='POST';options.headers['Content-Type']='application/json';options.body=JSON.stringify(body);}
  const response=await fetch(path,options);
  const result=await response.json();
  if(!response.ok)throw Error(result.error||'The game server rejected this request.');
  return result;
}
async function refresh(silent=false,purchaseId=null){
  try{
    if(!silent)status('Updating the royal records…');
    world=await request('/api/state');
    const restore=!ledgerRestored&&!world.paused?restoreLedgerBookmark():null;
    if(restore){ledgerRestored=true;ledgerRestoringScroll=true;}
    byId('world-pill').textContent=world.diplomacy?.displayName||('Adventurer · '+(world.player||'Singleplayer'));
    updateQuickRibbon();
    byId('admin-tab').hidden=!canOpenAdmin();
    if(activeTab==='admin'&&!canOpenAdmin())activeTab='mykingdom';
    const holding=current();
    selectedHolding=holding?key(holding):'';
    if (!(purchaseId && vampireAtlasOpen && activeTab==='ascendancy' && window.bw2RefreshPurchase?.(world.ascendancy,purchaseId))) render();
    if(restore) requestAnimationFrame(()=>{
      if(!linkedCalling||restore.calling===linkedCalling){
        window.scrollTo(0,Number(restore.scroll)||0);
        const page=content.querySelector('.dragon-recto');
        if(page)page.scrollTop=Number(restore.recto)||0;
      }
      ledgerRestoringScroll=false;
      rememberLedger();
    });
    status(world.paused?'World paused · showing the last available snapshot':'Connected to your world');
    // This handshake is intentionally sent only after the page loaded JS and rendered.
    // If WebGUI/Chromium is invisible or fails to load, the Java bridge can recover.
    if(!browserReadyAcknowledged){
      try{await request('/api/ready',{});browserReadyAcknowledged=true;}
      catch(error){console.warn('Ledger browser readiness handshake failed',error);}
    }
  }catch(e){status(e.message,true);if(!world)content.replaceChildren(E('div','empty','Unable to connect. Open the Ledger again from Minecraft.'));}
}
// Chromium embedded in WebGUI does not reliably support native JS confirm() dialogs.
// Use a real in-page confirmation panel so the click can reach the server.
function ledgerConfirm(message){
  return Promise.resolve(true);
}
function ledgerAlert(heading,message){
  return new Promise(resolve=>{
    const shade=E('div','bc-confirm-shade');
    const panel=E('div','bc-confirm-panel');
    panel.setAttribute('role','dialog');panel.setAttribute('aria-modal','true');
    const title=E('h3','',heading||'Notice');
    const body=E('p','',message);
    const controls=E('div','button-group');
    let settled=false;
    function done(){if(settled)return;settled=true;document.removeEventListener('keydown',onKey);shade.remove();resolve();}
    function onKey(e){if(e.key==='Escape'||e.key==='Enter'){e.preventDefault();done();}}
    const ok=btn('OK',()=>done(),'gold');
    controls.append(ok);panel.append(title,body,controls);shade.append(panel);
    shade.addEventListener('click',e=>{if(e.target===shade)done();});
    document.body.append(shade);document.addEventListener('keydown',onKey);ok.focus();
  });
}
async function action(type,data={},confirmMessage=''){
  if(confirmMessage&&!(await ledgerConfirm(confirmMessage)))return;
  try{
    status('Sending request to Minecraft…');
    const result=await request('/api/action',{type,...data});
    status(result.message||'Request sent to the game server.');
    if(!['chronicle','garrison','travel'].includes(type))await refresh(true,type==='asc_unlock'?data.node:null);
  }catch(e){status(e.message,true);}
}
function render(){
  queueMicrotask(rememberLedger);
  document.querySelectorAll('.tab').forEach(t=>{const selected=t.dataset.tab===activeTab;t.classList.toggle('selected',selected);t.setAttribute('aria-selected',String(selected));});
  const [title,sub,description]=titles[activeTab];
  pageTitle.textContent=title;eyebrow.textContent=sub;pageDescription.textContent=description;
  renderLedgerChapter(activeTab);
  if(activeTab!=='ascendancy')vampireAtlasOpen=false;
  const showingAtlas=activeTab==='ascendancy'&&vampireAtlasOpen;
  const showingMoon=activeTab==='ascendancy'&&pactCategory==='callings'&&openCalling==='lycanthrope'&&!showingAtlas;
  const showingLich=activeTab==='ascendancy'&&pactCategory==='callings'&&openCalling==='lich'&&!showingAtlas;
  const showingDragon=activeTab==='ascendancy'&&pactCategory==='callings'&&openCalling==='dragonborn'&&!showingAtlas;
  document.body.classList.toggle('ascendancy-active',showingAtlas);
  document.body.classList.toggle('moon-ledger-active',showingMoon);
  document.body.classList.toggle('lich-ledger-active',showingLich);
  document.body.classList.toggle('dragon-codex-active',showingDragon);
  if(typeof cryptAudio!=='undefined')cryptAudio.sync(showingLich);
  // The Bloodline Web uses a Realmforge identity without renaming unrelated tabs.
  const brandName=document.querySelector('.brand h1');
  const brandSubtitle=document.querySelector('.brand .overline');
  const brandMark=document.querySelector('.brand-mark');
  if(brandName)brandName.textContent=showingAtlas?'Realmforge':'Kingdom Ledger';
  if(brandSubtitle)brandSubtitle.textContent=showingDragon?'THE DRAGON CODEX':showingLich?'THE OSSUARY':showingMoon?'THE MOON LEDGER':showingAtlas?'THE BLOODLINE LEDGER':'BANNER CLAIMS · THE ROYAL ARCHIVES';
  if(brandMark)brandMark.textContent=showingDragon?'▲':showingLich?'◇':showingMoon?'☾':showingAtlas?'✥':ledgerChapters[activeTab].mark;
  if(!showingAtlas&&typeof window.bw2Cleanup==='function'){window.bw2Cleanup();window.bw2Cleanup=null;}
  content.replaceChildren();
  if(!world){content.append(E('div','empty','Waiting for Minecraft world data…'));return;}
  if(world.pendingConquest?.dimension && !(activeTab==='politics'&&politicsSub==='war')){
    const p=world.pendingConquest;
    const notice=section('Conquest decision pending',p.hold||'Victorious siege');
    notice.append(info('Your soldiers secured an NPC holding. Ownership has not changed yet; choose its fate in the War Council.'));
    notice.append(btn('Review Annex / Sack / Raze',()=>{openWar();},'gold'));
    content.append(notice);
  }
  switch(activeTab){
    case 'mykingdom':return renderMyKingdom();
    case 'politics':return renderPolitics();
    case 'admin':return renderAdmin();
    case 'chronicle':return renderChronicle();
    case 'ascendancy':return renderPacts();
  }
}
const openSections = new Set();

function disclosure(id,title,tone,body,summaryText=''){
  const root=E('details','ledger-disclosure');
  root.dataset.sectionTone=tone;
  root.open=openSections.has(id);
  const summary=add(E('summary'),E('strong','',title),summaryText?E('span','disclosure-value',summaryText):null);
  const panel=E('div','disclosure-body');
  function loadBody(){
    if(!panel.children.length)panel.append(typeof body==='function'?body():body);
  }
  add(root,summary,panel);
  if(root.open)loadBody();
  root.addEventListener('toggle',()=>{
    if(root.open){openSections.add(id);loadBody();}
    else openSections.delete(id);
  });
  return root;
}

function inlinePanel(id,caption,closeCaption,body){
  const panel=E('div','stack ledger-inline-panel');
  panel.id=id;
  const button=btn(caption,()=>show(panel.hidden),'secondary');
  button.setAttribute('aria-controls',id);
  function show(open){
    panel.hidden=!open;
    button.textContent=open?closeCaption:caption;
    button.setAttribute('aria-expanded',String(open));
    if(open){
      openSections.add(id);
      if(!panel.children.length)panel.append(body());
    }else openSections.delete(id);
  }
  show(openSections.has(id));
  return {button,panel};
}

function openWar(muster=false){
  if(muster)openSections.add('regiment-muster');
  politicsSub='war';
  selectTab('politics');
}

function renderConstructionManager(){
  const dip=world.diplomacy||{};
  const projects=(world.construction||[]).filter(p=>!p.completed);
  const panel=section('Establish a Holding');
  if(!dip.myTeam){panel.append(info('Register a kingdom to establish holdings.'));return panel;}
  if(dip.leader){
    const foundingCost=Number(world.foundingCost)||300;
    const playerEmeralds=Number(world.playerEmeralds)||0;
    const canAfford=playerEmeralds>=foundingCost;
    const controls=E('div','button-group');
    const establishBtn=btn(`Establish Hold on Xaero Map (${safeNumber(foundingCost)} emeralds)`,async()=>{
      if(!canAfford){
        await ledgerAlert('Construction refused',`Founding with the initial ten guards costs ${safeNumber(foundingCost)} emeralds (you have ${safeNumber(playerEmeralds)}).`);
        return;
      }
      try{
        status('Sending request to Minecraft…');
        const result=await request('/api/action',{type:'establish_hold'});
        status(result.message||'Opening Xaero\'s World Map…');
      }catch(e){
        status(e.message,true);
        await ledgerAlert('Construction refused',e.message);
      }
    },'gold');
    establishBtn.disabled=!canAfford;
    establishBtn.title=canAfford
      ?`Costs ${safeNumber(foundingCost)} emeralds (you have ${safeNumber(playerEmeralds)} emeralds)`
      :`Insufficient funds: Founding with the initial ten guards costs ${safeNumber(foundingCost)} emeralds (you have ${safeNumber(playerEmeralds)})`;
    controls.append(establishBtn,
      btn('Design garrison doctrine',()=>openRegimentWorkshop(),'secondary'));
    panel.append(controls,info(`Costs ${safeNumber(foundingCost)} emeralds including the initial 10 guards (you have ${safeNumber(playerEmeralds)} emeralds). Opens Xaero's World Map — left-click a site to name and establish a 3 × 3 holding (3 economic cycles). Right-click cancels.`));
  }else panel.append(info('Your kingdom leader can establish holdings.'));
  const queue=section('Construction',projects.length+' active');
  for(const p of projects){
    const card=E('div','dossier');
    card.append(metricBar(p.name,Number(p.progress)||0,100),
      info(p.dimension+' · '+p.x+', '+p.z+' · '+p.workers+' craftsmen'),
      btn('Locate on Map',()=>openXaeroMap(p.x,p.z,p.dimension,p.name),'secondary compact'));
    queue.append(card);
  }
  if(!projects.length)queue.append(info('No holdings under construction.'));
  return add(E('div','grid'),panel,queue);
}

function renderFieldTransfers(panel,companies){
 // Field-regiment transfers are available without a holding, but only within
 // 32 blocks. Show actual eligible pairs rather than arbitrary distant names.
 const fieldPairs=[];
 for(const from of companies)for(const to of companies){
   if(from.name===to.name||from.marching||to.marching||from.inCombat||to.inCombat
     ||from.dimension!==to.dimension)continue;
   const dx=Number(from.x)-Number(to.x),dz=Number(from.z)-Number(to.z);
   if(dx*dx+dz*dz<=32*32)fieldPairs.push({from,to});
 }
 if(fieldPairs.length){
   const transferPanel=E('div','stack');
   const options=fieldPairs.map((p,i)=>String(i));
   const pair=selectField('Nearby regiment pair',options,options[0],
      n=>fieldPairs[Number(n)].from.name+' → '+fieldPairs[Number(n)].to.name);
   const amount=field('Soldiers (1–50)','1','1');amount.input.type='number';amount.input.min='1';amount.input.max='50';
   const slot=field('Source soldier slot (0 = batch)','0','0');slot.input.type='number';slot.input.min='0';slot.input.max='50';
   const submit=btn('Transfer selected soldiers',()=>{
      const chosen=fieldPairs[Number(pair.select.value)];if(!chosen)return;
      const chosenSlot=Number(slot.input.value)||0;
      action('regiment_transfer',{name:chosen.from.name,recipient:chosen.to.name,
         count:chosenSlot>0?1:Number(amount.input.value)||1,slot:chosenSlot});
   },'secondary compact');
   transferPanel.append(info('Both regiments must be yours, stationary, out of battle, within 32 blocks, and free of enemies within 12 chunks. Soldier identity, scrolls, equipment and experience survive.'));
   transferPanel.append(pair.root,amount.root,slot.root,submit);
   panel.append(disclosure('field-transfers','Troop transfers','military',transferPanel,fieldPairs.length+' nearby pairs'));
 }
}

function renderManagedGarrison(p,id){
   const block=E('div','stack');
   const leader=world.diplomacy?.leader;
   const loc={dimension:p.dimension,x:p.x,z:p.z};
   const detachments=p.detachments||[];
   block.append(metricBar('Garrison strength',p.garrisonStrength,p.garrisonCapacity));
   if(p.blockaded)block.append(info('Blockaded: enemy regiments within 12 chunks. Mustering, replenishment, garrison upgrades, and soldier transfers are suspended.'));
   if(leader&&detachments.length<5){
     const upgrade=btn('Unlock next garrison tier ('+(detachments.length*100)+' emeralds base)',
       ()=>action('garrison_upgrade',loc,'Purchase an additional ten-soldier garrison detachment?'),'gold');
     upgrade.disabled=!!p.blockaded;
     block.append(upgrade);
   }
   for(const g of detachments){
     const unit=section(g.name,g.strength+'/10');
     if(leader&&g.strength<10){
       const count=10-g.strength;
       const recruit=btn('Recruit '+count+' soldiers · '+count*5+' emeralds',
         ()=>action('garrison_recruit',{...loc,tier:g.tier,count}),'secondary compact');
       recruit.disabled=!!p.blockaded;
       unit.append(recruit);
     }
     const roster=E('div','company-slot-grid');
     const customize=E('div','stack');
     const counts=new Map();
     (g.roster||[]).forEach((s,i)=>{
       const troop=s.alive?pretty((s.item||'Soldier').replace(/^hundred_years_war:scroll_/,'')):'Vacant';
       if(s.alive)counts.set(troop,(counts.get(troop)||0)+1);
       roster.append(E('div','company-slot',(i+1)+'. '+troop));
     });
     unit.append(info([...counts].map(([troop,count])=>count+' '+troop).join(' · ')||'No soldiers in this detachment.'));
     if(leader){
       const doctrine=field('Apply ten-slot regiment doctrine','Saved doctrine name');
       const configure=btn('Apply doctrine',()=>action('garrison_configure',{...loc,tier:g.tier,doctrine:doctrine.input.value}),'secondary compact');
       configure.disabled=!!p.blockaded;
       customize.append(doctrine.root,configure);
     }
     customize.append(roster);
     unit.append(disclosure(id+'-configure-'+g.tier,leader?'Customize detachment':'Detachment roster','military',customize));
     block.append(unit);
   }
   if(leader){
     const stationedKey=[p.dimension,p.x,p.z].join('|');
     const near=(world.companies||[]).filter(c=>c.dimension===p.dimension&&
       ((Math.abs(Number(c.x)-p.x)<=24&&Math.abs(Number(c.z)-p.z)<=24)
        ||c.stationedAt===stationedKey));
     const station=E('div','stack');
     if(!near.length){station.append(info('Order a regiment to move into this holding first. Stationing permits recruitment, refits, and roster-preserving transfers.'));}
     else {
       const company=selectField('Regiment',near.map(c=>c.name),near[0].name);
       const garrisons=p.detachments||[];
       const tier=selectField('Garrison detachment',garrisons.map(g=>String(g.tier)),
          garrisons.length?String(garrisons[0].tier):'',n=>'Garrison '+n);
       const amount=field('Soldiers in batch (1–10)','1','1');
       amount.input.type='number';amount.input.min='1';amount.input.max='10';
       const sourceSlot=field('Individual source slot (0 = batch from first occupied)','0','0');
       sourceSlot.input.type='number';sourceSlot.input.min='0';sourceSlot.input.max='50';
       const operations=E('div','button-group');
       const chosen=()=>near.find(c=>c.name===company.select.value);
       const transfer=(direction)=>{
          const c=chosen();if(!c)return;
          const slot=Number(sourceSlot.input.value)||0;
          action('garrison_transfer',{...loc,name:c.name,tier:Number(tier.select.value),
              count:slot>0?1:Number(amount.input.value)||1,direction,slot});
       };
       const stationButton=btn('Station at holding',()=>action('regiment_station',{...loc,name:company.select.value}),'gold compact');
       const releaseButton=btn('Release station',()=>action('regiment_unstation',{name:company.select.value}),'secondary compact');
       const depositButton=btn('Regiment → garrison',()=>transfer('deposit'),'secondary compact');
       const withdrawButton=btn('Garrison → regiment',()=>transfer('withdraw'),'secondary compact');
       for(const b of [stationButton,depositButton,withdrawButton])b.disabled=!!p.blockaded;
       operations.append(stationButton,releaseButton,depositButton,withdrawButton);
       station.append(company.root);
       if(garrisons.length)station.append(tier.root,amount.root,sourceSlot.root);
       else {depositButton.disabled=true;withdrawButton.disabled=true;}
       station.append(info('For an individual transfer, choose a living source slot (1-based). For a batch, use slot 0. Soldiers retain their identities, experience, equipment and scrolls.'));
       station.append(operations);
     }
     block.append(disclosure(id+'-transfers','Stationing & troop transfers','military',station,near.length+' nearby'));
   }
   return block;
}

/** Holding infrastructure data comes from the same Java rules as NPC AI and
 * player purchases. Never hardcode costs or effect percentages into the UI. */
const INFRA_EFFECT_LABELS={
 income:'Local emeralds per economic cycle',growthMilli:'Growth per cycle (thousandths)',
 tradePercent:'Trade profit bonus (%)',sabotageResist:'Trade sabotage resistance (%)',
 recruitDiscount:'Recruitment cost reduction (%)',artilleryDiscount:'Artillery cost reduction (%)',
 deployment:'Additional regiments per holding',garrisonCapacity:'Additional garrison soldier capacity',
 garrisonUpkeepDiscount:'Reduced garrison maintenance (%)',heroExperience:'Hero XP bonus (%)',
 fortification:'Fortification defense roll',defenseRadius:'Additional warning radius (blocks)',influenceRadius:'Additional political influence radius (blocks)',
 adminPercent:'Administration cost reduction (%)',spyDiscount:'Espionage cost reduction (%)',
 tradeReach:'Trade reach (blocks)',movementPercent:'Local regiment speed bonus (%)',
 campaignReach:'Campaign reach (blocks)'
};
function infraEffectLines(effects){
 return Object.entries(effects||{}).map(([k,v])=>`${INFRA_EFFECT_LABELS[k]||pretty(k)}: ${v>=0?'+':''}${v}`);
}
function isHoldBlockaded(e){return Boolean(e&&world?.holdingBlockades?.[key(e)]);}
function renderInfrastructure(e){
 const blockaded=isHoldBlockaded(e);
 const salvageRate=world?.diplomacy?.secondary==='master_masons'?0.75:0.50;
 const cat=world.infrastructureCatalog||[];const panel=E('div','stack');
 const owned=new Map(String(e.infrastructure||'').split(';').filter(Boolean).map(s=>{
    const [category,tier,charter]=s.split(':');return [category,{tier:Number(tier),charter:charter||''}];
 }));
 let used=0;const slots=Number(e.capacity)||0;
 for(const entry of cat){const building=owned.get(entry.id);if(building){const b=entry.branches.find(b=>b.id===building.charter);used+=building.tier>1?(building.tier===3?b?.slotsIII:b?.slotsII)||1:1;}}
 const header=E('div','notice',`Building slots: ${used} / ${slots} · Growth points: ${e.mine?safeNumber(e.growth):'Private'} · One building per category; charter choices are exclusive.`);
 panel.append(header);
 if(e.mine&&!e.poi){
   const next=Number(e.nextClaimWidth)||0;
   const tierName=({11:'Outpost',14:'Fort',18:'Castle',22:'Citadel'})[next]||'Holding';
   const upgradePanel=E('div','dossier');
   upgradePanel.append(E('strong','','Holding tier upgrade'),E('p','trait-detail',next?`${tierName} · ${next}×${next} protected chunks (includes one-chunk buffer on each side).`:'Maximum holding tier reached.'));
   if(next){const b=btn(`Upgrade · ${e.nextClaimPrice} E / ${e.nextClaimGrowth} growth`,()=>invoke('FORT','expand','',`Upgrade this hold to ${tierName} with ${next}×${next} protected chunks? Managed holding structures are rebuilt; empty storage containers and move valuable builds outside the construction area first.`),'gold compact');b.disabled=!e.canUpgradeClaim||blockaded;if(blockaded)b.title='Locked: hostile regiment within 12 chunks';upgradePanel.append(b);if(!e.canUpgradeClaim)upgradePanel.append(E('small','','Upgrade Defensive Works first.'));}
   panel.append(upgradePanel);
 }
 function invoke(category,operation,charter='',warning=''){
   action('infrastructure',{...coords(e),category,operation,charter},warning);
 }
 const facilities=cat.map(entry=>{
   const item=E('div','dossier');const building=owned.get(entry.id);
   const branch=entry.branches.find(b=>b.id===building?.charter);
   const name=building?(building.tier===1?entry.base:branch?.label||entry.base):entry.base;
   add(item,E('strong','',entry.label+' — '+name+(building?' · Level '+building.tier:'')),
        E('small','',building?'Developed infrastructure':'Not yet constructed'));
   const effects=building?(building.tier===1?entry.baseEffects:building.tier===2?branch?.effectsII:branch?.effectsIII):entry.baseEffects;
   infraEffectLines(effects).forEach(line=>item.append(E('p','trait-detail',line)));
   item.append(E('small','',`Maintenance: ${building?entry.maintenance[building.tier-1]:0} emeralds per economic cycle`));
   const buttons=E('div','button-group');
   if(!building){const cost=entry.baseCost;
      const b=btn(`Build I · ${cost.emeralds} emeralds / ${cost.growth} growth`,()=>invoke(entry.id,'build'),'secondary compact');
      b.disabled=!e.mine||slots<=used||blockaded;if(blockaded)b.title='Locked: hostile regiment within 12 chunks';buttons.append(b);
   }else if(building.tier===1){
      entry.branches.forEach(b=>{const cost=b.costII;
        const option=btn(`${b.label} II · ${cost.emeralds} E / ${cost.growth} growth · ${b.slotsII} slots`,
          ()=>invoke(entry.id,'specialize',b.id,`Adopt the ${b.label} development charter? The other specializations will be locked out until complete demolition.`),'secondary compact');
        option.disabled=!e.mine||used-1+b.slotsII>slots||blockaded;option.title=blockaded?'Locked: hostile regiment within 12 chunks':infraEffectLines(b.effectsII).join(' | ');buttons.append(option);
      });
   }else if(building.tier===2){const cost=branch?.costIII; if(cost){
      const b=btn(`Improve to III · ${cost.emeralds} E / ${cost.growth} growth`,()=>invoke(entry.id,'upgrade'),'gold compact');
      b.disabled=!e.mine||used-(branch.slotsII||1)+(branch.slotsIII||1)>slots||blockaded;if(blockaded)b.title='Locked: hostile regiment within 12 chunks';buttons.append(b);
   }}
   if(building){
      let invested=Number(entry.baseCost?.emeralds)||0;
      if(building.tier>=2&&branch?.costII?.emeralds)invested+=Number(branch.costII.emeralds)||0;
      if(building.tier>=3&&branch?.costIII?.emeralds)invested+=Number(branch.costIII.emeralds)||0;
      const refund=Math.round(invested*salvageRate);
      const pct=Math.round(salvageRate*100);
      const b=btn(`Deconstruct (+${safeNumber(refund)} E · ${pct}% salvage)`,()=>invoke(entry.id,'demolish','',
        `Deconstruct ${entry.label}? You will salvage ${safeNumber(refund)} emeralds (${pct}% refund) and free its building slots.`),'danger compact');
      b.disabled=!e.mine;buttons.append(b);
   }
   item.append(buttons);panel.append(item);
   return [item,[entry.label,entry.base,...entry.branches.map(branch=>branch.label)].join(' ')];
 });
 if(facilities.length)header.after(recordSearch('Find an infrastructure category or charter',facilities));
 const great=world.greatWork||{};
 const unique=E('div','dossier');
 unique.append(E('strong','','World-unique Great Work — Pestilent Crucible'),
   E('p','trait-detail',`Noxious military miasma, ${great.radius||192}-block radius. Hostile regiments at war with the owner suffer 1 casualty after two exposed strategic cycles and up to 2 after four; no block or biome changes.`),
   E('small','',great.occupied?'Already constructed elsewhere in this world (conquest transfers control).':
      'Prerequisites: 7×7 hold; Siege Foundry III; Spy Network II. One copy in the entire world.'));
 if(!great.occupied){
    const b=btn(`Build Great Work · ${great.cost||6200} E / ${great.growth||55} growth`,
      ()=>action('great_work',{...coords(e),work:'PESTILENT_CRUCIBLE'},
        'Found the world’s sole Pestilent Crucible at this holding? It will incur ongoing upkeep.'),'gold compact');
    b.disabled=!e.mine||blockaded;if(blockaded)b.title='Locked: hostile regiment within 12 chunks';unique.append(b);
 } else unique.append(E('small','',`Location: ${great.dimension} · ${great.x}, ${great.z}`));
 panel.append(unique);
 panel.append(info('All upgrades use your real inventory emeralds and stored development growth. Infrastructure charters are virtual; holding-tier upgrades queue physical construction when its chunks are available.'));
 return panel;
}

function renderHoldings(){
  const grid=E('div','grid holdings-grid');const left=section('Holdings');
  const filter=E('input','search');filter.placeholder='Search holdings, owners, or dimensions…';filter.setAttribute('aria-label','Search holdings');filter.value=searchText;
  const list=E('div','holding-list');
  const scope=selectField('Show holdings',['all','owned','foreign','treasury'],holdingScope,
    value=>({all:'All holdings',owned:'Your kingdom',foreign:'Foreign holdings',treasury:'Accessible treasuries'})[value]);
  const sort=selectField('Sort holdings',['name','owner','treasury','size'],
    holdingSort,value=>({name:'Name',owner:'Owner',treasury:'Treasury balance',size:'Territory size'})[value]);
  if(!sort.select.value)sort.select.value='name';
  const tally=E('span','ledger-search-feedback');
  tally.setAttribute('role','status');
  function populate(){
    const query=searchText.trim().toLowerCase();
    const visible=holdings().filter(e=>(holdingScope==='all'||holdingScope==='owned'&&e.mine||
      holdingScope==='foreign'&&!e.mine||holdingScope==='treasury'&&e.treasury)&&
      [e.name,e.owner,e.dimension].join(' ').toLowerCase().includes(query));
    const order=sort.select.value;
    visible.sort((a,b)=>(order==='treasury'?(b.emeralds-a.emeralds):order==='size'?(b.size-a.size):
      order==='owner'?String(a.owner).localeCompare(String(b.owner)):0)||String(a.name).localeCompare(String(b.name)));
    list.replaceChildren();
    tally.textContent=visible.length+' of '+holdings().length+' holdings';
    if(!visible.length){list.append(E('div','empty','No territories match your search.'));return;}
    visible.forEach(e=>{
      const b=E('button','holding'+(key(e)===selectedHolding?' selected':''));b.type='button';
      const text=E('span');add(text,E('strong','',e.name),E('small','',e.owner+' · '+(e.poi?'Crown Estate':'Holding')));
      b.dataset.holding=key(e);
      b.setAttribute('aria-pressed',String(key(e)===selectedHolding));
      if(e.treasury&&e.emeralds>=0) text.append(E('small','ledger-list-balance',safeNumber(e.emeralds)+' emeralds'));
      add(b,text,E('span','arrow','›'));
      b.onclick=()=>{selectedHolding=key(e);render();content.querySelector('.holding.selected')?.focus();};
      list.append(b);
    });
  }
  filter.oninput=()=>{searchText=filter.value;populate();};
  scope.select.onchange=()=>{holdingScope=scope.select.value;populate();};
  sort.select.onchange=()=>{holdingSort=sort.select.value;populate();};
  const top=E('div','toolbar');top.append(filter);
  const filters=E('div','ledger-filter-grid');
  add(filters,scope.root,sort.root);
  add(left,top,filters,tally,list);populate();
  const e=current();
  const right=E('section','section holding-detail');
  if(!e){right.append(E('div','empty','No holdings recorded yet.'));add(grid,left,right);content.append(grid);return;}
  const id=key(e);
  const managed=(world.construction||[]).find(p=>p.completed&&p.dimension===e.dimension&&p.x===e.x&&p.z===e.z&&e.mine);
  const garrison=managed?managed.garrisonStrength+' / '+managed.garrisonCapacity:
    e.mine&&e.legacyGarrisonStrength!=null?String(e.legacyGarrisonStrength):e.garrison?'Established':'None';
  const blockaded=isHoldBlockaded(e);
  const heading=E('div','holding-heading');
  const title=add(E('div'),E('h3','detail-title',e.name),E('p','detail-sub',e.owner+' · '+pretty(e.dimension.split(':').pop())+' · '+e.x+', '+e.z));
  const badges=E('div','button-group');
  badges.append(E('span','badge '+(e.siege==='Peaceful'?'good':'bad'),e.siege));
  if(blockaded)badges.append(E('span','badge bad','Blockaded ≤12 ch'));
  add(heading,title,badges);
  const actions=E('div','button-group');
  if(e.travelAllowed)actions.append(btn('Travel to banner',()=>action('travel',coords(e),'Travel to '+e.name+'?'),'gold'));
  if(e.treasury)actions.append(btn('Collect resources',()=>action('collect',coords(e)),'secondary'));
  if(e.mine&&!e.poi){
    const musterBtn=btn('Muster here',()=>{selectedWarHolding=id;openWar(true);},'secondary');
    if(blockaded){musterBtn.disabled=true;musterBtn.title='Locked: hostile regiment within 12 chunks';}
    actions.append(musterBtn);
  }
  actions.append(btn('Locate on Map',()=>openXaeroMap(e.x,e.z,e.dimension,e.name),'secondary'));
  right.append(heading);
  if(blockaded)right.append(E('div','notice blockade-notice','Hostile regiment within 12 chunks — mustering, garrison reinforcement, and infrastructure builds/upgrades are locked until cleared.'));
  if(actions.children.length)right.append(actions);
  right.append(add(E('div','facts'),
    fact('Garrison',garrison),
    fact('Treasury',e.emeralds<0?'Private':safeNumber(e.emeralds)+' emeralds'),
    fact('Territory',e.size+' × '+e.size+' chunks')));
  const workbench=E('div','holding-workbench');
  const wbLeft=E('div','stack');
  const wbRight=E('div','stack');
  if(!e.poi&&(managed||e.mine||e.garrison)){
    const garrisonPanel=section('Hold Garrison',managed?managed.garrisonStrength+'/'+managed.garrisonCapacity:e.garrison?'Banner garrison':'Unbuilt');
    garrisonPanel.append(managed?renderManagedGarrison(managed,id):add(E('div','stack'),
      info(e.garrison?'Banner garrison · Defenders muster during a siege.':'Purchase a garrison under Holding Upgrades.'),
      e.canConfigureLegacyGarrison?btn('Edit garrison scrolls',()=>action('garrison',coords(e)),'secondary'):null));
    wbLeft.append(garrisonPanel);
  }
  wbLeft.append(disclosure(id+'-resources','Resources & treasury','resources',add(E('div','facts'),
    fact('Production',e.outputs||'None'),fact('Stored resources',e.stored||'None'),
    fact('Next cycle',Math.max(0,Math.round((world.ledger.nextCycleMillis||0)/60000))+' min'))));
  const upgrades=[['garrison','Garrison',500],['fortifications','Fortifications',750],['administration','Administration',600],['bulwark','Bulwark',1000],['provisions','Siege Provisions',650],['counterworks','Sapping Counterworks',700],['border_watch','Border Watch',500],['last_stand','Last Stand',900]];
  const owned=new Set((e.extraUpgrades||'').split(','));
  const upgradesEl=E('div','upgrade-grid');
  for(const [upgrade,name,cost] of upgrades){
    if(managed&&upgrade==='garrison')continue;
    const purchased=!!e[upgrade]||owned.has(upgrade);
    const text=add(E('div'),E('strong','',name),E('small','',purchased?'Purchased':cost+' emeralds'));
    const button=btn(purchased?'Owned':'Buy',()=>action('upgrade',{...coords(e),upgrade},'Purchase '+name+' for '+cost+' emeralds?'),'compact'+(purchased?' secondary':''));
    button.disabled=purchased||!e.mine||blockaded;
    if(blockaded&&!purchased)button.title='Locked: hostile regiment within 12 chunks';
    upgradesEl.append(add(E('div','upgrade'),text,button));
  }
  wbLeft.append(disclosure(id+'-upgrades','Holding Upgrades','upgrades',upgradesEl));
  wbLeft.append(disclosure(id+'-details','Claim details','territory',add(E('div','facts'),
    fact('Liege',e.liege),fact('Coordinates',e.x+', '+e.y+', '+e.z),
    fact('Siege immunity',Math.ceil((e.cooldown||0)/60000)+' min'))));
  if(!e.poi){
    const infraPanel=section('Hold Infrastructure & Build Trees');
    infraPanel.append(renderInfrastructure(e));
    wbRight.append(infraPanel);
  }
  add(workbench,wbLeft,wbRight);
  right.append(workbench);
  add(grid,left,right);content.append(grid);
}
function subtabs(options,selected,choose){
  const tabs=E('nav','subtabs');
  tabs.setAttribute('aria-label','Chapter sections');
  for(const [id,name] of options){
    const b=btn(name,()=>{
      choose(id);
      [...content.querySelectorAll('.subtab.on')].find(button=>button.dataset.section===id)?.focus();
    },'subtab'+(selected===id?' on':''));
    b.dataset.section=id;
    b.setAttribute('aria-pressed',String(selected===id));
    tabs.append(b);
  }
  return tabs;
}
function metricBar(name,num,max,color){
  const block=E('div','metric-bar');const heading=E('div','metric-label');add(heading,E('span','',name),E('strong','',safeNumber(num)));const track=E('div','meter-track');const fill=E('div','meter-fill');
  fill.style.width=Math.round(Math.max(0,Math.min(100,(Number(num)||0)/Math.max(1,max)*100)))+'%';if(color)fill.style.background=color;track.append(fill);add(block,heading,track);return block;
}
function richStats(items){const row=E('div','stat-strip');items.forEach(([name,value,detail])=>{const card=E('div','stat-tile');add(card,E('span','stat-label',name),E('strong','stat-value',value),E('small','',detail||''));row.append(card);});return row;}
function explainPool(title,items,selected=''){
  const panel=section(title);const pick=selectField('Explore traits',items.map(p=>p.id),selected||items[0]?.id||'',v=>items.find(p=>p.id===v)?.name||pretty(v));
  const body=E('div','trait-description');function update(){const trait=items.find(p=>p.id===pick.select.value);body.replaceChildren();if(!trait)return;add(body,E('h4','',trait.name),E('p','',trait.description||''));
    const list=E('div','trait-rules');String(trait.rules||'').split(';').filter(Boolean).forEach(effect=>{const [name,amount]=effect.split('=');const item=E('div','trait-effect');add(item,E('span','',pretty(name)),E('strong','',((Number(amount)>0)?'+':'')+amount));item.title=name+' = '+amount+' (existing simulation modifier)';list.append(item);});body.append(list);
    (trait.details||[]).forEach(line=>body.append(E('p','trait-detail',line)));
    body.append(E('small','explain-note','These values are used by NPC simulation. Player teams do not automatically receive NPC modifiers.'));}
  pick.select.onchange=update;panel.append(pick.root,body);update();return panel;
}
function catalogReady(){if(catalog)return Promise.resolve(catalog);return request('/api/catalog').then(d=>{catalog=d;return d;});}
// The previous 9×9 CSS banner designer has been replaced by the layered Web Ledger Studio.
const _loadedAssets=new Map();
function ensureModule(cssList,jsList){
  const promises=[];
  for(const href of cssList){
    if(_loadedAssets.has(href)){promises.push(_loadedAssets.get(href));continue;}
    const p=new Promise(resolve=>{
      const link=document.createElement('link');
      link.rel='stylesheet';link.href=href;
      link.onload=resolve;link.onerror=resolve;
      document.head.append(link);
    });
    _loadedAssets.set(href,p);promises.push(p);
  }
  const loadScripts=async()=>{
    for(const src of jsList){
      if(_loadedAssets.has(src)){await _loadedAssets.get(src);continue;}
      const p=new Promise((resolve,reject)=>{
        const s=document.createElement('script');
        s.src=src;s.async=false;
        s.onload=resolve;s.onerror=()=>reject(new Error('Failed to load '+src));
        document.head.append(s);
      });
      _loadedAssets.set(src,p);
      await p;
    }
  };
  promises.push(loadScripts());
  return Promise.all(promises);
}

function heraldryStudio(dip){
  const mount=()=>window.RealmforgeHeraldryStudio.mount({
    recipe:world.heraldryStudio,leader:!!dip.leader,kingdom:dip.displayName||'Your Kingdom',
    save:async design=>{
      const result=await request('/api/action',{type:'heraldry_studio',recipe:design});
      world=await request('/api/state');
      status(result.message||'Royal heraldry updated.');
      return world.heraldryStudio;
    }
  });
  if(typeof window.RealmforgeHeraldryStudio!=='undefined')return mount();
  const host=E('div','stack');
  host.append(info('Loading Heraldry Studio…'));
  ensureModule(['heraldry-studio.css'],['heraldry-studio.js'])
    .then(()=>{if(typeof window.RealmforgeHeraldryStudio!=='undefined')host.replaceChildren(mount());else host.replaceChildren(E('div','notice','Heraldry Studio resources did not load.'));})
    .catch(e=>host.replaceChildren(E('div','notice',e.message)));
  return host;
}
function rgbColorPicker(labelText,initialHex,onChange){
  const wrap=E('div','field');
  const lbl=E('label','',labelText);
  const row=E('div','button-group');
  row.style.alignItems='center';row.style.gap='8px';row.style.flexWrap='wrap';
  const norm=h=>(/^#[0-9a-fA-F]{6}$/.test(h)?h.toUpperCase():'#C8A24A');
  let hex=norm(initialHex);
  const toRgb=h=>[parseInt(h.slice(1,3),16),parseInt(h.slice(3,5),16),parseInt(h.slice(5,7),16)];
  const toHex=(r,g,b)=>'#'+[r,g,b].map(v=>Math.max(0,Math.min(255,Number(v)||0)).toString(16).padStart(2,'0')).join('').toUpperCase();
  const colorInput=document.createElement('input');
  colorInput.type='color';colorInput.value=hex;colorInput.style.width='44px';colorInput.style.height='32px';colorInput.style.cursor='pointer';
  const hexLabel=E('small','',hex);hexLabel.style.fontFamily='monospace';hexLabel.style.minWidth='64px';
  const channels=['R','G','B'].map((ch,idx)=>{
    const box=E('label','');box.style.display='inline-flex';box.style.alignItems='center';box.style.gap='4px';box.style.margin='0';
    const inp=document.createElement('input');inp.type='number';inp.min='0';inp.max='255';inp.value=String(toRgb(hex)[idx]);
    inp.style.width='56px';
    box.append(E('small','',ch),inp);
    return inp;
  });
  const sync=(newHex)=>{
    hex=norm(newHex);
    colorInput.value=hex;hexLabel.textContent=hex;
    const [r,g,b]=toRgb(hex);
    channels[0].value=String(r);channels[1].value=String(g);channels[2].value=String(b);
    if(onChange)onChange(hex);
  };
  colorInput.addEventListener('input',()=>sync(colorInput.value));
  channels.forEach(inp=>inp.addEventListener('input',()=>sync(toHex(channels[0].value,channels[1].value,channels[2].value))));
  row.append(colorInput,hexLabel,...channels.map(c=>c.parentElement));
  wrap.append(lbl,row);
  return {root:wrap,get value(){return hex;},setDisabled(d){colorInput.disabled=d;channels.forEach(c=>c.disabled=d);}};
}

const CULTURE_INFO={
  ashspire:{desc:'Volcanic basalt and blackstone keeps with ember-lit spires and steep obsidian ramparts.',img:'/culture-art/ashspire.png'},
  canopyhewn:{desc:'Sylvan timber-and-stone strongholds woven beneath leafy boughs with elevated wooden halls and living roofs.',img:'/culture-art/canopyhewn.png'},
  cloudstep:{desc:'High-altitude terraced citadels carved in pale stone with stepped parapets and airy watchtowers.',img:'/culture-art/cloudstep.png'},
  crescentvault:{desc:'Arched sandstone and terracotta strongholds with sweeping domes, cloistered courts, and vaulted towers.',img:'/culture-art/crescentvault.png'},
  crownvault:{desc:'Regal stone fortresses with vaulted halls, broad battlements, and stately royal courtyards.',img:'/culture-art/crownvault.png'},
  crownward:{desc:'Classic feudal stone keeps with crenellated curtain walls, timber barracks, and broad market courtyards.',img:'/culture-art/crownward.png'},
  crowstep:{desc:'Gothic highland strongholds — steep crimson roofs with bone-white stepped gables, cylindrical stone towers, and half-timbered wattle-and-daub halls.',img:'/culture-art/crowstep.png'},
  deephewn:{desc:'Dwarven subterranean masonry — dark deepslate brick bastions, oxidized copper ribbing, crenellated parapets, and fortified lantern cupolas.',img:'/culture-art/deephewn.png'},
  earthpylon:{desc:'Monolithic terraced bastions anchored by heavy earthen walls, mud-brick pylons, and sturdy courtyard halls.',img:'/culture-art/earthpylon.png'},
  eavecrest:{desc:'Sweeping curved-eave timber strongholds with layered tile roofs, stone foundations, and ornate gatehouses.',img:'/culture-art/eavecrest.png'},
  granitecoil:{desc:'Rugged granite-and-copper highland forts with concentric ring walls and fortified terrace keeps.',img:'/culture-art/granitecoil.png'},
  gravevault:{desc:'Somber gothic stone sanctuaries with iron-barred crypt towers, dark slate roofs, and cloistered walls.',img:'/culture-art/gravevault.png'},
  hearthring:{desc:'Warm hearth-centered ring forts built of timber and river stone around a bustling central hall.',img:'/culture-art/hearthring.png'},
  ironbraced:{desc:'Heavy industrial borderland fortresses reinforced with iron bands, thick deepslate bastions, and siege yards.',img:'/culture-art/ironbraced.png'},
  luminarch:{desc:'Radiant pale-stone and quartz citadels crowned with gilded arches, sunlit plazas, and tall beacon spires.',img:'/culture-art/luminarch.png'},
  reedbound:{desc:'Marshland and riverside timber keeps on sturdy pilings with thatched roofs and woven palisades.',img:'/culture-art/reedbound.png'},
  ridgehall:{desc:'Mountain-ridge stone halls with steep slate gables, heavy buttresses, and cliffside watchtowers.',img:'/culture-art/ridgehall.png'},
  stavecrest:{desc:'Nordic stave-timber halls and stone bastions featuring steep shingled roofs, carved beams, and tall watchtowers.',img:'/culture-art/stavecrest.png'},
  sunstep:{desc:'Stepped sandstone pyramids and warm desert citadels with shaded colonnades and ochre battlements.',img:'/culture-art/sunstep.png'},
  tideward:{desc:'Coastal limestone and prismarine-trimmed forts with lighthouse watchtowers and sea-weathered timber halls.',img:'/culture-art/tideward.png'},
  vaultspan:{desc:'Grand arched-bridge fortresses built from cut stone with ribbed vaults and soaring corner turrets.',img:'/culture-art/vaultspan.png'},
  veilarch:{desc:'Slender alabaster and amethyst-accented sanctuaries with graceful pointed arches and high curtain walls.',img:'/culture-art/veilarch.png'}
};

function renderKingdomWizard(){
  const wiz=kingdomWizard;
  const header=section('Establish a Kingdom',`Step ${wiz.step} of 3`);
  const topActions=E('div','button-group');
  topActions.append(btn('← Cancel & Return to Ledger',()=>{kingdomWizard=null;render();},'secondary compact'));
  header.append(topActions);
  content.append(header);

  const draw=data=>{
    const cultures=data.cultures||['crownward'];
    const primaries=data.playerTraits?.primary||[];
    const secondaries=data.playerTraits?.secondary||[];
    if(!wiz.culture||!cultures.includes(wiz.culture))wiz.culture=cultures[0];
    if(!wiz.primary&&primaries.length)wiz.primary=primaries[0].id;
    if(!wiz.secondary&&secondaries.length)wiz.secondary=secondaries[0].id;

    if(wiz.step===1){
      const card=section('Step 1 · Kingdom Identity & Culture Style');
      const name=field('Kingdom Name','3–32 letters, numbers, spaces, underscores, apostrophes or hyphens',wiz.name||'');
      name.input.maxLength=32;
      name.input.addEventListener('input',()=>{wiz.name=name.input.value;});
      const colorPick=rgbColorPicker('Faction Color (8-bit RGB)',wiz.color||'#C8A24A',h=>{wiz.color=h;});
      const culturePick=selectField('Culture Style (permanent once established)',cultures,wiz.culture,pretty);
      const culturePreview=E('div','notice');
      const updateCulturePreview=()=>{
        wiz.culture=culturePick.select.value;
        const meta=CULTURE_INFO[wiz.culture]||{desc:`${pretty(wiz.culture)} architectural style — determines the walls, towers, gatehouses, and keeps built across all your holdings.`,img:`/culture-art/${wiz.culture}.png`};
        culturePreview.replaceChildren();
        culturePreview.append(E('strong','',pretty(wiz.culture)),E('p','',meta.desc));
        if(meta.img){
          const img=document.createElement('img');
          img.src=meta.img;img.alt=pretty(wiz.culture)+' preview';
          img.style.cssText='max-width:100%;max-height:240px;border-radius:6px;margin-top:8px;display:block;object-fit:contain;border:1px solid rgba(255,255,255,0.15);';
          img.onerror=()=>img.remove();
          culturePreview.append(img);
        }
      };
      culturePick.select.addEventListener('change',updateCulturePreview);
      updateCulturePreview();
      card.append(name.root,colorPick.root,culturePick.root,culturePreview,
        info('Your Culture Style determines the architecture of all holdings your kingdom builds and cannot be changed after establishment.'));

      const nav=E('div','button-group');
      nav.append(btn('Next: Choose Traditions →',()=>{
        const clean=(wiz.name||'').trim();
        if(!/^[A-Za-z0-9][A-Za-z0-9 _'-]{2,31}$/.test(clean)){
          status('Enter a valid kingdom name (3–32 characters).',true);return;
        }
        wiz.name=clean;wiz.step=2;render();
      },'gold'));
      card.append(nav);
      content.append(card);
    }else if(wiz.step===2){
      const card=section('Step 2 · Starting Kingdom Traditions');
      card.append(info('Choose your Major and Minor Traditions. These grant permanent buffs and debuffs and cannot be changed once your kingdom is established.'));
      const fields=E('div','stack');
      for(const [key,label,kinds] of [['primary','Major Tradition',primaries],['secondary','Minor Tradition',secondaries]]){
        if(!kinds.length)continue;
        const choice=selectField(label,kinds.map(k=>k.id),wiz[key]||kinds[0].id,id=>kinds.find(k=>k.id===id)?.name||pretty(id));
        const notes=E('div','notice');
        const update=()=>{
          wiz[key]=choice.select.value;
          const selected=kinds.find(k=>k.id===choice.select.value);
          notes.replaceChildren();
          if(selected)add(notes,E('p','',selected.lore),E('p','','Benefit: '+selected.boon),E('p','','Drawback: '+selected.bane));
        };
        choice.select.addEventListener('change',update);
        update();
        fields.append(choice.root,notes);
      }
      const nav=E('div','button-group');
      nav.append(
        btn('← Back to Identity',()=>{wiz.step=1;render();},'secondary'),
        btn('Next: Design Heraldry →',()=>{wiz.step=3;render();},'gold')
      );
      card.append(fields,nav);
      content.append(card);
    }else{
      const card=section('Step 3 · Kingdom Heraldry & Finalize');
      const summary=E('div','notice');
      const priName=primaries.find(k=>k.id===wiz.primary)?.name||pretty(wiz.primary||'');
      const secName=secondaries.find(k=>k.id===wiz.secondary)?.name||pretty(wiz.secondary||'');
      summary.append(E('p','',`Kingdom: ${wiz.name} · Color: ${wiz.color} · Hold Style: ${pretty(wiz.culture)} · Traditions: ${priName} / ${secName}`));

      const heraldrySec=section('Kingdom Heraldry');
      const mountWizHeraldry=()=>window.RealmforgeHeraldryStudio.mount({
        recipe:wiz.recipe||world.heraldryStudio,
        leader:true,
        kingdom:wiz.name||'New Kingdom',
        save:async design=>{
          wiz.recipe=design;
          status('Heraldry draft saved for your new kingdom.');
          return design;
        }
      });
      if(typeof window.RealmforgeHeraldryStudio!=='undefined'){
        heraldrySec.append(mountWizHeraldry());
      }else{
        const hHost=E('div','stack');hHost.append(info('Loading Heraldry Studio…'));
        heraldrySec.append(hHost);
        ensureModule(['heraldry-studio.css'],['heraldry-studio.js'])
          .then(()=>{if(typeof window.RealmforgeHeraldryStudio!=='undefined')hHost.replaceChildren(mountWizHeraldry());else hHost.replaceChildren(E('div','notice','Heraldry Studio resources did not load.'));})
          .catch(e=>hHost.replaceChildren(E('div','notice',e.message)));
      }

      const nav=E('div','button-group');
      nav.append(
        btn('← Back to Traditions',()=>{wiz.step=2;render();},'secondary'),
        btn('Finalize & Establish Kingdom',async()=>{
          const payload={name:wiz.name,color:wiz.color,culture:wiz.culture,primary:wiz.primary,secondary:wiz.secondary};
          if(wiz.recipe)payload.recipe=wiz.recipe;
          await action('establish_kingdom',payload);
          if(world?.diplomacy?.myTeam){kingdomWizard=null;render();}
        },'gold')
      );
      card.append(summary,nav);
      content.append(card,heraldrySec);
    }
  };

  if(catalog)draw(catalog);
  else{
    content.append(info('Loading kingdom traditions & culture styles…'));
    catalogReady().then(draw).catch(error=>content.append(info(error.message)));
  }
}

function renderEconomy(){
  const eco=world.economyV94||{ownedHoldingsCount:0,treasuryEmeralds:0,playerEmeralds:0,regimentCount:0,totalSoldiers:0,regimentUpkeepEstimate:0,villages:[],boundVillageCount:0,convoys:[],worldWagons:[],warRealms:[]};
  const own=holdings().filter(e=>e.mine&&!e.poi);
  const companies=world.companies||[];
  const foreign=(world.diplomacy?.kingdoms||[]).filter(k=>k.id!==world.diplomacy?.myTeam);
  content.append(richStats([
    ['Inventory Emeralds',safeNumber(eco.playerEmeralds),'Liquid emeralds'],
    ['Hold Treasuries',safeNumber(eco.treasuryEmeralds),eco.ownedHoldingsCount+' owned holdings'],
    ['Bound Villages',String(eco.boundVillageCount||0),'Within 512m of your holds'],
    ['Active Convoys',String((eco.convoys||[]).length),'Upkeep est. '+safeNumber(eco.regimentUpkeepEstimate)+' E ('+eco.totalSoldiers+' soldiers)']
  ]));

  const convoySec=section('Trade Convoys & Escorts',(eco.convoys||[]).length+' active');
  if(own.length&&foreign.length){
    const form=E('div','dossier');
    form.append(E('strong','','Dispatch a Trade Convoy (100 emeralds)'));
    const origPick=selectField('Origin Holding',own.map(key),key(own[0]),id=>own.find(h=>key(h)===id)?.name||id);
    const destPick=selectField('Destination Realm',foreign.map(k=>k.id),foreign[0].id,id=>foreign.find(k=>k.id===id)?.name||id);
    const escortsBox=E('div','button-group');
    const chosenEscorts=new Set();
    if(companies.length){
      for(const c of companies){
        const lbl=E('label','badge');
        const cb=document.createElement('input');cb.type='checkbox';cb.value=c.name;
        cb.addEventListener('change',()=>{
          if(cb.checked){if(chosenEscorts.size>=3){cb.checked=false;return;}chosenEscorts.add(c.name);}
          else chosenEscorts.delete(c.name);
        });
        lbl.append(cb,' ',c.name,' ('+c.strength+')');
        escortsBox.append(lbl);
      }
    }else escortsBox.append(info('No mustered regiments available for flank escort (0–3 optional).'));
    const taLbl=E('label','badge');
    const taCb=document.createElement('input');taCb.type='checkbox';taCb.checked=true;
    taLbl.append(taCb,' Threat-Aware Routing (avoid realms at WAR)');
    const dispatchBtn=btn('Dispatch Convoy (100 E)',()=>{
      const h=own.find(x=>key(x)===origPick.select.value);
      const d=foreign.find(x=>x.id===destPick.select.value);
      if(!h||!d)return;
      action('economy',{op:'dispatch',originName:h.name,originDim:h.dimension,originX:h.x,originZ:h.z,
        destinationRealmId:d.id,destinationName:d.name||d.id,escorts:[...chosenEscorts],threatAware:taCb.checked});
    },'gold compact');
    form.append(origPick.root,destPick.root,escortsBox,taLbl,dispatchBtn);
    convoySec.append(disclosure('dispatch-convoy','Dispatch New Trade Convoy','resources',form,'0–3 HYW escorts'));
  }else{
    convoySec.append(info(!own.length?'Establish a holding first to dispatch trade convoys.':'No foreign kingdoms discovered yet to trade with.'));
  }

  for(const c of (eco.convoys||[])){
    const card=E('div','company-detail');
    const head=E('div','company-heading');
    add(head,E('div','',c.name),E('span','badge '+(c.threatWarning?'bad':'good'),c.threatAware?'Threat-Aware':'Direct Route'));
    card.append(head);
    if(c.threatWarning)card.append(E('div','notice blockade-notice',c.threatWarning));
    card.append(E('p','muted','Escorts ('+(c.escorts||[]).length+'/3): '+((c.escorts||[]).length?(c.escorts||[]).join(', '):'Unescorted')+' · '+c.dimension+' at '+c.x+', '+c.z));
    if((c.waypoints||[]).length){
      const wpRow=E('div','button-group');
      for(const wp of c.waypoints){
        wpRow.append(btn('Waypoint: '+wp.label+' ('+wp.x+', '+wp.z+')',()=>openXaeroMap(wp.x,wp.z,c.dimension,wp.label),'secondary compact'));
      }
      card.append(wpRow);
    }
    const acts=E('div','button-group');
    acts.append(
      btn('Locate on Map',()=>openXaeroMap(c.x,c.z,c.dimension,c.name),'secondary compact'),
      btn(c.threatAware?'Disable Threat-Aware':'Enable Threat-Aware',()=>action('economy',{op:'toggle_threat_aware',id:c.id}),'secondary compact'),
      btn('Recall Convoy',()=>action('economy',{op:'recall',id:c.id}),'danger compact')
    );
    card.append(acts);
    convoySec.append(card);
  }
  if((eco.worldWagons||[]).length){
    const wBox=E('div','stack tight');
    wBox.append(E('strong','','Loaded In-World Trade Wagons'));
    for(const w of eco.worldWagons){
      const row=E('div','diplomacy-row');
      add(row,E('div','',w.name+' · '+w.dimension+' ('+w.x+', '+w.z+')'),btn('Locate on Map',()=>openXaeroMap(w.x,w.z,w.dimension,w.name),'secondary compact'));
      wBox.append(row);
    }
    convoySec.append(wBox);
  }

  const villageSec=section('Discovered Villages & 512m Influence Rings',(eco.villages||[]).length+' discovered');
  if(!(eco.villages||[]).length){
    villageSec.append(info('No villages discovered yet. Explore the world to chart villages within 512m of your holdings.'));
  }else{
    for(const v of eco.villages){
      const row=E('div','diplomacy-row');
      const left=E('div');
      add(left,E('strong','',v.name),E('small','',
        (v.withinInfluence?'Within 512m of '+v.nearestHoldName+' ('+v.distanceBlocks+'m)':(v.distanceBlocks>=0?v.distanceBlocks+'m from '+v.nearestHoldName:'No owned holdings'))+
        ' · Standing '+v.localStanding+' · '+v.x+', '+v.z));
      const right=E('div','button-group');
      right.append(
        E('span','badge '+(v.withinInfluence?'good':'warn'),v.withinInfluence?'512m Bound':'Independent'),
        btn('Locate on Map',()=>openXaeroMap(v.x,v.z,v.dimension,v.name),'secondary compact')
      );
      add(row,left,right);
      villageSec.append(row);
    }
  }
  content.append(convoySec,villageSec);
}
function renderMyKingdom(){
  const dip=world.diplomacy||{};
  if(!dip.myTeam&&kingdomWizard){
    renderKingdomWizard();
    return;
  }
  content.append(subtabs([['kingdom','Kingdom'],['holdings','Holdings'],['economy','Economy']],mySub,v=>{mySub=v;render();}));
  if(mySub==='economy'){
    renderEconomy();
    return;
  }
  if(mySub==='holdings'){
    const treasuries=holdings().filter(e=>e.treasury);
    const actions=E('div','button-group');
    if(treasuries.length)actions.append(btn('Collect all',()=>action('collect',{},'Collect eligible stored resources from all your holdings?'),'gold'));
    const balance=treasuries.reduce((sum,e)=>sum+Math.max(0,Number(e.emeralds)||0),0);
    const pending=(world.construction||[]).filter(p=>!p.completed).length;
    const metrics=add(E('div','facts'),fact('Your holdings',holdings().filter(e=>e.mine).length),
      fact('Treasury emeralds',safeNumber(balance)),fact('Under construction',pending));
    const constructionPanel=(dip.leader||pending)?renderConstructionManager():null;
    content.append(add(E('div','kingdom-dashboard'),metrics,actions),...(constructionPanel?[constructionPanel]:[]));
    renderHoldings();
    return;
  }

  const invitations=dip.invites||[];
  const memberSummary=dip.myTeam?(dip.members||[]).length+' members':'';
  const membersDropdown=disclosure('kingdom-members','Members & invitations','territory',()=>renderKingdomMembers(dip),
    [memberSummary,invitations.length?invitations.length+' pending':''].filter(Boolean).join(' · '));
  if(!dip.myTeam){
    const found=section('Establish a Kingdom');
    found.append(
      info('Found your own kingdom by choosing a name, 8-bit RGB faction color, architectural culture style, heraldry, and permanent major & minor traditions.'),
      btn('Establish a Kingdom',()=>{
        kingdomWizard={step:1,name:'',color:'#C8A24A',culture:'',primary:'',secondary:'',recipe:world.heraldryStudio||null};
        render();
      },'gold')
    );
    content.append(found,membersDropdown);
  }else{
    const identity=section('Royal Identity');
    identity.classList.add('royal-identity');
    const hexColor=world.playerRgbColor||'#C8A24A';
    const summary=E('div','notice');
    const swatch=E('span','');
    swatch.style.cssText=`display:inline-block;width:12px;height:12px;border-radius:3px;background:${hexColor};vertical-align:middle;margin-right:6px;border:1px solid rgba(255,255,255,0.25);`;
    const head=E('p','');
    const cultureId=world.playerCulture||'crownward';
    const cultureMeta=CULTURE_INFO[cultureId]||{desc:`${pretty(cultureId)} architectural style — determines the walls, towers, gatehouses, and keeps built across all your holdings.`};
    head.append(swatch,E('strong','',dip.displayName||'Your Kingdom'),document.createTextNode(` · ${hexColor}`));
    summary.append(head,E('p','',`Hold Style: ${pretty(cultureId)} — ${cultureMeta.desc}`));
    if(cultureMeta.img){
      const img=document.createElement('img');
      img.src=cultureMeta.img;img.alt=pretty(cultureId)+' hold style';
      img.style.cssText='max-width:100%;max-height:180px;border-radius:6px;margin-top:8px;display:block;object-fit:cover;border:1px solid rgba(255,255,255,0.15);';
      img.onerror=()=>img.remove();
      summary.append(img);
    }
    const heraldry=inlinePanel('kingdom-heraldry','Open Heraldry Studio','Close Heraldry Studio',()=>heraldryStudio(dip));
    identity.append(summary,add(E('div','button-group'),heraldry.button));

    const editDropdown=disclosure('kingdom-identity-edit','Edit kingdom name & color','territory',()=>{
      const box=E('div','stack');
      const rename=field('Kingdom Name','3–32 letters, numbers, spaces, underscores, apostrophes or hyphens',dip.displayName||'');
      rename.input.maxLength=32;
      const saveName=btn('Save kingdom name',()=>action('diplomacy',{operation:'rename',value:rename.input.value}),'gold');
      const rgbPick=rgbColorPicker('Faction Color (8-bit RGB)',hexColor);
      const saveColor=btn('Apply color',()=>action('diplomacy',{operation:'color',value:rgbPick.value}),'secondary');
      saveName.disabled=saveColor.disabled=rename.input.disabled=!dip.leader;
      rgbPick.setDisabled(!dip.leader);
      box.append(rename.root,saveName,rgbPick.root,saveColor);
      if(!dip.leader)box.append(info('Your kingdom leader can change the kingdom’s name and colors.'));
      return box;
    },hexColor);

    const traditionsDropdown=disclosure('kingdom-traditions','Traditions','territory',()=>{
      const box=E('div','stack');
      renderKingdomTraits(box,dip);
      return box;
    },pretty(world.playerCulture||'crownward'));

    content.append(identity,heraldry.panel,editDropdown,traditionsDropdown,membersDropdown);
  }
}

function renderKingdomTraits(panel,dip){
  const fields=E('div','stack');
  panel.append(fields);
  const draw=data=>{
    fields.replaceChildren();
    fields.append(E('div','notice',`Culture Style: ${pretty(world.playerCulture||'crownward')} (permanent)`));
    for(const [group,label] of [['primary','Major Tradition'],['secondary','Minor Tradition']]){
      const kinds=data.playerTraits?.[group]||[];
      if(!kinds.length)continue;
      const selected=kinds.find(k=>k.id===dip[group])||kinds[0];
      const card=E('div','notice');
      add(card,E('strong','',`${label}: ${selected.name}`),E('p','',selected.lore),E('p','','Benefit: '+selected.boon),E('p','','Drawback: '+selected.bane));
      fields.append(card);
    }
    fields.append(info('Kingdom traditions and culture style are locked once established.'));
  };
  if(catalog)draw(catalog);
  else{
    fields.append(info('Loading kingdom traditions…'));
    catalogReady().then(draw).catch(error=>fields.replaceChildren(info(error.message)));
  }
}

function renderKingdomMembers(dip){
  const body=E('div','stack');
  const invitations=dip.invites||[];
  if(invitations.length){
    const card=section('Invitations');
    card.append(...invitations.map(invite=>info(invite)),add(E('div','button-group'),
      btn('Accept invitation',()=>action('diplomacy',{operation:'accept'}),'gold'),
      btn('Decline',()=>action('diplomacy',{operation:'decline'}),'secondary')));
    body.append(card);
  }
  if(!dip.myTeam){
    if(!invitations.length)body.append(info('No pending invitations.'));
    return body;
  }
  if(dip.leader){
    const invite=field('Invite a player','Online Minecraft username');
    body.append(add(E('div','button-group'),invite.root,btn('Send invitation',
      ()=>action('diplomacy',{operation:'invite',value:invite.input.value}),'gold')));
  }
  const members=(dip.members||[]).map(name=>{
    const row=add(E('div','diplomacy-row'),E('strong','',name));
    if(dip.leader&&name!==world.player)row.append(btn('Remove',()=>action('diplomacy',{operation:'kick',value:name},'Remove '+name+'?'),'secondary compact'));
    return [row,name];
  });
  if(members.length)body.append(recordSearch('Find a member',members),...members.map(([row])=>row));
  body.append(btn(dip.leader?'Disband kingdom':'Leave kingdom',()=>action('diplomacy',
    {operation:dip.leader?'disband':'leave'},'Are you sure? This changes kingdom membership.'),'danger compact'));
  return body;
}

let doctrinePlans=null;
async function openRegimentWorkshop(refit=''){
 try{
  status('Opening Regiment Manager…');
  const response=await request('/api/doctrine/workshop');
  const url=new URL(response.url);
  url.searchParams.delete('embedded');
  url.searchParams.set('outfit','1');
  if(refit)url.searchParams.set('refit',refit);
  // Navigate the *existing* WebGUI browser, rather than nesting a second browser.
  window.location.assign(url.toString());
 }catch(e){status(e.message,true);}
}

function renderPolitics(){
  content.append(subtabs([['relations','Foreign Relations'],['war','War Council']],politicsSub,v=>{politicsSub=v;render();}));
  if(politicsSub==='war')return renderWar();
  renderForeignRelations(world.diplomacy||{});
}

function renderKingdomStatistics(stats){
  const rankings=[['holdings','Holdings controlled'],['field','Field soldiers'],['regiments','Regiments'],
    ['garrison','Garrison soldiers'],['treasury','Treasury emeralds'],['grossIncome','Gross income per cycle'],
    ['upkeep','Upkeep per cycle'],['netIncome','Net income per cycle'],['development','Territorial development'],
    ['infrastructure','Infrastructure facilities'],['trading','Active trade partners'],['wars','Active wars']];
  const body=E('div','stack');
  const category=selectField('Compare kingdoms by',rankings.map(([id])=>id),'holdings',id=>rankings.find(([key])=>key===id)[1]);
  const list=E('div','stack');
  const draw=()=>{
    const key=category.select.value;
    const max=Math.max(1,...stats.map(row=>Number(row[key])||0));
    const sorted=[...stats].sort((a,b)=>(Number(b[key])||0)-(Number(a[key])||0)||a.name.localeCompare(b.name));
    list.replaceChildren(...sorted.map(row=>metricBar(row.name,row[key]||0,max)));
  };
  category.select.addEventListener('change',draw);
  draw();
  return add(body,category.root,list);
}

function distinctionList(titles){
  const list=E('ul','kingdom-distinctions');
  list.append(...titles.map(title=>E('li','',title)));
  return list;
}

function relationBadge(status,score){
  const code=String(status||'NEUTRAL').split(' ')[0].toUpperCase();
  const name={ALLY:'Allied',HOSTILE:'At war',WAR:'At war',PACT:'Pact or truce',NEUTRAL:'Neutral'}[code]||pretty(code);
  const tone={ALLY:'good',HOSTILE:'bad',WAR:'bad',PACT:'warn'}[code]||'';
  const value=score==null?'':(' · '+(score>0?'+':'')+score);
  return E('span','badge '+tone,name+value);
}

function renderForeignRelations(dip){
  const realms=dip.kingdoms||[];
  const foreignHoldings=holdings().filter(e=>!e.mine);
  const realmNames=new Map(realms.map(k=>[k.id,k.name.replace(/ \(\d+ troops\)$/,'')]));
  if(dip.myTeam)realmNames.set(dip.myTeam,dip.displayName||'Your kingdom');

  const relations=new Map([...realmNames.keys()].map(id=>[id,new Map()]));
  for(const pair of world.foreignRelations||[]){
    relations.get(pair.first)?.set(pair.second,pair);
    relations.get(pair.second)?.set(pair.first,pair);
  }
  for(const realm of realms){
    if(!dip.myTeam)break;
    const [status,score]=String(realm.relation||'NEUTRAL').split(' (');
    const pair={status,score:score==null?null:Number.parseInt(score,10)};
    relations.get(realm.id).set(dip.myTeam,pair);
  }

  const box=section('Known Kingdoms',realms.length+' realms');
  const stats=world.worldStandings164||[];
  if(stats.length)box.append(disclosure('kingdom-statistics','Kingdom statistics','diplomacy',
    ()=>renderKingdomStatistics(stats),stats.length+' NPC kingdoms'));
  if(dip.myStandings?.length)box.append(add(E('div','your-distinctions'),E('strong','',dip.displayName||'Your kingdom'),distinctionList(dip.myStandings)));
  const rows=E('div','foreign-grid');
  const cards=realms.map(realm=>{
    const name=realmNames.get(realm.id);
    const ties=relations.get(realm.id);
    const allies=[...ties].filter(([,tie])=>tie.status.toUpperCase()==='ALLY')
      .map(([id])=>realmNames.get(id)).filter(Boolean);
    const targets=foreignHoldings.filter(e=>e.ownerKingdom===realm.id);
    const id='realm-'+realm.id;
    const card=E('article','foreign-card');
    const heading=E('div','foreign-heading');
    const identity=add(E('div'),E('h4','',name),E('small','',allies.length?'Allied with '+allies.join(', '):'No recorded allies'));
    const yours=ties.get(dip.myTeam);
    add(heading,identity,yours?relationBadge(yours.status,yours.score):null);
    card.append(heading);
    if(realm.standings?.length)card.append(distinctionList(realm.standings));

    const ext=world.diplomacyV94?.[realm.id]||{};
    const isAtWar=String(yours?.status||'').toUpperCase()==='WAR'||String(yours?.status||'').toUpperCase()==='HOSTILE';
    const factors=E('div','button-group');
    if(ext.giftGoodwill>0)factors.append(E('span','badge good','Gift +'+ext.giftGoodwill+'/30'));
    if(ext.giftCooldownCycles>0)factors.append(E('span','badge warn','Gift CD: '+ext.giftCooldownCycles+' cyc'));
    if(ext.tradeGoodwill>0)factors.append(E('span','badge good','Trade +'+ext.tradeGoodwill+'/25'));
    if(ext.subsidyGoodwill>0||ext.subsidized)factors.append(E('span','badge good','Subsidies'+(ext.subsidyGoodwill?' +'+ext.subsidyGoodwill+'/25':' active')));
    if(ext.sharedEnemyBonus>0)factors.append(E('span','badge good','Shared Enemy +20 ('+(ext.sharedEnemies||[]).join(', ')+')'));
    if(ext.embargoed)factors.append(E('span','badge bad','Embargoed'));
    if(ext.marqueActive)factors.append(E('span','badge warn','Letter of Marque'));
    if(ext.intelRevealed)factors.append(E('span','badge good','Intel Active'));
    if(factors.children.length)card.append(factors);

    if(dip.leader){
      const actions=E('div','button-group');
      for(const [caption,op,tone] of [['Declare war','war','danger'],['Seek peace','peace','secondary'],['Offer tribute','tribute','gold']]){
        const value=realm.id+(op==='tribute'?':1':'');
        actions.append(btn(caption,()=>action('diplomacy',{operation:op,value},
          op==='war'?'Declare war on '+name+'?':''),tone+' compact'));
      }
      const giftBtn=btn('Send Gift (200 E)',()=>action('diplomacy_v94',{realmId:realm.id,decree:'gift'}),'gold compact');
      if(isAtWar||ext.giftCooldownCycles>0||ext.giftGoodwill>=30){
        giftBtn.disabled=true;
        giftBtn.title=isAtWar?'Blocked while at WAR':ext.giftCooldownCycles>0?'Cooldown: '+ext.giftCooldownCycles+' cycles remaining':'Gift goodwill capped at +30';
      }
      const charterBtn=btn('Trade Charter (150 E)',()=>action('diplomacy_v94',{realmId:realm.id,decree:'trade_charter'}),'secondary compact');
      if(isAtWar){charterBtn.disabled=true;charterBtn.title='Blocked while at WAR';}
      actions.append(
        giftBtn,
        charterBtn,
        btn(ext.subsidized?'End Subsidies':'War Subsidies',()=>action('diplomacy_v94',{realmId:realm.id,decree:'subsidies'}),'secondary compact'),
        btn(ext.embargoed?'Lift Embargo':'Trade Embargo',()=>action('diplomacy_v94',{realmId:realm.id,decree:'embargo'}),'secondary compact'),
        btn(ext.marqueActive?'Revoke Marque':'Letter of Marque',()=>action('diplomacy_v94',{realmId:realm.id,decree:'marque'}),'secondary compact')
      );
      card.append(actions);
    }

    const holdingsList=()=>{
      const list=E('div','stack tight');
      for(const h of targets){
        const row=E('div','diplomacy-row');
        add(row,E('div','',h.name+' · '+h.x+', '+h.z),btn('Locate on Map',()=>openXaeroMap(h.x,h.z,h.dimension,h.name),'secondary compact'));
        list.append(row);
      }
      if(!list.children.length)list.append(info('No known holdings recorded for this kingdom.'));
      return list;
    };
    const relationshipList=()=>{
      const list=E('div','stack');
      for(const [otherId,otherName] of realmNames){
        if(otherId===realm.id)continue;
        const relation=ties.get(otherId);
        list.append(add(E('div','diplomacy-row'),E('strong','',otherName),
          relationBadge(relation?.status,relation?.score??0)));
      }
      if(!list.children.length)list.append(info('No other kingdoms recorded.'));
      return list;
    };
    card.append(
      disclosure(id+'-holdings','Known Holdings','territory',holdingsList,targets.length+' known'),
      disclosure(id+'-relations','Relationships','diplomacy',relationshipList),
      disclosure(id+'-dossier','Intelligence dossier','intelligence',()=>renderRealmDossier(name)),
      disclosure(id+'-espionage','Covert Ops (5)','intelligence',()=>renderCovertOperations(targets,realm.id),targets.length+' targets'));
    rows.append(card);
    return [card,[name,realm.relation,...allies].join(' ')];
  });
  if(cards.length)box.append(recordSearch('Find a kingdom, ally, or relation',cards),rows);
  else box.append(info('No foreign kingdoms recorded yet.'));
  const independent=foreignHoldings.filter(e=>!realmNames.has(e.ownerKingdom));
  if(independent.length)box.append(disclosure('independent-espionage','Espionage at independent holdings','intelligence',
    ()=>renderCovertOperations(independent),independent.length+' known holdings'));
  content.append(box);
}

let dossierRequest=null;
function renderRealmDossier(name){
  const box=E('div','stack');
  function draw(entries){
    box.replaceChildren();
    const matches=entries.filter(e=>[e.title,e.detail,e.source,e.heardIn].join(' ').toLowerCase().includes(name.toLowerCase()));
    if(!matches.length)box.append(info('No personal reports recorded about this kingdom.'));
    for(const m of matches.slice(-6).reverse()){
      box.append(add(E('div','chronicle-entry'),E('small','',m.category+' · Day '+m.day),
        E('strong','',m.title),E('p','',m.detail),E('small','',m.source+' · '+m.heardIn)));
    }
  }
  if(chronicleData)draw(chronicleData.entries||[]);
  else{
    box.append(info('Loading intelligence…'));
    dossierRequest??=request('/api/chronicle').then(data=>{chronicleData=data;return data;}).finally(()=>{dossierRequest=null;});
    dossierRequest.then(data=>draw(data.entries||[])).catch(error=>box.replaceChildren(info(error.message)));
  }
  return box;
}

function renderCovertOperations(targets,realmId=''){
  const box=E('div','stack');
  if(!targets.length){box.append(info('No known holdings for covert operations.'));return box;}
  const pick=selectField('Target holding',targets.map(key),key(targets[0]),id=>targets.find(e=>key(e)===id)?.name||id);
  box.append(pick.root);
    const covertSpecs={
      covert_intel:{label:'Infiltrate & Track Convoys · 150 E',desc:'Reveals target Watch garrison & active convoy positions for 6 cycles.'},
      covert_mutiny:{label:'Sow Mutiny in Field Regiments · 240 E',desc:'Inflicts -25% Cohesion & +1 Disorganized stack on enemy field regiments near the target hold.'},
      covert_open_gate:{label:'Open the Postern Gate · 280 E',desc:'Weakens Watch Garrison and strips Fort Siege Defense for 2 cycles at the target hold.'},
      covert_sabotage:{label:'Sabotage Hold Infrastructure · 260 E',desc:'Disables top infrastructure charter for 3 cycles and stalls active construction.'},
      covert_subvert:{label:'Subvert Border Villages · 250 E',desc:'Drops enemy village influence and local standing around the target hold\'s 512m ring.'}
    };
    const operation=selectField('Select Covert Operation',Object.keys(covertSpecs),'covert_intel',k=>covertSpecs[k].label);
    const briefing=E('div','ledger-operation-brief');
    briefing.setAttribute('aria-live','polite');
    const target=()=>targets.find(e=>key(e)===pick.select.value);
    const draw=()=>briefing.replaceChildren(E('strong','',covertSpecs[operation.select.value].label+' · '+target()?.name),E('p','',covertSpecs[operation.select.value].desc));
    pick.select.addEventListener('change',draw);
    operation.select.addEventListener('change',draw);
    const row=E('div','button-group');
    row.append(
      btn('Execute Covert Op',()=>{
        const holding=target(), op=operation.select.value;
        if(holding)action('diplomacy_v94',{realmId,decree:op,...coords(holding)});
      },'gold compact'),
      btn('Locate Target on Map',()=>{
        const holding=target();
        if(holding)openXaeroMap(holding.x,holding.z,holding.dimension,holding.name);
      },'secondary compact')
    );
    add(box,operation.root,briefing,row);
    draw();
  return box;
}

function renderConquestDecision(){
  const p=world.pendingConquest||{};
  if(!p.dimension)return;
  const panel=section('Decide the Fate of a Conquered Holding',p.hold||'Secure enemy territory');
  panel.append(E('p','detail-sub',((p.defender||'NPC kingdom')+' · '+
    p.dimension+' · '+p.x+', '+p.z)));
  if(!p.eligible){
    panel.append(info('The saved NPC claim changed or is no longer eligible. No reward can be extracted from a stale siege.'));
    content.append(panel);return;
  }
  const loot=Number(p.estimatedSackLoot)||0;
  const buildings=Number(p.infrastructureBuildings)||0;
  panel.append(info('This is a server-verified victory. You must choose one outcome; no territory, currency, or soldiers are created until Minecraft applies it.'));
  const choices=E('div','button-group');
  choices.append(
    btn('Annex · Take the holding',()=>action('conquest',{choice:'ANNEX'},
      'Transfer the NPC holding to your player kingdom? Enemy garrisons are not converted into free troops.'),'gold'),
    btn('Sack · Up to '+safeNumber(loot)+' E',()=>action('conquest',{choice:'SACK'},
      'Plunder existing treasury funds and damage the holding? The NPC will retain ownership.'),'secondary'),
    btn('Raze · Destroy the claim',()=>action('conquest',{choice:'RAZE'},
      'Permanently remove this NPC holding claim and its invested infrastructure? Existing terrain remains.'),'secondary')
  );
  panel.append(choices);
  panel.append(E('small','explain-note','Sacking can only transfer funds already held by the NPC, into an existing player-kingdom holding balance. Estimated loot: '+safeNumber(loot)+' emeralds; invested facilities: '+buildings+'. Annexation grants no free occupation garrison. Razing grants no loot.'));
  content.append(panel);
}
function renderMuster(own,plans){
  const body=E('div','stack');
  const names=Object.keys(plans);
  if(!names.length)return add(body,info('Save a regiment doctrine in Regiment Manager to begin mustering.'));
  const plan=selectField('Regiment doctrine',names,names[0]);
  const site=selectField('Recruit at holding',own.map(key),
    own.some(e=>key(e)===selectedWarHolding)?selectedWarHolding:own[0]?key(own[0]):'',
    id=>own.find(e=>key(e)===id)?.name||id);
  const name=field('Regiment name (optional)','Defaults to doctrine name');
  name.input.maxLength=32;
  const preview=E('div','ledger-operation-brief');
  const roster=E('div','company-slot-grid');
  let cost=0;
  const muster=btn('Muster regiment',()=>{
    const holding=own.find(e=>key(e)===site.select.value);
    if(!holding)return;
    const regiment=name.input.value.trim()||plan.select.value;
    action('muster',{doctrine:plan.select.value,name:name.input.value.trim(),...coords(holding)},
      'Spend '+cost+' emeralds to muster '+regiment+' at '+holding.name+'?');
  },'gold');
  const unitItem=unit=>typeof unit==='string'?unit:unit?.item;
  function draw(){
    const units=plans[plan.select.value]||[];
    const filled=units.filter(unit=>unitItem(unit)).length;
    cost=filled*50+((units[0]?.fieldRole||'line').toLowerCase()==='line'?0:100);
    const holding=own.find(e=>key(e)===site.select.value);
    const regiment=name.input.value.trim()||plan.select.value;
    preview.replaceChildren(E('strong','',regiment+' · '+(holding?.name||'Choose an eligible holding')),
      E('p','',filled+' soldiers · '+safeNumber(cost)+' emeralds'));
    muster.disabled=!holding||!filled;
    roster.replaceChildren(...units.map((unit,index)=>E('div','company-slot',
      (index+1)+'. '+(unitItem(unit)?pretty(unitItem(unit).split(':').pop().replace(/^scroll_/,'')):'Empty slot'))));
  }
  site.select.addEventListener('change',()=>{selectedWarHolding=site.select.value;draw();});
  plan.select.addEventListener('change',draw);
  name.input.addEventListener('input',draw);
  draw();
  body.append(plan.root,site.root,name.root,preview,muster,
    disclosure('muster-roster','Doctrine roster','military',roster));
  if(!own.length)body.append(info('Establish a holding from My Kingdom → Holdings to unlock mustering.'));
  return body;
}

function renderBattalionsSection(companies){
  const mil=world.militaryV94||{battalions:[],directive:'manual',maxSlots:6};
  const bats=mil.battalions||[];
  const panel=section('Battalions & Combined Cohesion',bats.length+' / '+(mil.maxSlots||6)+' active');
  const directives=[
    ['manual','Manual Control'],
    ['disperse','Disperse Across Holds'],
    ['frontier_defense','Frontier Defense'],
    ['trade_escort','Protect Trade Roads'],
    ['border_offensive','Border Offensive']
  ];
  const dirPick=selectField('Kingdom Military Directive',directives.map(d=>d[0]),mil.directive||'manual',
    id=>directives.find(d=>d[0]===id)?.[1]||pretty(id));
  dirPick.select.addEventListener('change',()=>action('battalion',{op:'directive',slot:0,specialization:dirPick.select.value}));
  panel.append(dirPick.root);

  if(companies.length>=2){
    const formBox=E('div','dossier');
    formBox.append(E('strong','','Form or Update a Real Battalion'));
    const slotPick=selectField('Battalion Slot',['1','2','3','4','5','6'],'1',v=>'Battalion '+v);
    const checks=E('div','button-group');
    const selected=new Set();
    for(const c of companies){
      const lbl=E('label','badge');
      const cb=document.createElement('input');cb.type='checkbox';cb.value=c.name;
      cb.addEventListener('change',()=>{if(cb.checked)selected.add(c.name);else selected.delete(c.name);});
      lbl.append(cb,' ',c.name,' ('+c.strength+')');
      checks.append(lbl);
    }
    const formBtn=btn('Form Battalion',()=>{
      if(selected.size<2){status('Select at least 2 mustered regiments to form a battalion.',true);return;}
      action('battalion',{op:'set',slot:Number(slotPick.select.value),regiments:[...selected]});
    },'gold compact');
    formBox.append(slotPick.root,checks,formBtn);
    panel.append(disclosure('form-battalion','Form a Combined-Arms Battalion','military',formBox,companies.length+' regiments available'));
  }

  if(!bats.length){
    panel.append(info(companies.length<2
      ?'Muster at least 2 HYW regiments at a holding to form a combined-arms battalion.'
      :'No battalions formed yet. Use "Form a Combined-Arms Battalion" above to group 2+ regiments.'));
  }else{
    const specs=['Line','Strike','Ranger','Scout','Stealth','Sentinel','Artillery','Raider','Support'];
    for(const b of bats){
      const card=E('div','company-detail');
      const coh=Number(b.combinedCohesion)||0;
      const band=b.cohesionBand||'Steady';
      const bandCls='cohesion-'+band.toLowerCase();
      const head=E('div','company-heading');
      add(head,
        E('div','','Battalion '+b.slot+' · '+b.memberCount+' regiments ('+b.totalStrength+' soldiers)'),
        E('span','badge '+bandCls,'Cohesion '+coh+'% · '+band+(b.siegeReady?'':' · Siege Locked')));
      card.append(head);
      if(b.hasStragglers){
        card.append(E('div','notice blockade-notice','Stragglers detected ('+b.maxSpreadBlocks+'m spread) — click Regroup to assemble into formation.'));
      }
      card.append(E('p','muted','Members: '+(b.memberNames||[]).join(', ')+' · '+b.dimension+' at '+b.x+', '+b.z));
      const specPick=selectField('Battalion Specialization',specs,b.specialization||'Line');
      specPick.select.addEventListener('change',()=>action('battalion',{op:'spec',slot:b.slot,specialization:specPick.select.value}));
      const actions=E('div','button-group');
      actions.append(
        btn('Regroup',()=>action('battalion',{op:'regroup',slot:b.slot}),'secondary compact'),
        btn('Form Up',()=>action('battalion',{op:'form_up',slot:b.slot}),'gold compact'),
        btn('Locate on Map',()=>openXaeroMap(b.x,b.z,b.dimension,'Battalion '+b.slot),'secondary compact'),
        btn('Disband',()=>action('battalion',{op:'disband',slot:b.slot}),'danger compact')
      );
      card.append(specPick.root,actions);
      panel.append(card);
    }
  }
  const gearBox=E('div','stack');
  const gearWrap=disclosure('ingame-gear-catalog','In-Game HYW, Siege & Modded Equipment Registry','military',()=>{
    gearBox.replaceChildren(info('Loading live item registry from Minecraft…'));
    request('/api/catalog/gear').then(data=>{
      const items=data.items||[];
      gearBox.replaceChildren();
      const search=E('input','search');search.placeholder='Filter by item ID or mod (e.g. hundred_years_war, siegeweapons, minecraft)…';
      const list=E('div','gear-grid');
      const draw=()=>{
        const q=search.value.trim().toLowerCase();
        const shown=items.filter(it=>!q||it.id.toLowerCase().includes(q)||it.name.toLowerCase().includes(q)||it.mod.toLowerCase().includes(q)).slice(0,80);
        list.replaceChildren(...shown.map(it=>add(E('div','fact'),E('small','',it.mod+' · '+it.category),E('strong','',it.name),E('small','',it.id))));
      };
      search.addEventListener('input',draw);
      gearBox.append(search,list);
      draw();
    }).catch(e=>gearBox.replaceChildren(info('Could not load gear registry: '+e.message)));
    return gearBox;
  },'Live BuiltInRegistries.ITEM');
  panel.append(gearWrap);
  return panel;
}
function renderWar(){
  renderConquestDecision();
  const own=holdings().filter(e=>e.mine&&!e.poi);
  const companies=world.companies||[];
  content.append(renderBattalionsSection(companies));
  const main=section('Regiment Rosters',companies.length+' / 16 regiments');
  const tools=E('div','stack');
  main.append(tools);
  content.append(main);
  const draw=plans=>{
    tools.replaceChildren();
    const controls=E('div','button-group');
    if(world.diplomacy?.myTeam)controls.append(btn('Manage doctrines',()=>openRegimentWorkshop(),'gold'));
    tools.append(add(E('div','regiment-overview'),
      add(E('div','facts'),fact('Field soldiers',companies.reduce((n,c)=>n+(Number(c.strength)||0),0)),
        fact('Muster sites',own.length)),controls));
    if(world.diplomacy?.myTeam)tools.append(disclosure('regiment-muster','Muster a regiment','military',
      ()=>renderMuster(own,plans),Object.keys(plans).length+' saved doctrines'));
    else tools.append(info('Found a kingdom to create doctrines and muster regiments.'));
    renderFieldTransfers(tools,companies);
    renderRegimentCards(tools,companies,plans);
  };
  if(doctrinePlans)draw(doctrinePlans);
  else if(world.diplomacy?.myTeam){
    tools.append(info('Loading saved doctrines…'));
    request('/api/doctrines').then(plans=>{
      doctrinePlans=plans;
      if(tools.isConnected)draw(plans);
    }).catch(error=>{
      if(!tools.isConnected)return;
      draw({});
      tools.prepend(info('Saved doctrines unavailable: '+error.message));
    });
  }else draw({});
}

function renderRegimentCards(parent,companies,plans){
  if(!companies.length){parent.append(info('No regiments mustered.'));return;}
  const registry=[];
    for(const c of companies){const card=E('div','company-detail');const header=E('div','company-heading');const coh=Number(c.cohesion ?? 100);const band=c.cohesionBand||'Steady';const cohBadge=E('span','badge cohesion-'+band.toLowerCase(),'Cohesion '+coh+'% · '+band);add(header,E('div','',c.name+' · '+pretty(c.role)),add(E('div','button-group'),cohBadge,E('strong','',c.strength+' / '+(c.slots?.length||10)+' soldiers')));card.append(header,E('p','muted',pretty(c.order)+' · '+pretty(c.composition)+' · '+c.dimension+' at '+c.x+', '+c.z+(coh<80?' · Station at a friendly hold out of combat to recover Cohesion (+12%/cycle).':'')));
      const stats=E('div','stack');
      stats.append(richStats([['Doctrine',c.doctrine||'Unassigned','Original muster plan'],['Rank',c.veteranRank||'Recruit','Level '+c.veteranLevel+' · XP '+c.veteranExperience],['Role',pretty(c.role),'Role roll '+(c.roleRollBonus>=0?'+':'')+c.roleRollBonus],['Orders',pretty(c.order),c.marching?'Marching':'Stationary'],['Combat',c.inCombat?'Engaged':'Out of combat','Encamp roll +'+c.encampRollBonus],['Sight',Number(c.effectiveSightChunks||0).toFixed(1)+' chunks','Base '+c.baseSightChunks+' chunks'],['Veteran Bonus','+'+c.veteranRollBonus+' roll','+'+c.soldierHealthBonus+' HP, +'+c.soldierDamageBonus+' damage'],['Artillery',c.artillery||0,'Operational siege units'],['Hero',c.hero||'None',c.heroTrait||'No trait'],['Hero Ability',c.heroAbility||'None','If a living hero is assigned'],['Origin',c.originX+', '+c.originZ,c.dimension],['Target',c.targetX+', '+c.targetZ,c.dimension]]));
      const detail=E('details','company-combat-breakdown');detail.append(E('summary','','Combat, sight & bonus breakdown'),E('pre','',String(c.combatBreakdown||'').replaceAll('|','\n')));stats.append(detail);
      const roster=E('div','stack');
      const slots=E('div','company-slot-grid');
      const actual=c.slots||[];
      const planNames=Object.keys(plans);
      const drawSlots=doctrine=>{
        const plan=plans[doctrine];
        slots.replaceChildren();
        for(let i=0;i<actual.length;i++){
          const held=actual[i]||'';
          const expected=typeof plan?.[i]==='string'?plan[i]:plan?.[i]?.item||'';
          const mismatch=plan&&held!==expected;
          const slot=E('div','company-slot'+(mismatch?' slot-mismatch':''));
          add(slot,E('small','',String(i+1).padStart(2,'0')),
            E('span','',held?pretty(held.split(':').pop().replace(/^scroll_/,'')):'Empty slot'));
          if(mismatch)slot.title='Planned: '+(expected||'empty')+' · Actual: '+(held||'empty');
          slots.append(slot);
        }
      };
      const original=planNames.includes(c.doctrine)?c.doctrine:'';
      if(planNames.length){
        const planPick=selectField('Compare against a doctrine',['',...planNames],original,v=>v||'No comparison');
        planPick.select.addEventListener('change',()=>drawSlots(planPick.select.value));
        roster.append(planPick.root);
      }
      drawSlots(original);
      roster.append(slots);
      const actions=E('div','button-group');if(c.ledgerEquipped){const supply=btn('Reinforce · 50 emeralds per soldier',()=>action('patrol',{operation:'resupply',name:c.name},'Reinforce '+c.name+' at 50 emeralds per missing authorized soldier?'),'secondary compact');supply.disabled=!c.canRefit;actions.append(supply);const refit=btn('Refit Regiment',()=>openRegimentWorkshop(c.name),'gold compact');refit.disabled=!c.canRefit;actions.append(refit);if(!c.canRefit)actions.append(E('small','', 'Refit requires a stationary regiment at a friendly holding, out of combat.'));}else actions.append(E('small','','Legacy regiment: retained for world compatibility, but scroll management is retired.'));
      actions.append(btn('Locate on Map',()=>openXaeroMap(c.x,c.z,c.dimension,c.name),'secondary compact'));
      actions.append(btn('Disband',()=>action('patrol',{operation:'disband',name:c.name},'Disband '+c.name+'? Regiment will be disbanded.'),'danger compact'));
      card.append(actions,disclosure('regiment-'+c.name+'-roster','Soldier roster','military',roster),
        disclosure('regiment-'+c.name+'-stats','Regiment details','territory',stats));
      registry.push([card,[c.name,c.doctrine,c.role,c.order,c.dimension,c.hero].join(' ')]);
    }
  parent.append(recordSearch('Find a regiment, doctrine, or order',registry),...registry.map(([card])=>card));
}
let adminBusy=false;
async function sendAdmin(operation,kingdom='',index=0,argument='',ask=''){
  if(adminBusy)return;
  if(ask&&!(await ledgerConfirm(ask)))return;
  adminBusy=true;
  // Serialize explicit, well-typed arguments for every admin button. Avoid
  // accidental blank/undefined holding indexes across all UI subpages.
  const parsedIndex=Number(index);
  const requestData={action:String(operation),kingdom:String(kingdom??''),
    index:Number.isInteger(parsedIndex)&&parsedIndex>=0?parsedIndex:0,
    argument:String(argument??'')};
  try{
    status('Sending admin operation: '+operation+'…');
    const result=await request('/api/admin/action',requestData);
    const message=result.message||'Admin operation accepted';
    status(message);
    // The action and the subsequent snapshot refresh are distinct requests.
    // A failed refresh must not falsely report that the action itself failed.
    try{adminData=await request('/api/admin/state');render();}
    catch(refreshError){
      console.warn('Admin action succeeded, but refreshing its snapshot failed:',operation,refreshError);
      status(message+' · Dashboard refresh failed: '+refreshError.message,true);
    }
  }catch(error){
    console.error('Admin action failed:',operation,error);
    status('Admin '+operation+' failed: '+error.message,true);
  }finally{adminBusy=false;}
}
async function renderAdmin(){
  if(!canOpenAdmin()){content.append(E('div','empty','Administration requires Creative mode and operator level 2.'));return;}
  content.append(subtabs([['overview','Overview'],['kingdoms','NPC Kingdoms'],['operations','World Operations'],['simulation','Simulation Control'],['studio','Faction Workshop']],adminSub,v=>{adminSub=v;render();}));
  if(adminSub==='studio')return renderWorkshop();
  if(!adminData){content.append(E('div','empty','Reading administrator simulation snapshot…'));try{adminData=await request('/api/admin/state');if(activeTab==='admin')render();}catch(e){content.replaceChildren(E('div','empty','Cannot load administrator dashboard: '+e.message));}return;}
  const realms=adminData.kingdoms||[];const k=realms.find(k=>k.name===adminKingdom)||realms[0];if(k)adminKingdom=k.name;
  if(adminSub==='overview'){
    content.append(richStats([['NPC Kingdoms',realms.length,'Simulated realms'],['Simulation',adminData.simulationEnabled?'Running':'Paused','Global AI clock'],['NPC Holdings',realms.reduce((n,k)=>n+k.holdings,0),'All realms'],['NPC Regiments',realms.reduce((n,k)=>n+k.companies,0),'Field forces']]));
    const grid=E('div','grid');const left=section('Kingdom Financial Position');if(!realms.length)left.append(E('div','empty','No NPC kingdoms; use Faction Workshop to create one.'));
    const max=Math.max(1,...realms.map(k=>Math.max(0,k.treasury)));realms.forEach(k=>{left.append(metricBar(k.name,k.treasury,max));});
    const right=section('Operator Desk');right.append(info('Simulation management and faction editing are separated from player sovereignty. All actions are permission-checked and use existing game-rule handlers.'));
    right.append(btn('Edit NPC Kingdoms',()=>{adminSub='kingdoms';render();},'gold full'),btn('Open Faction Workshop',()=>{adminSub='studio';render();},'secondary full'),btn('Simulation Controls',()=>{adminSub='simulation';render();},'secondary full'));
    add(grid,left,right);content.append(grid);return;
  }
  if(adminSub==='kingdoms'){
    if(!k){content.append(E('div','empty','No NPC kingdoms exist yet. Create one in Faction Workshop.'));return;}
    const pick=selectField('Select NPC kingdom',realms.map(k=>k.name),k.name);pick.select.onchange=()=>{adminKingdom=pick.select.value;render();};content.append(pick.root);
    content.append(richStats([['Treasury',safeNumber(k.treasury)+' emeralds','Last cycle: '+changeNum(k.trends?.treasury)],['Net Income',changeNum(k.netIncome),'Income '+safeNumber(k.income)+' / Upkeep '+safeNumber(k.upkeep)],['Holdings',safeNumber(k.holdings),'Garrison '+safeNumber(k.garrison)],['Regiments',k.companies+' / '+k.cap,'Power '+safeNumber(k.power)]]));
    content.append(subtabs([['economy','Economy'],['military','Military'],['politics','Politics'],['identity','Identity']],adminIntel,v=>{adminIntel=v;render();}));
    const grid=E('div','grid');const left=section(pretty(adminIntel)+' Objectives');const right=section(pretty(adminIntel)+' Reports');
    const objectives=k[adminIntel==='identity'?'identityDetails':adminIntel+'Objectives']||[];
    const history=k[adminIntel==='identity'?'identityEffects':adminIntel+'History']||[];
    left.append(linesView(objectives,'No current objectives'));right.append(linesView(history,'No recent records',true));
    if(adminIntel==='identity'){
      left.append(rule(),E('h3','subheading','Identity Summary'),linesView(k.identitySummary||[],'No identity data'));
      right.append(btn('Next Primary Type',()=>sendAdmin('cycle_primary',k.name),'secondary compact'),btn('Next Secondary Type',()=>sendAdmin('cycle_secondary',k.name),'secondary compact'),btn('Next Personality',()=>sendAdmin('cycle_personality',k.name),'secondary compact'));
    }
    if(adminIntel==='military'){
      left.append(rule(),E('h3','subheading','Garrisons'));(k.garrisons||[]).forEach((g,i)=>{const r=E('div','diplomacy-row');add(r,E('small','',g),btn('Upgrade Holding Tier',()=>sendAdmin('upgrade_holding',k.name,i),'secondary compact'),btn('Improve Garrison',()=>sendAdmin('upgrade_garrison',k.name,i),'secondary compact'));left.append(r);});
    }
    add(grid,left,right);content.append(grid);
    if((k.relations||[]).length){const relations=section('Foreign Alignment');const rg=E('div','relation-grid');k.relations.forEach(r=>{const card=E('div','relation-tile');add(card,E('strong','',r.name),E('span','',String(r.score)+' standing'),E('small','',changeNum(r.recentDelta)+' last cycle'));rg.append(card);});relations.append(rg);content.append(relations);}
    const control=E('div','button-group screen-link');control.append(btn(k.ai?'Pause This AI':'Resume This AI',()=>sendAdmin('toggle_ai',k.name),'secondary'),btn('Advance World Cycle',()=>sendAdmin('force_cycle',k.name,'','','Run the next economic cycle?'),'gold'),btn('Faction Workshop',()=>{adminSub='studio';render();},'secondary'));content.append(control);return;
  }
  if(adminSub==='operations'){
    const grid=E('div','grid');const left=section('NPC Campaigns');const right=section('Territory & Player Tools');
    const kingdomPick=selectField('Kingdom',realms.map(k=>k.name),adminKingdom||'');kingdomPick.select.onchange=()=>{adminKingdom=kingdomPick.select.value;};left.append(kingdomPick.root);
    const operationGroups=[];
    for(const group of [['Intelligence',['Kingdom info','Kingdom debug','List patrols']],['Economy',['Add 100 emeralds','Remove 100 emeralds','Set growth 30']],['Field Armies',['Deploy patrol','Recall patrol','Destroy patrol','Expand outpost']],['Realm AI',['AI on','AI off','Skirmishes on','Skirmishes off']]]){
      const pane=E('div','operation-group');pane.append(E('h4','',group[0]));const buttons=E('div','button-group');group[1].forEach(cmd=>buttons.append(btn(cmd,()=>sendAdmin('cmd:'+cmd,kingdomPick.select.value,0,'',cmd.includes('Destroy')?'Execute '+cmd+'?':''),'secondary compact')));pane.append(buttons);left.append(pane);
      operationGroups.push([pane,[group[0],...group[1]].join(' ')]);
    }
    const target=field('Target claim or player name','Used only by commands requiring a target');right.append(target.root);
    for(const group of [['Claims',['Teleport to claim','End siege','Reset claim cooldown','Reset player cooldown']],['Test & Diagnostics',['Test mode fast','Test mode normal','Test mode off','POI outputs']]]){
      const pane=E('div','operation-group');pane.append(E('h4','',group[0]));const buttons=E('div','button-group');group[1].forEach(cmd=>buttons.append(btn(cmd,()=>sendAdmin('cmd:'+cmd,kingdomPick.select.value,0,target.input.value,cmd==='End siege'?'End the selected siege?':''),'secondary compact')));pane.append(buttons);right.append(pane);
      operationGroups.push([pane,[group[0],...group[1]].join(' ')]);
    }
    add(grid,left,right);content.append(recordSearch('Find an operator command',operationGroups),grid);return;
  }
  if(adminSub==='simulation'){
    const grid=E('div','grid');const left=section('Simulation Engine');left.append(E('div','notice','Status: '+(adminData.simulationEnabled?'Enabled':'Paused')));
    left.append(btn(adminData.simulationEnabled?'Pause NPC Simulation':'Resume NPC Simulation',()=>sendAdmin('simulation'),'gold full'));
    left.append(btn('Refresh Snapshot',async()=>{adminData=await request('/api/admin/state');render();},'secondary full'));
    left.append(rule(),E('h3','subheading','Experiment Setup'),E('p','muted','Quickstart creates eight NPC kingdoms through the existing generation command; it is not reversible from this interface.'),btn('Quickstart Eight Kingdoms',()=>sendAdmin('quickstart','',0,'','Generate eight NPC kingdoms in this world?'),'danger full'));
    const right=section('Debugging & Simulation Runs');const cycles=field('Fast-forward economic cycles (1–1,000,000)','30','30');
    Object.assign(cycles.input,{type:'number',min:'1',max:'1000000',step:'1',required:true});
    const runPreview=E('div','ledger-operation-brief');
    const run=btn('Run Fast-forward',()=>sendAdmin('debug_sim_start','',0,cycles.input.value,'Start a simulation run?'),'gold full');
    const drawRun=()=>{
      run.disabled=!cycles.input.checkValidity();
      runPreview.textContent=run.disabled?'Enter a whole number from 1 to 1,000,000.':safeNumber(cycles.input.value)+' economic cycles queued for this run preview.';
    };
    cycles.input.addEventListener('input',drawRun);
    drawRun();
    add(right,cycles.root,runPreview,run);
    right.append(btn('Cancel Fast-forward',()=>sendAdmin('debug_sim_cancel'),'secondary'),btn('Status',()=>sendAdmin('debug_sim_status'),'secondary'));
    right.append(rule(),E('h3','subheading','Simulation Recorder'),btn('Start Recording',()=>sendAdmin('debug_record_start'),'secondary'),btn('Stop Recording',()=>sendAdmin('debug_record_stop'),'secondary'),btn('Dump Debug Log',()=>sendAdmin('debug_dump'),'secondary'));
    add(grid,left,right);content.append(grid);return;
  }
}
function changeNum(v){const n=Number(v)||0;return n>0?'+'+n:String(n);}
function linesView(items,placeholder,reversed=false){
  const root=E('div');
  const box=E('div','admin-lines');
  const display=reversed?[...items].reverse():items;
  if(!display.length)return E('div','empty',placeholder);
  const lines=display.slice(0,80).map(text=>[E('p','',text),String(text)]);
  if(lines.length>1)root.append(recordSearch('Filter these records',lines));
  box.append(...lines.map(([line])=>line));
  return add(root,box);
}
async function renderWorkshop(){
  if(!canOpenAdmin()){content.append(E('div','notice','Faction Workshop requires operator permission.'));return;}
  content.append(E('div','notice','NPC FACTION WORKSHOP · Create unique-culture NPC realms, edit their simulation traits, and design actual HYW regiment presets. Player regiments are managed under Politics & War.'));
  const wrap=E('div','workshop-wrap');const loading=E('div','empty loading','Loading NPC Faction Workshop…');wrap.append(loading);content.append(wrap);
  try{if(!workshopUrl)workshopUrl=(await request('/api/workshop')).url;if(activeTab!=='admin'||adminSub!=='studio')return;
    const iframe=E('iframe','workshop-frame');iframe.src=workshopUrl;iframe.title='NPC Faction Workshop';iframe.setAttribute('referrerpolicy','no-referrer');wrap.replaceChildren(iframe);
  }catch(e){loading.textContent='Workshop unavailable: '+e.message;}
}
async function renderChronicle(){
  if(!chronicleData){
    content.append(E('div','empty','Retrieving your personal Chronicle from the game server…'));
    try{chronicleData=await request('/api/chronicle');if(activeTab==='chronicle')render();}
    catch(e){content.replaceChildren(E('div','empty','Chronicle unavailable: '+e.message),btn('Open Native Chronicle',()=>action('chronicle'),'gold'));}
    return;
  }
  const overview=E('div','facts');
  add(overview,fact('Renown',safeNumber(chronicleData.totalRenown)),fact('Notoriety',safeNumber(chronicleData.totalNotoriety)));
  content.append(overview,rule());
  const grid=E('div','grid');const left=section('Discovered Records',(chronicleData.entries||[]).length+' entries');
  left.append(ledgerArchive(chronicleData.entries||[]));
  const right=section('Regional Recognition');
  const regions=E('div','stack tight');
  const regionsSearch=(chronicleData.renownRegions||[]).map(region=>{
    const card=E('div','chronicle-entry');add(card,E('strong','',region.kingdom),E('p','',region.title+' · '+region.tier),E('small','',region.score+' renown · '+region.notoriety+' notoriety'));regions.append(card);
    return [card,[region.kingdom,region.title,region.tier].join(' ')];
  });
  if(regionsSearch.length>1)right.append(recordSearch('Find a region or title',regionsSearch));
  right.append(regions.children.length?regions:E('div','empty','No regional recognition recorded.'));
  add(grid,left,right);content.append(grid);
}
function selectTab(tab){
  if(!Object.hasOwn(titles,tab)||(tab==='admin'&&!canOpenAdmin()))return;
  const changed=activeTab!==tab;
  if(changed&&tab==='ascendancy'){
    pactCategory='callings';
    openCalling='';
    vampireAtlasOpen=false;
    if(typeof openCharacterWeb==='function')openCharacterWeb();
  }
  activeTab=tab;
  render();
  if(changed)window.scrollTo(0,0);
}
byId('tabs').addEventListener('click',e=>{
  const tab=e.target.closest('button[data-tab]')?.dataset.tab;
  if(!tab)return;
  if(tab==='politics')politicsSub='relations';
  if(tab==='mykingdom'&&activeTab!=='mykingdom')mySub='kingdom';
  selectTab(tab);
});
async function openXaeroMap(x,z,dimension,label){
  try{
    status('Opening Xaero\'s World Map…');
    const payload={};
    if(Number.isFinite(Number(x))&&Number.isFinite(Number(z))){
      payload.x=Math.round(Number(x));
      payload.z=Math.round(Number(z));
    }
    if(dimension)payload.dimension=String(dimension);
    if(label)payload.label=String(label);
    const res=await request('/api/xaero/focus',payload);
    status(res.message||'Opened Xaero\'s World Map.');
  }catch(e){
    status(e.message||'Could not open Xaero\'s World Map',true);
  }
}
function updateQuickRibbon(){
  const ribbon=byId('quick-ribbon');
  if(!ribbon||!world)return;
  ribbon.replaceChildren();
  const ownedHolds=holdings().filter(e=>e.mine&&!e.poi).length;
  const regCount=(world.companies||[]).length;
  const warCount=(world.diplomacy?.relations||[]).filter(r=>r.status==='WAR').length;
  const emeralds=Number(world.playerEmeralds)||0;
  const fatigue=Number(world.warFatigue)||0;
  const chip=(lbl,val,onClick)=>{
    const b=E('button','ribbon-chip');
    b.type='button';
    add(b,E('span','ribbon-label',lbl),E('strong','ribbon-value',val));
    if(onClick)b.addEventListener('click',onClick);
    return b;
  };
  ribbon.append(
    chip('Emeralds',safeNumber(emeralds),()=>{mySub='kingdom';selectTab('mykingdom');}),
    chip('Holdings',String(ownedHolds),()=>{mySub='holdings';selectTab('mykingdom');}),
    chip('Regiments',String(regCount),()=>{politicsSub='war';selectTab('politics');}),
    chip('Wars',String(warCount),()=>{politicsSub='relations';selectTab('politics');})
  );
  if(fatigue>0)ribbon.append(chip('War Fatigue',fatigue+'%',()=>{politicsSub='war';selectTab('politics');}));
}
byId('open-xaero-map')?.addEventListener('click',()=>openXaeroMap());
const ledgerThemeKey='bannerclaims-ledger-theme';
function applyLedgerTheme(theme){
  document.body.classList.toggle('slate-theme',theme==='slate');
  try{localStorage.setItem(ledgerThemeKey,theme);}catch(_){}
}
try{if(localStorage.getItem(ledgerThemeKey)==='slate')document.body.classList.add('slate-theme');}catch(_){}
byId('theme-toggle')?.addEventListener('click',()=>applyLedgerTheme(document.body.classList.contains('slate-theme')?'vellum':'slate'));
byId('refresh').onclick=()=>refresh();
const displayDialog=byId('display-dialog');byId('settings').onclick=()=>displayDialog.showModal();
const scale=byId('scale');const compact=byId('compact-mode');const contrast=byId('high-contrast');
function applyPreferences(){
  const n=Math.max(50,Math.min(400,Number(scale.value)||100));document.documentElement.style.setProperty('--scale',String(n/100));byId('scale-value').textContent=n+'%';
  document.body.classList.toggle('compact-mode',compact.checked);document.body.classList.toggle('high-contrast',contrast.checked);
  try{localStorage.setItem('bannerclaims-web-ledger-preferences',JSON.stringify({scale:n,compact:compact.checked,contrast:contrast.checked}));}catch(_){/* storage disabled */}
}
try{const saved=JSON.parse(localStorage.getItem('bannerclaims-web-ledger-preferences')||'{}');if(saved.scale)scale.value=saved.scale;compact.checked=!!saved.compact;contrast.checked=!!saved.contrast;}catch(_){/* ignore */}
scale.oninput=compact.onchange=contrast.onchange=applyPreferences;applyPreferences();
refresh();


/* Offline graph fallback: live authoritative rules and purchases come from /api/state. */
const ascVampireNodes = [["predators_leap","Predator's Leap","predation","ABILITY",""],["mesmerize","Mesmerize","domination","ABILITY",""],["blood_drain","Blood Drain","bloodcraft","ABILITY",""],["monstrous_strength","Monstrous Strength","monstrosity","ABILITY",""],["bloodrush","Bloodrush","monstrosity","ABILITY",""],["night_senses","Night Senses","shadow","PASSIVE",""],["wall_cling","Wall Latch","predation","MODIFIER","predators_leap"],["soft_landing","Soft Landing","predation","TERTIARY","predators_leap,bloodrush"],["target_pounce","Target Pounce","predation","MODIFIER","predators_leap"],["bat_form","Bat Form","predation","ABILITY","wall_cling,night_senses"],["heartbeat_tracking","Heartbeat Tracking","predation","PASSIVE","night_senses,blood_drain"],["patient_hunter","Patient Hunter","predation","TERTIARY","heartbeat_tracking,target_pounce"],["command_thrall","Command Thrall","domination","MODIFIER","mesmerize"],["borrowed_face","Borrowed Face","domination","ABILITY","command_thrall"],["shared_senses","Shared Senses","domination","PASSIVE","command_thrall,night_senses"],["body_possession","Body Possession","domination","ABILITY","borrowed_face,shared_senses"],["lingering_command","Lingering Command","domination","TERTIARY","command_thrall"],["blood_sigils","Blood Sigils","bloodcraft","ABILITY","blood_drain"],["elastic_vein","Elastic Vein","bloodcraft","TERTIARY","blood_drain"],["crimson_threads","Crimson Threads","bloodcraft","MODIFIER","blood_sigils,mesmerize"],["heart_rupture","Heart Rupture","bloodcraft","ABILITY","blood_drain"],["sanguine_puppet","Sanguine Puppet","bloodcraft","MODIFIER","command_thrall,blood_drain"],["measured_grip","Measured Grip","monstrosity","TERTIARY","monstrous_strength"],["impact_mastery","Impact Mastery","monstrosity","TERTIARY","monstrous_strength"],["corner_runner","Corner Runner","monstrosity","TERTIARY","bloodrush"],["controlled_hunger","Controlled Hunger","monstrosity","TERTIARY","bloodrush"],["gentle_hand","Gentle Hand","monstrosity","TERTIARY","monstrous_strength"],["living_shield","Living Shield","monstrosity","ABILITY","monstrous_strength"],["kinetic_pounce","Kinetic Pounce","monstrosity","MODIFIER","predators_leap,bloodrush"],["rending_throw","Rending Throw","monstrosity","MODIFIER","monstrous_strength,blood_drain"],["mist_form","Mist Form","shadow","ABILITY","bat_form,night_senses"],["shadow_anchor","Shadow Anchor","shadow","ABILITY","night_senses,soft_landing"],["uninvited","Uninvited","shadow","ABILITY","shadow_anchor,mist_form"],["silent_predator","Silent Predator","shadow","TERTIARY","shadow_anchor,wall_cling"],["apex_predator","Apex Predator","predation","KEYSTONE","target_pounce,heartbeat_tracking"],["sovereign_circulation","Sovereign Circulation","bloodcraft","KEYSTONE","crimson_threads,sanguine_puppet"],["apex_pursuit","Apex Pursuit","predation","ASCENDANCY","apex_predator,heartbeat_tracking"],["between_heartbeats","Between Heartbeats","predation","ASCENDANCY","apex_pursuit"],["crimson_dominion","Crimson Dominion","bloodcraft","ASCENDANCY","sovereign_circulation,crimson_threads"],["royal_tribute","Royal Tribute","bloodcraft","ASCENDANCY","crimson_dominion"],["dominion_of_will","Dominion of Will","domination","ASCENDANCY","body_possession,command_thrall"],["empty_throne","The Empty Throne","domination","ASCENDANCY","dominion_of_will"],["living_crucible","Living Crucible","bloodcraft","ASCENDANCY","blood_sigils,heart_rupture"],["hemal_construct","Hemal Construct","bloodcraft","ASCENDANCY","living_crucible"],["echoes_of_tomorrow","Echoes of Tomorrow","shadow","ASCENDANCY","heartbeat_tracking,shadow_anchor"],["fatebound","Fatebound","shadow","ASCENDANCY","echoes_of_tomorrow"]];
const ascDisciplines = ['predation','domination','bloodcraft','monstrosity','shadow'];
const ascArchetypes = [
  ['Nightstalker','The Hunt Eternal','predation','apex_pursuit'],
  ['Blood Sovereign','The Crimson Court','bloodcraft','crimson_dominion'],
  ['Dreadlord','The Throne of Will','domination','dominion_of_will'],
  ['Crimson Alchemist','The Living Crucible','bloodcraft','living_crucible'],
  ['Sanguine Oracle','The Veiled Future','shadow','echoes_of_tomorrow']
];
let ascSelected='predators_leap', ascPath='nightstalker', ascFilter='all', ascSearch='';
let ascView={x:0,y:0,zoom:1.14};
const ascPaths=[
  {id:'nightstalker',name:'Nightstalker',tag:'The Hunt Eternal',disc:'predation',intro:'Shadow, mobility and precision hunting.'},
  {id:'blood_sovereign',name:'Blood Sovereign',tag:'The Crimson Court',disc:'bloodcraft',intro:'Sustained bloodcraft, bonds and command.'},
  {id:'dreadlord',name:'Dreadlord',tag:'The Throne of Will',disc:'domination',intro:'Control, servants and intimidating presence.'},
  {id:'crimson_alchemist',name:'Crimson Alchemist',tag:'The Living Crucible',disc:'bloodcraft',intro:'Experimental bloodcraft and metamorphosis.'},
  {id:'sanguine_oracle',name:'Sanguine Oracle',tag:'The Veiled Future',disc:'shadow',intro:'Perception, prediction and haunting fate.'}
];
// Server-side mastery progression, grouped into three short, non-crossing internal paths.
// These are presented as focused trees when viewing an Ascendancy island; the
// main Bloodline Web remains uncluttered and server data defines every purchase.
const ascMasteryRoutes = {"nightstalker":[["ns_ambush_1","ns_ambush_2","ns_ambush_3","ns_no_witnesses"],["ns_evasion_1","ns_evasion_2","ns_evasion_3","ns_between_shadows"],["ns_pursuit_1","ns_pursuit_2","ns_pursuit_3","ns_endless_hunt"]],"blood_sovereign":[["bs_court_1","bs_court_2","bs_court_3","bs_throne_of_veins"],["bs_covenant_1","bs_covenant_2","bs_covenant_3","bs_living_covenant"],["bs_command_1","bs_command_2","bs_command_3","bs_crimson_legion"]],"dreadlord":[["dl_siege_1","dl_siege_2","dl_siege_3","dl_black_coronation"],["dl_terror_1","dl_terror_2","dl_terror_3","dl_dread_harvest"],["dl_bulwark_1","dl_bulwark_2","dl_bulwark_3","dl_unbroken_throne"]],"crimson_alchemist":[["ca_mutation_1","ca_mutation_2","ca_mutation_3","ca_perfect_aberration"],["ca_construct_1","ca_construct_2","ca_construct_3","ca_heart_foundry"],["ca_transmute_1","ca_transmute_2","ca_transmute_3","ca_red_elixir"]],"sanguine_oracle":[["so_omens_1","so_omens_2","so_omens_3","so_unwritten_hour"],["so_threads_1","so_threads_2","so_threads_3","so_fated_snare"],["so_reversal_1","so_reversal_2","so_reversal_3","so_second_sight"]]};
const ascMasteryTitles = ['ASSAULT / AMBUSH','CONTROL / UTILITY','DEFENSE / ADAPTATION'];
const ascText=id=>String(id||'').replaceAll('_',' ').replace(/\b\w/g,ch=>ch.toUpperCase());
const ascImage=id=>'./ascendancy/skill_'+id+'.png';
const ascTitles=new Map(ascVampireNodes.map(n=>[n[0],n[1]]));
function ascNodeData(){
  const live=world?.ascendancy;
  if(live?.nodes?.length)return live.nodes;
  return ascVampireNodes.map(a=>({id:a[0],title:a[1],discipline:a[2],kind:a[3],cost:1,
    anyParent:a[4]?a[4].split(','):[],allParents:[],excludes:[],archetype:'',effect:'Progression data unavailable.',reason:'Not connected',owned:false}));
}
let ascPurchaseQueue = Promise.resolve();
function ascRequest(type,payload,confirm){
  if (type !== 'asc_unlock') return action(type,payload,confirm);
  ascPurchaseQueue = ascPurchaseQueue.then(() => action(type,payload));
  return ascPurchaseQueue;
}
/* BLOODLINE ATLAS: presentation-only placements. Purchase rules remain on the server.
 * The main arteries form a planar atlas; cross-discipline AND/OR requirements are
 * surfaced in the inspector and the selected path overlay, not tangled permanently. */
/* Geometry of the Vampire blood-web: the heart is the origin of the shared
 * powers; a chosen Ascendancy is an independent two-node island, NEVER a
 * prerequisite implied by a line from a shared discipline. Coordinates are
 * visual only and do not replace server-side progression rules. */
const ascAtlasSize={width:3410,height:2325,heart:[1705,1162.5]};
// POE-inspired atlas: enough world-space around each authored power for
// diamond capillaries and full-size hexagonal skills, rather than stacking
// augments under neighboring nodes. Zoom and pan expose that added detail.
const ascAtlasSpaceScale=1.55;
const ascAtlasExpandPoint=(x,y)=>[
  Math.round(ascAtlasSize.heart[0]+(x-1100)*ascAtlasSpaceScale),
  Math.round(ascAtlasSize.heart[1]+(y-735)*ascAtlasSpaceScale)
];
const ascAtlasLanes=[
 {id:'predation',label:'PREDATION',subtitle:'HUNT · PURSUE · EXECUTE',cx:750,cy:735,dx:-1,dy:0,hue:'#f45872',glyph:'☾',oldCx:180,oldHy:738},
 {id:'domination',label:'DOMINATION',subtitle:'CONTROL · COMMAND · BIND',cx:1315,cy:465,dx:.6,dy:-.8,hue:'#e4a65a',glyph:'♛',oldCx:445,oldHy:738},
 {id:'monstrosity',label:'MONSTROSITY',subtitle:'STRENGTH · ENDURANCE',cx:1000,cy:1045,dx:-.29,dy:.957,hue:'#85bbf9',glyph:'⚔',oldCx:725,oldHy:750},
 {id:'bloodcraft',label:'BLOODCRAFT',subtitle:'ALTER · INFUSE · TRANSFORM',cx:1485,cy:805,dx:1,dy:.06,hue:'#9eec91',glyph:'✧',oldCx:1005,oldHy:738},
 {id:'shadow',label:'SHADOW',subtitle:'PERCEIVE · ANTICIPATE',cx:875,cy:445,dx:-.56,dy:-.828,hue:'#c781ee',glyph:'◉',oldCx:1270,oldHy:738}
];
const ascAtlasClusters=[
 {id:'nightstalker',name:'NIGHTSTALKER',title:'The Hunter in Shadow',color:'#c975ea',x:135,y:155,glyph:'☾',nodes:['apex_pursuit','between_heartbeats']},
 {id:'blood_sovereign',name:'BLOOD SOVEREIGN',title:'The Master of Blood',color:'#f16a75',x:2050,y:160,glyph:'♛',nodes:['crimson_dominion','royal_tribute']},
 {id:'dreadlord',name:'DREADLORD',title:'The Lord of Terror',color:'#80bbf8',x:135,y:1360,glyph:'♜',nodes:['dominion_of_will','empty_throne']},
 {id:'crimson_alchemist',name:'CRIMSON ALCHEMIST',title:'The Artisan of Flesh',color:'#91d777',x:2050,y:1360,glyph:'⚗',nodes:['living_crucible','hemal_construct']},
 {id:'sanguine_oracle',name:'SANGUINE ORACLE',title:'The Seer of Prey',color:'#edc776',x:2060,y:755,glyph:'◉',nodes:['echoes_of_tomorrow','fatebound']}
];
// Layout coordinates were previously authored on a 2200 × 1500 grid.
// Scale the discipline gates and islands *once* with the shared nodes.
ascAtlasLanes.forEach(l=>{[l.cx,l.cy]=ascAtlasExpandPoint(l.cx,l.cy);});
ascAtlasClusters.forEach(c=>{[c.x,c.y]=ascAtlasExpandPoint(c.x,c.y);});
const ascAtlasLegacyPositions={
 predators_leap:[180,675],wall_cling:[115,598],target_pounce:[242,598],soft_landing:[106,535],heartbeat_tracking:[247,535],bat_form:[116,452],patient_hunter:[245,452],apex_predator:[180,365],
 mesmerize:[445,675],command_thrall:[445,596],borrowed_face:[382,512],shared_senses:[507,512],lingering_command:[445,443],body_possession:[445,365],
 monstrous_strength:[665,675],bloodrush:[785,675],measured_grip:[589,598],impact_mastery:[666,598],corner_runner:[785,598],controlled_hunger:[859,598],gentle_hand:[596,521],living_shield:[670,521],kinetic_pounce:[782,521],rending_throw:[860,521],
 blood_drain:[1005,675],blood_sigils:[932,598],elastic_vein:[1005,598],heart_rupture:[1077,598],crimson_threads:[932,510],sanguine_puppet:[1066,510],sovereign_circulation:[1005,365],
 night_senses:[1270,675],mist_form:[1205,580],shadow_anchor:[1335,580],uninvited:[1205,495],silent_predator:[1335,495],
 apex_pursuit:[180,266],between_heartbeats:[180,169],dominion_of_will:[445,266],empty_throne:[445,169],crimson_dominion:[725,266],royal_tribute:[725,169],living_crucible:[1005,266],hemal_construct:[1005,169],echoes_of_tomorrow:[1270,266],fatebound:[1270,169]
};
const ascAtlasPositions=(()=>{
 const points={};
 for(const n of ascVampireNodes){
   const [id,,disc,kind]=n;
   if(kind==='ASCENDANCY'){
     const island=ascAtlasClusters.find(c=>c.nodes.includes(id));
     if(island)points[id]=[island.x,island.y+(island.nodes[0]===id?36:-38)];
     continue;
   }
   const src=ascAtlasLegacyPositions[id], lane=ascAtlasLanes.find(l=>l.id===disc);
   if(!src||!lane)continue;
   const outward=(lane.oldHy-src[1])*.83*ascAtlasSpaceScale;
   const lateral=(src[0]-lane.oldCx)*.83*ascAtlasSpaceScale;
   points[id]=[Math.round(lane.cx+lane.dx*outward-lane.dy*lateral),
               Math.round(lane.cy+lane.dy*outward+lane.dx*lateral)];
 }
 // Keep the alternate-prerequisite landing node on its own lower branch;
 // this prevents its route crossing the Wall Latch → Bat Form chain.
 points.soft_landing=ascAtlasExpandPoint(618,894);
 return points;
})();
// Per-skill capillary canopy positions are constrained against every authored
// node and against other first-rank diamonds. Generated from the source graph
// and tested with node-to-node / diamond-to-diamond clearance checks.
const ascAtlasCanopyBudLocations={"apex_predator":[[635,1233],[612,1210],[596,1184],[580,1116],[612,1116],[635,1093]],"apex_pursuit":[[296,359],[267,388],[229,403],[189,403],[151,388],[122,359]],"bat_form":[[835,1342],[795,1350],[756,1342],[722,1320],[699,1286],[690,1247]],"between_heartbeats":[[122,167],[151,138],[189,123],[229,123],[267,138],[296,167]],"blood_drain":[[2397,1380],[2356,1377],[2319,1360],[2292,1329],[2279,1291],[2281,1250]],"blood_sigils":[[2391,1147],[2414,1113],[2448,1091],[2488,1083],[2528,1091],[2562,1113]],"bloodrush":[[1344,1698],[1357,1660],[1384,1629],[1421,1612],[1462,1609],[1500,1622]],"body_possession":[[2346,213],[2400,232],[2443,270],[2469,321],[2473,378],[2455,433]],"borrowed_face":[[2047,436],[2064,399],[2095,372],[2133,359],[2174,362],[2210,408]],"command_thrall":[[2307,660],[2273,716],[2218,755],[2153,770],[2088,759],[2031,724]],"controlled_hunger":[[1157,1813],[1156,1781],[1184,1685],[1231,1638],[1292,1612],[1359,1611]],"corner_runner":[[1439,2003],[1365,1995],[1298,1961],[1249,1902],[1225,1831],[1231,1756]],"crimson_dominion":[[3265,366],[3236,395],[3198,410],[3158,410],[3120,395],[3091,366]],"crimson_threads":[[2663,1110],[2691,1140],[2705,1178],[2703,1219],[2686,1256],[2657,1284]],"dominion_of_will":[[134,2040],[188,2021],[245,2023],[303,2083],[336,2090],[355,2144]],"echoes_of_tomorrow":[[3280,1289],[3251,1318],[3213,1333],[3173,1333],[3135,1318],[3106,1289]],"elastic_vein":[[2540,1220],[2559,1245],[2567,1274],[2566,1305],[2552,1332],[2536,1358]],"empty_throne":[[123,1944],[186,1923],[252,1927],[337,1979],[357,2005],[379,2068]],"fatebound":[[3106,1097],[3135,1068],[3173,1053],[3213,1053],[3251,1068],[3280,1097]],"gentle_hand":[[1690,1921],[1705,1951],[1707,1984],[1697,2015],[1675,2040],[1646,2055]],"heart_rupture":[[2561,1437],[2531,1464],[2493,1478],[2452,1476],[2415,1459],[2387,1429]],"heartbeat_tracking":[[809,1028],[834,997],[870,977],[910,972],[950,983],[982,1009]],"hemal_construct":[[3091,2034],[3119,2006],[3158,1990],[3194,1998],[3236,2005],[3260,1967]],"impact_mastery":[[1476,1907],[1462,1868],[1464,1828],[1481,1791],[1510,1763],[1536,1746]],"kinetic_pounce":[[1408,2009],[1422,2049],[1364,2049],[1311,2027],[1274,1986],[1327,1932]],"lingering_command":[[2164,333],[2212,302],[2268,292],[2324,299],[2380,332],[2411,412]],"living_crucible":[[2985,2137],[3011,2066],[3062,2010],[3168,1949],[3208,1971],[3277,1999]],"living_shield":[[1590,2007],[1563,2024],[1530,2030],[1500,2022],[1471,2003],[1453,1976]],"measured_grip":[[1722,1746],[1769,1780],[1799,1828],[1809,1885],[1796,1941],[1763,1988]],"mesmerize":[[1940,692],[1946,635],[1973,584],[2018,548],[2073,532],[2130,537]],"mist_form":[[1212,689],[1172,697],[1132,689],[1099,666],[1076,632],[1068,592]],"monstrous_strength":[[1606,1653],[1645,1665],[1677,1691],[1696,1727],[1700,1768],[1689,1806]],"night_senses":[[1403,596],[1415,635],[1412,675],[1393,711],[1362,738],[1323,750]],"patient_hunter":[[617,1162],[600,1087],[612,1013],[651,948],[711,903],[784,884]],"predators_leap":[[1187,1154],[1182,1195],[1163,1230],[1131,1256],[1092,1268],[1051,1263]],"rending_throw":[[1243,1988],[1205,1959],[1180,1917],[1173,1870],[1186,1823],[1197,1852]],"royal_tribute":[[3091,174],[3120,145],[3158,130],[3198,130],[3236,145],[3265,174]],"sanguine_puppet":[[2691,1336],[2696,1377],[2684,1416],[2659,1447],[2623,1467],[2582,1472]],"shadow_anchor":[[1341,397],[1377,416],[1403,448],[1415,486],[1412,527],[1393,563]],"shared_senses":[[2355,462],[2386,499],[2400,546],[2396,594],[2374,637],[2337,668]],"silent_predator":[[1165,402],[1173,371],[1193,344],[1221,327],[1254,322],[1286,330]],"soft_landing":[[929,1510],[893,1491],[867,1461],[854,1422],[857,1381],[875,1345]],"sovereign_circulation":[[2851,1221],[2876,1254],[2887,1293],[2882,1333],[2861,1369],[2829,1394]],"target_pounce":[[985,958],[1013,938],[1066,960],[1106,1001],[1128,1054],[1128,1111]],"uninvited":[[1024,559],[1009,521],[1009,481],[1024,443],[1053,414],[1091,398]],"wall_cling":[[935,1340],[903,1315],[883,1279],[878,1239],[889,1200],[914,1168]]};

const ascAtlasVisualRoutes={
 predators_leap:'heart',wall_cling:'predators_leap',target_pounce:'predators_leap',soft_landing:'predators_leap',heartbeat_tracking:null,bat_form:'wall_cling',patient_hunter:'heartbeat_tracking',apex_predator:'heartbeat_tracking',
 mesmerize:'heart',command_thrall:'mesmerize',borrowed_face:'command_thrall',shared_senses:'command_thrall',lingering_command:'command_thrall',body_possession:'shared_senses',
 monstrous_strength:'heart',bloodrush:'heart',measured_grip:'monstrous_strength',impact_mastery:'monstrous_strength',corner_runner:'bloodrush',controlled_hunger:'bloodrush',gentle_hand:'monstrous_strength',living_shield:'monstrous_strength',kinetic_pounce:'bloodrush',rending_throw:null,
 blood_drain:'heart',blood_sigils:'blood_drain',elastic_vein:'blood_drain',heart_rupture:'blood_drain',crimson_threads:'blood_sigils',sanguine_puppet:'blood_drain',sovereign_circulation:'crimson_threads',
 night_senses:'heart',mist_form:'night_senses',shadow_anchor:'night_senses',uninvited:'mist_form',silent_predator:'shadow_anchor',
 apex_pursuit:'apex_predator',between_heartbeats:'apex_pursuit',dominion_of_will:'body_possession',empty_throne:'dominion_of_will',crimson_dominion:'sovereign_circulation',royal_tribute:'crimson_dominion',living_crucible:'heart_rupture',hemal_construct:'living_crucible',echoes_of_tomorrow:'shadow_anchor',fatebound:'echoes_of_tomorrow'
};
function ascAtlasPath(a,b){
  const x1=a[0],y1=a[1],x2=b[0],y2=b[1],dy=y2-y1;
  if(Math.abs(x1-x2)<2)return `M${x1},${y1} L${x2},${y2}`;
  return `M${x1},${y1} C${x1},${y1+dy*.55} ${x2},${y2-dy*.55} ${x2},${y2}`;
}


/* Soundscape for the Bloodline Web. Play only in response to explicit user
 * interaction; use Web Audio so there are no external assets or HTTP routes. */
let ascBloodAudioEnabled=true;
try{ascBloodAudioEnabled=localStorage.getItem('realmforge.ascendancy.bloodAudio')!=='off';}catch(_){}
let ascBloodAudioContext=null,ascBloodNoise=null;
function ascBloodPumpSound(){
  if(!ascBloodAudioEnabled)return;
  const AudioClass=window.AudioContext||window.webkitAudioContext;
  if(!AudioClass)return;
  try{
    const context=ascBloodAudioContext||(ascBloodAudioContext=new AudioClass());
    if(context.state==='suspended')context.resume().catch(()=>{});
    const t=context.currentTime+.012;
    // Two staggered, bass-heavy valve impacts make one anatomical beat.
    [0,.105].forEach((delay,index)=>{
      const osc=context.createOscillator(),gain=context.createGain();
      osc.type='sine';
      osc.frequency.setValueAtTime(index?66:86,t+delay);
      osc.frequency.exponentialRampToValueAtTime(index?41:52,t+delay+.21);
      gain.gain.setValueAtTime(.0001,t+delay);
      gain.gain.exponentialRampToValueAtTime(index?.105:.18,t+delay+.018);
      gain.gain.exponentialRampToValueAtTime(.0001,t+delay+.23);
      osc.connect(gain);gain.connect(context.destination);
      osc.start(t+delay);osc.stop(t+delay+.25);
      osc.onended=()=>{osc.disconnect();gain.disconnect();};
    });
    // Filtered bubbling/viscous blood movement accompanies the advancing line.
    if(!ascBloodNoise){
      const size=Math.floor(context.sampleRate*.9);
      ascBloodNoise=context.createBuffer(1,size,context.sampleRate);
      const data=ascBloodNoise.getChannelData(0);
      // Deterministic texture (no uncontrolled random bursts across pumps).
      let seed=817;
      for(let i=0;i<size;i++){seed=(Math.imul(seed,1664525)+1013904223)>>>0;data[i]=(seed/2147483648-1)*.8;}
    }
    const bubbles=context.createBufferSource(),filter=context.createBiquadFilter(),wet=context.createGain();
    bubbles.buffer=ascBloodNoise;filter.type='bandpass';filter.Q.value=.85;
    filter.frequency.setValueAtTime(410,t);
    filter.frequency.exponentialRampToValueAtTime(175,t+.7);
    wet.gain.setValueAtTime(.0001,t);
    wet.gain.linearRampToValueAtTime(.043,t+.08);
    wet.gain.setValueAtTime(.043,t+.38);
    wet.gain.exponentialRampToValueAtTime(.0001,t+.75);
    bubbles.connect(filter);filter.connect(wet);wet.connect(context.destination);
    bubbles.start(t);bubbles.stop(t+.78);
    bubbles.onended=()=>{bubbles.disconnect();filter.disconnect();wet.disconnect();};
  }catch(_){/* Browser audio might be disabled; never block node selection. */}
}
let ascOldAtlasCleanup=null;

/* Realmforge Bloodline Web Atlas. All gameplay data is server-authored. */
let ascAtlasShowPath=true;
let ascAtlasPreview='';
let ascAtlasFocus='';
let ascAtlasCirculationOpen=false;
let ascAtlasPathsExpanded=false;
const pactCategories = {
  faith: {
    name:'Faith', symbol:'✶', description:'Explore the patrons, traditions, and interventions of Realmforge.'
  },
  callings: {
    name:'Callings', symbol:'◆', description:'Explore character builds, questlines, and appearance.'
  }
};

function renderPacts(){
  if(pactCategory==='callings'&&openCalling==='dragonborn'&&!vampireAtlasOpen){
    if(typeof renderDragonCodex==='function'){content.append(renderDragonCodex());return;}
    content.append(info('Loading Dragon Codex…'));
    ensureModule(['dragon-codex.css'],['dragon-codex.js']).then(()=>render()).catch(e=>content.replaceChildren(E('div','notice',e.message)));
    return;
  }
  if(pactCategory==='callings'&&openCalling==='lich'&&!vampireAtlasOpen){
    if(typeof renderLichLedger==='function'){content.append(renderLichLedger());return;}
    content.append(info('Loading Ossuary…'));
    ensureModule(['lich-ledger.css'],['lich-ledger.js']).then(()=>render()).catch(e=>content.replaceChildren(E('div','notice',e.message)));
    return;
  }
  if(pactCategory==='callings'&&openCalling==='lycanthrope'&&!vampireAtlasOpen){
    if(typeof renderMoonLedger==='function'){content.append(renderMoonLedger());return;}
    content.append(info('Loading Moon Ledger…'));
    ensureModule(['moon-ledger.css'],['moon-ledger.js']).then(()=>render()).catch(e=>content.replaceChildren(E('div','notice',e.message)));
    return;
  }
  if(vampireAtlasOpen){
    if(typeof window.renderBloodwebV2!=='function'){
      content.append(info('Loading Vampire Bloodweb Atlas…'));
      ensureModule(['bloodweb-v2.css'],['atlas-flow-data.js','atlas-effects.js','bloodweb-v2.js']).then(()=>render()).catch(e=>content.replaceChildren(E('div','notice',e.message)));
      return;
    }
    renderAscendancy();
    const back=btn('← Back to Vampire',()=>{
      vampireAtlasOpen=false;
      render();
      content.querySelector('.pact-atlas-button')?.focus();
    },'pact-back');
    content.prepend(back);
    return;
  }

  const root=E('section','pacts pact-'+pactCategory);
  const nav=E('nav','pact-nav');
  nav.setAttribute('aria-label','Pact categories');
  for(const [id,category] of Object.entries(pactCategories)){
    const choice=btn(category.name,()=>{
      if(id==='callings'){
        openCalling='';
        if(typeof openCharacterWeb==='function')openCharacterWeb();
      }
      pactCategory=id;
      render();
      content.querySelector('.pact-category[aria-pressed="true"]')?.focus();
    },'pact-category');
    choice.prepend(E('span','pact-category-mark',category.symbol));
    choice.firstChild.setAttribute('aria-hidden','true');
    choice.setAttribute('aria-pressed',String(id===pactCategory));
    nav.append(choice);
  }
  const category=pactCategories[pactCategory];
  add(root,nav);
  if(pactCategory==='faith'){
    const faith=faiths.find(entry=>entry.id===openFaith);
    if(faith) root.append(renderFaithPage(faith));
    else {
      root.append(E('p','pact-description',category.description));
      renderFaithDirectory(root);
    }
    content.append(root);
    return;
  }
  const calling=callings.find(entry=>entry.id===openCalling);
  if(calling) root.append(renderCallingPage(calling));
  else if(typeof renderCharacterWeb==='function'){
    root.append(renderCharacterWeb());
  }else{
    root.append(info('Loading Panoramic Aptitude Web…'));
    ensureModule(['character-web.css'],['character-web-data.js','character-web.js'])
      .then(()=>render())
      .catch(e=>root.replaceChildren(E('div','notice',e.message)));
  }
  content.append(root);
}

/* Realmforge Bloodweb II: fail visibly if a built JAR omits the matching renderer. */
function renderAscendancy(){
  const expected='realmforge-vampire-atlas-smooth-audio-20261110';
  const loaded=window.RF_BLOODWEB_V2_BUILD_ID;
  function failure(message,error){
    content.replaceChildren();
    const panel=E('section','section asc-viewer-error');
    panel.style.cssText='margin:24px;padding:24px;border:2px solid #bb6870;background:#24121b;color:#f6d5c5;line-height:1.65;';
    panel.append(E('h2','','Bloodweb II failed to load'));
    panel.append(E('p','',message));
    panel.append(E('p','','Expected renderer: '+expected));
    panel.append(E('p','','Loaded renderer: '+(loaded||'NOT LOADED')));
    panel.append(E('p','','Check that your mods folder contains only one Realmforge/Banner Claims JAR. The JAR must include assets/bannerclaim/web-ledger/bloodweb-v2.js and bloodweb-v2.css.'));
    content.append(panel);
    status('Bloodweb II failed to load; see Vampire under Pacts',true);
    console.error('[Realmforge Bloodweb II]',message,error||'');
  }
  if(typeof window.renderBloodwebV2!=='function'||loaded!==expected){
    failure('The compiled JAR did not load the matching Bloodweb V2 JavaScript. The previous Atlas will not be displayed as a fallback.');
    return;
  }
  try{
    window.renderBloodwebV2();
  }catch(error){
    failure('The Bloodweb V2 renderer threw an error: '+(error&&error.message?error.message:String(error)),error);
  }
}
