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
let world = null, activeTab = 'lands', selectedHolding = '', searchText = '';
let politicsSub = 'offices', selectedTarget = '', workshopUrl = null, chronicleData = null;
let mySub = 'overview', adminSub = 'overview', adminKingdom = '', adminIntel = 'economy', adminData = null, catalog = null;
let warSub = 'muster', selectedWarHolding = '', selectedCompanyName = '', warPlanName = '';
let warMapCenter=null, warMapSpan=null;
const titles = {
  lands:['Lands & Territories',"THE KINGDOM'S DOMAIN",'Browse your holdings, inspect defenses, and travel to your banners.'],
  resources:['Resources & Treasury','THE ROYAL STORES','Inspect production, balances, and collect income from your holdings.'],
  mykingdom:['My Kingdom','THE CROWN AND ITS HOUSEHOLD','Found and personalize your kingdom, inspect its fortunes, and plan regiment doctrine.'],
  politics:['Politics & Diplomacy','THE FOREIGN OFFICE','Foreign kingdoms, diplomatic relations, espionage and discoveries.'],
  war:['War Council','THE MARSHAL’S OFFICE','Recruit, equip, station, and deploy your regiments from your holdings.'],
  admin:['Administration','THE ROYAL CHANCERY','Operator tools for NPC kingdoms, simulation, and the Faction Workshop.'],
  ascendancy:['Ascendancy','THE SANGUINE PATH','Explore the Vampire skill tree.'],
  chronicle:['Kingdom Chronicle','THE ROYAL ARCHIVES','Your discoveries, titles, and deeds in the world.']
};
const E=(tag,cls='',text)=>{const el=document.createElement(tag);if(cls)el.className=cls;if(text!==undefined)el.textContent=String(text);return el;};
function add(parent,...children){children.forEach(c=>{if(c!==null&&c!==undefined)parent.append(c)});return parent;}
function btn(label,click,cls=''){const b=E('button','button '+cls,label);b.type='button';b.addEventListener('click',click);return b;}
function info(text){return E('p','muted',text);}
function label(text){return E('span','label',text);}
function rule(){return E('div','rule');}
function section(title,extra){const root=E('section','section');const head=E('div','section-header');add(head,E('h3','',title));if(extra)add(head,E('span','count',extra));add(root,head);return root;}
function fact(name,value){const root=E('div','fact');add(root,E('small','',name),E('strong','',value));return root;}
function field(name,placeholder='',value=''){const root=E('div','field');const id='field-'+Math.random().toString(36).slice(2);const l=E('label','',name);l.htmlFor=id;const input=E('input');input.id=id;input.placeholder=placeholder;input.value=value;add(root,l,input);return {root,input};}
function selectField(name,items,value,formatter=v=>v){const root=E('div','field');const l=E('label','',name);const select=E('select');items.forEach(item=>{const o=E('option','',formatter(item));o.value=item;select.append(o)});select.value=value;add(root,l,select);return {root,select};}
function status(message,error=false){const el=byId('status');el.textContent=message;el.classList.toggle('error',error);}
function safeNumber(n){return Number.isFinite(Number(n))?Number(n).toLocaleString():'—';}
function holdings(){return world?.ledger?.entries||[];}
function key(e){return [e.dimension,e.x,e.y,e.z].join('|');}
function current(){return holdings().find(e=>key(e)===selectedHolding)||holdings()[0]||null;}
function coords(e){return {dimension:e.dimension,x:e.x,y:e.y,z:e.z};}
function isMine(e){return !!e.mine||!!e.treasury;}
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
async function refresh(silent=false){
  try{
    if(!silent)status('Updating the royal records…');
    world=await request('/api/state');
    byId('world-pill').textContent=world.diplomacy?.displayName||('Adventurer · '+(world.player||'Singleplayer'));
    byId('admin-tab').hidden=!world.canEditFactions;
    if(activeTab==='admin'&&!world.canEditFactions)activeTab='mykingdom';
    if(!selectedHolding||!holdings().some(e=>key(e)===selectedHolding))selectedHolding=holdings()[0]?key(holdings()[0]):'';
    render();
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
  return new Promise(resolve=>{
    const shade=E('div','bc-confirm-shade');
    const panel=E('div','bc-confirm-panel');
    panel.setAttribute('role','dialog');panel.setAttribute('aria-modal','true');
    const title=E('h3','','Confirm royal order');
    const body=E('p','',message);
    const controls=E('div','button-group');
    let settled=false;
    function done(answer){if(settled)return;settled=true;document.removeEventListener('keydown',onKey);shade.remove();resolve(answer);}
    function onKey(e){if(e.key==='Escape'){e.preventDefault();done(false);}}
    const cancel=btn('Cancel',()=>done(false),'secondary');
    const accept=btn('Confirm',()=>done(true),'gold');
    controls.append(cancel,accept);panel.append(title,body,controls);shade.append(panel);
    shade.addEventListener('click',e=>{if(e.target===shade)done(false);});
    document.body.append(shade);document.addEventListener('keydown',onKey);accept.focus();
  });
}
async function action(type,data={},confirmMessage=''){
  if(confirmMessage&&!(await ledgerConfirm(confirmMessage)))return;
  try{
    status('Sending request to Minecraft…');
    const result=await request('/api/action',{type,...data});
    status(result.message||'Request sent to the game server.');
    if(!['native','chronicle','garrison','travel'].includes(type))await refresh(true);
  }catch(e){status(e.message,true);}
}
function render(){
  document.querySelectorAll('.tab').forEach(t=>{const selected=t.dataset.tab===activeTab;t.classList.toggle('selected',selected);t.setAttribute('aria-selected',String(selected));});
  const [title,sub,description]=titles[activeTab];
  pageTitle.textContent=title;eyebrow.textContent=sub;pageDescription.textContent=description;
  document.body.classList.toggle('ascendancy-active',activeTab==='ascendancy');
  content.replaceChildren();
  if(!world){content.append(E('div','empty','Waiting for Minecraft world data…'));return;}
  if(world.pendingConquest?.dimension && activeTab!=='war'){
    const p=world.pendingConquest;
    const notice=section('Conquest decision pending',p.hold||'Victorious siege');
    notice.append(info('Your soldiers secured an NPC holding. Ownership has not changed yet; choose its fate in the War Council.'));
    notice.append(btn('Review Annex / Sack / Raze',()=>{activeTab='war';render();},'gold'));
    content.append(notice);
  }
  switch(activeTab){
    case 'lands':return renderHoldings(false);
    case 'resources':return renderHoldings(true);
    case 'mykingdom':return renderMyKingdom();
    case 'politics':return renderPolitics();
    case 'war':return renderWar();
    case 'admin':return renderAdmin();
    case 'chronicle':return renderChronicle();
    case 'ascendancy':return renderAscendancy();
  }
}
/** All managed holdings and three-cycle projects use the same authoritative saved server state. */
function renderConstructionManager(){
 const mine=world.diplomacy||{}, projects=world.construction||[];
 const panel=section('Kingdom Holding Manager',projects.length+' managed sites');
 if(!mine.myTeam){panel.append(info('Found a kingdom in My Kingdom before establishing its first hold. White banners no longer establish holdings.'));content.append(panel);return;}
 const establish=field('New holding name','e.g. Westwatch');
 if(mine.leader){
   panel.append(btn('Design a ten-soldier garrison doctrine in Regiment Manager',()=>openRegimentWorkshop(),'secondary'));
   panel.append(info('Establishing a 3×3 hold costs 300 emeralds before kingdom modifiers, including its first ten-soldier garrison. Build time: three economic cycles. Your map click confirms its location.'));
   const controls=E('div','button-group');controls.append(establish.root,btn('Select construction site on Xaero Map',()=>action('establish_hold',{name:establish.input.value}),'gold'));
   panel.append(controls);
 } else panel.append(info('Only your kingdom leader may found new holdings.'));
 // Field-regiment transfers are available without a holding, but only within
 // 32 blocks. Show actual eligible pairs rather than arbitrary distant names.
 const companies=world.companies||[];
 const fieldPairs=[];
 for(const from of companies)for(const to of companies){
   if(from.name===to.name||from.marching||to.marching||from.inCombat||to.inCombat
     ||from.dimension!==to.dimension)continue;
   const dx=Number(from.x)-Number(to.x),dz=Number(from.z)-Number(to.z);
   if(dx*dx+dz*dz<=32*32)fieldPairs.push({from,to});
 }
 if(fieldPairs.length){
   const transferPanel=section('Field Regiment Workshop',fieldPairs.length+' nearby pairs');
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
   panel.append(transferPanel);
 }else if(companies.length>=2)panel.append(info('Move two friendly regiments within 32 blocks to enable field transfers.'));
 if(!projects.length){panel.append(E('div','empty','No newly managed holdings or construction projects yet. Existing older banner claims are preserved.'));content.append(panel);return;}
 projects.forEach(p=>{
   const block=section(p.name,p.completed?'Completed Holding':'Under Construction');
   const progress=Number(p.progress)||0;
   block.append(E('p','muted',p.dimension+' · '+p.x+', '+p.z));
   if(!p.completed){block.append(metricBar('Construction completion',progress,100));block.append(E('p','muted',''+progress+'% · '+p.cycleCount+' economic cycles total · '+p.workers+' temporary craftsmen. No protected claim until completion.'));}
   block.append(richStats([['Garrison strength',p.garrisonStrength+'/'+p.garrisonCapacity,'Ten soldiers per detachment'],['Garrison tier',String((p.detachments||[]).length),'Maximum five detachments']]));
   const loc={dimension:p.dimension,x:p.x,z:p.z};
   if(p.blockaded)block.append(info('Blockaded: enemy regiments within 12 chunks. Mustering, replenishment, garrison upgrades, and soldier transfers are suspended.'));
   if(p.completed&&mine.leader){
     // The War Council and holding manager share the same saved regiments.
     // Stationing is administration, not a field-battle or defensive order.
     const stationedKey=[p.dimension,p.x,p.z].join('|');
     const near=(world.companies||[]).filter(c=>c.dimension===p.dimension&&
       ((Math.abs(Number(c.x)-p.x)<=24&&Math.abs(Number(c.z)-p.z)<=24)
        ||c.stationedAt===stationedKey));
     const station=section('Regiment station & troop transfers',near.length+' regiments in range');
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
     block.append(station);
   }
   (p.detachments||[]).forEach(g=>{
     const unit=section(g.name+' — Garrison '+g.tier,g.strength+'/10');
     const roster=E('div','roster-list');
     (g.roster||[]).forEach((s,i)=>{const line=E('div','diplomacy-row');add(line,E('strong','',String(i+1).padStart(2,'0')),E('span','',s.alive?(s.item||'Soldier').replace(/^hundred_years_war:scroll_/,'').replaceAll('_',' '):'Vacant'));roster.append(line);});
     unit.append(roster);
     if(mine.leader){
       const controls=E('div','button-group');
       if(g.strength<10){const recruit=btn('Recruit '+(10-g.strength)+' soldiers (5 emeralds each)',()=>action('garrison_recruit',{...loc,tier:g.tier,count:10-g.strength}),'secondary compact');recruit.disabled=!!p.blockaded;controls.append(recruit);}
       const doctrine=field('Apply ten-slot regiment doctrine','Saved doctrine name');
       unit.append(doctrine.root);
       const configure=btn('Apply to Garrison '+g.tier,()=>action('garrison_configure',{...loc,tier:g.tier,doctrine:doctrine.input.value}),'secondary compact');configure.disabled=!!p.blockaded;controls.append(configure);
       unit.append(controls);
     }
     block.append(unit);
   });
   if(mine.leader&&(p.detachments||[]).length<5){const upgrade=btn('Unlock next garrison tier ('+(p.detachments.length*100)+' emeralds base)',()=>action('garrison_upgrade',loc,'Purchase an additional independent ten-soldier garrison detachment?'),'gold');upgrade.disabled=!!p.blockaded;block.append(upgrade);}
   panel.append(block);
 });
 content.append(panel);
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
function renderInfrastructure(e){
 const cat=world.infrastructureCatalog||[];const panel=section('Holding Infrastructure','Virtual development · shared rules');
 const owned=new Map(String(e.infrastructure||'').split(';').filter(Boolean).map(s=>{
    const [category,tier,charter]=s.split(':');return [category,{tier:Number(tier),charter:charter||''}];
 }));
 let used=0;const slots=Number(e.capacity)||0;
 for(const entry of cat){const building=owned.get(entry.id);if(building){const b=entry.branches.find(b=>b.id===building.charter);used+=building.tier>1?(building.tier===3?b?.slotsIII:b?.slotsII)||1:1;}}
 const header=E('div','notice',`Building slots: ${used} / ${slots} · Growth points: ${e.mine?safeNumber(e.growth):'Private'} · One building per category; charter choices are exclusive.`);
 panel.append(header);
 function invoke(category,operation,charter='',warning=''){
   action('infrastructure',{...coords(e),category,operation,charter},warning);
 }
 cat.forEach(entry=>{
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
      b.disabled=!e.mine||slots<=used;buttons.append(b);
   }else if(building.tier===1){
      entry.branches.forEach(b=>{const cost=b.costII;
        const option=btn(`${b.label} II · ${cost.emeralds} E / ${cost.growth} growth · ${b.slotsII} slots`,
          ()=>invoke(entry.id,'specialize',b.id,`Adopt the ${b.label} development charter? The other specializations will be locked out until complete demolition.`),'secondary compact');
        option.disabled=!e.mine||used-1+b.slotsII>slots;option.title=infraEffectLines(b.effectsII).join(' | ');buttons.append(option);
      });
   }else if(building.tier===2){const cost=branch?.costIII; if(cost){
      const b=btn(`Improve to III · ${cost.emeralds} E / ${cost.growth} growth`,()=>invoke(entry.id,'upgrade'),'gold compact');
      b.disabled=!e.mine||used-(branch.slotsII||1)+(branch.slotsIII||1)>slots;buttons.append(b);
   }}
   if(building){const b=btn('Demolish — no refund',()=>invoke(entry.id,'demolish','',
       `Destroy all levels of ${entry.label}? Every invested emerald and growth point will be lost. You must rebuild from Level I to change charter.`),'danger compact');
     b.disabled=!e.mine;buttons.append(b);
   }
   item.append(buttons);panel.append(item);
 });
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
    b.disabled=!e.mine;unique.append(b);
 } else unique.append(E('small','',`Location: ${great.dimension} · ${great.x}, ${great.z}`));
 panel.append(unique);
 panel.append(info('All upgrades use your real inventory emeralds and stored development growth. Infrastructure development is virtual; no chunks are loaded or physical structures created.'));
 return panel;
}

function renderHoldings(resources){
  if(!resources)renderConstructionManager();
  const grid=E('div','grid');const left=section(resources?'Production Holdings':'Your Territories',safeNumber(holdings().length)+' listed');
  const filter=E('input','search');filter.placeholder='Search holdings, owners, or dimensions…';filter.setAttribute('aria-label','Search holdings');filter.value=searchText;
  const list=E('div','holding-list');
  function populate(){
    list.replaceChildren();const visible=holdings().filter(e=>[e.name,e.owner,e.dimension].join(' ').toLowerCase().includes(searchText.toLowerCase()));
    if(!visible.length){list.append(E('div','empty','No territories match your search.'));return;}
    visible.forEach(e=>{
      const b=E('button','holding'+(key(e)===selectedHolding?' selected':''));b.type='button';
      const text=E('span');add(text,E('strong','',e.name),E('small','',e.owner+' · '+(e.poi?'Crown Estate':'Holding')));
      add(b,text,E('span','arrow','›'));b.onclick=()=>{selectedHolding=key(e);render();};list.append(b);
    });
  }
  filter.oninput=()=>{searchText=filter.value;populate();};
  const top=E('div','toolbar');top.append(filter);if(resources)top.append(btn('Collect all',()=>action('collect',{},'Collect eligible stored resources from all your holdings?'),'gold compact'));
  add(left,top,list);populate();
  const e=current();const right=section(resources?'Holding Production':'Territory Details');
  if(!e){right.append(E('div','empty','No claims have been recorded in this world yet.'));add(grid,left,right);content.append(grid);return;}
  add(right,E('h3','detail-title',e.name),E('p','detail-sub',e.dimension+' · '+e.x+', '+e.y+', '+e.z));
  const badges=E('div','toolbar');
  add(badges,E('span','badge '+(e.mine?'good':'warn'),e.mine?'Your Kingdom':'Foreign Holding'),E('span','badge '+(e.siege==='Peaceful'?'good':'bad'),e.siege));
  right.append(badges);
  const facts=E('div','facts');
  if(resources){add(facts,fact('Production',e.outputs||'None'),fact('Stored resources',e.stored||'None'),fact('Treasury emeralds',e.emeralds<0?'Private':safeNumber(e.emeralds)),fact('Collection cycle',Math.max(0,Math.round((world.ledger.nextCycleMillis||0)/60000))+' minutes'));}
  else{add(facts,fact('Claim owner',e.owner),fact('Liege',e.liege),fact('Territory size',e.size+' × '+e.size+' chunks'),fact('Siege immunity',Math.ceil((e.cooldown||0)/60000)+' minutes'));}
  add(right,facts,rule());
  const actions=E('div','button-group');
  if(e.travelAllowed)actions.append(btn('Travel to banner',()=>action('travel',coords(e),'Travel to '+e.name+'?'),'gold'));
  if(e.treasury)actions.append(btn('Collect resources',()=>action('collect',coords(e))));
  if(e.mine&&!resources)actions.append(btn('Garrison Manager',()=>{activeTab='lands';render();},'secondary'));
  if(actions.children.length)right.append(actions);
  if(!resources){
    right.append(rule(),E('h3','subheading','Holding Upgrades'));
    const upgrades=[['garrison','Garrison',500],['fortifications','Fortifications',750],['administration','Administration',600],['bulwark','Bulwark',1000],['provisions','Siege Provisions',650],['counterworks','Sapping Counterworks',700],['border_watch','Border Watch',500],['last_stand','Last Stand',900]];
    const owned=new Set((e.extraUpgrades||'').split(','));
    const upgradesEl=E('div','upgrade-grid');
    const managed=(world.construction||[]).some(p=>p.completed&&p.dimension===e.dimension&&p.x===e.x&&p.z===e.z);
    upgrades.filter(([id])=>!(managed&&id==='garrison')).forEach(([id,name,cost])=>{
      const purchased=!!e[id]||owned.has(id);const box=E('div','upgrade');const text=E('div');add(text,E('strong','',name),E('small','',purchased?'Purchased':cost+' emeralds'));
      const b=btn(purchased?'Owned':'Buy',()=>action('upgrade',{...coords(e),upgrade:id},'Purchase '+name+' for '+cost+' emeralds?'),'compact'+(purchased?' secondary':''));b.disabled=purchased||!e.mine;
      add(box,text,b);upgradesEl.append(box);
    });right.append(upgradesEl);
    if(!e.poi)right.append(rule(),renderInfrastructure(e));
  }else{right.append(E('p','muted','Resource collection and treasury permissions are validated by the Minecraft server.'))}
  add(grid,left,right);content.append(grid);
}
function office(title,description,symbol,click,buttonText){
  const card=E('div','office-card');const text=E('div','office-text');
  add(text,E('h3','',title),E('p','',description),btn(buttonText,click,'compact'));
  const art=E('div','office-art',symbol);art.setAttribute('aria-hidden','true');add(card,text,art);return card;
}
/* The three realms of the Ledger: personal sovereignty, external affairs, and command. */
function subtabs(options,selected,choose){
  const tabs=E('div','subtabs');for(const [id,name] of options){const b=btn(name,()=>choose(id),'subtab'+(selected===id?' on':''));tabs.append(b);}return tabs;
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
async function doctrinesReady(){return request('/api/doctrines');}
const heraldicColors={
  white:'#f9fffe',orange:'#f9801d',magenta:'#c74ebd',light_blue:'#3ab3da',
  yellow:'#fed83d',lime:'#80c71f',pink:'#f38baa',gray:'#474f52',
  light_gray:'#9d9d97',cyan:'#169c9c',purple:'#8932b8',blue:'#3c44aa',
  brown:'#835432',green:'#5e7c16',red:'#b02e26',black:'#1d1d21',
  gold:'#e5b85f',none:'transparent'
};
const heraldicDevices=['lion','tower','falcon','stag','sun','moon','oak','sword',
 'dragon','crown','wolf','star'];
// Exactly the same 9x9 emblem masks as placed standards and troop markers.
const heraldicGlyphs={"lion":["..##.##..",".#######.","#########","##.###.##","###.#.###",".#######.","..#####..","..##.##..","..##.##.."],"tower":["##.###.##","#########",".#######.","..#####..","..##.##..","..##.##..","..##.##..",".##...##.","#########"],"falcon":["....#....","...###...","#########",".#######.","..#####..","...###...","...###...","..##.##..","..#...#.."],"stag":["#.#...#.#","##.#.#.##",".##.#.##.","..#####..","..#####..","..#.#.#..","..#####..","...###...","...#.#..."],"sun":["#...#...#",".#..#..#.","..#####..","..#####..","#########","..#####..","..#####..",".#..#..#.","#...#...#"],"moon":["..######.","..######.","..###....","..##.....","..##.....","..###....","...#####.","....####.",".....##.."],"oak":["...###...","..#####..",".#######.","#########",".#######.","..#####..","...###...","...###...","..#####.."],"sword":["....#....","...###...","...###...","...###...","....#....","#########","....#....","....#....","...###..."],"dragon":["...###...","...#####.","##.#####.","#######..","...#####.","..#####..",".#####...","..##.##..","..#...###"],"crown":["#...#...#","##..#..##","###.#.###","#########",".#######.",".#######.",".#######.","#########","#########"],"wolf":["#.......#","##.....##","###...###","#########","##.###.##","#########",".##.#.##.","..#####..","...###..."],"star":["....#....","....#....","...###...","#########",".#######.","..#####..","..##.##..",".##...##.","#.......#"]};
const heraldicLayouts=['plain','split','quartered','cross','diagonal','chevron'];
function currentHeraldry(id){
  const defaults={device:'lion',field:'red',charge:'white',trim:'gold',layout:'plain'};
  if(String(id||'').startsWith('custom:')){
    const data=String(id).split(':');
    if(data.length===6&&heraldicDevices.includes(data[1])
      &&heraldicColors[data[2]]&&heraldicColors[data[3]]
      &&Object.hasOwn(heraldicColors,data[4])&&heraldicLayouts.includes(data[5]))
      return {device:data[1],field:data[2],charge:data[3],trim:data[4],layout:data[5]};
  }
  const found=/^(crimson|azure|verdant|sable)_(\w+)$/.exec(String(id||''));
  if(found&&heraldicDevices.includes(found[2]))
    return {...defaults,device:found[2],
      field:{crimson:'red',azure:'blue',verdant:'green',sable:'black'}[found[1]]};
  const legacy=['saharim','greenwarden','eastfold','grukmar','khazrad',
    'aeloria','mournhollow','ashenreach'];
  const idx=legacy.indexOf(String(id||''));
  if(idx>=0)return {...defaults,device:heraldicDevices[(idx*3+2)%12],
    field:['red','green','blue','black','purple','cyan','white','gray'][idx]};
  return defaults;
}
function heraldryDesigner(dip){
  const frame=E('div','heraldry-editor');
  const before=currentHeraldry(dip.heraldry);
  const dyeChoices=Object.keys(heraldicColors).filter(x=>x!=='gold'&&x!=='none');
  const device=selectField('Emblem / charge',heraldicDevices,before.device,pretty);
  const field=selectField('Banner field color',dyeChoices,before.field,pretty);
  const charge=selectField('Emblem color',dyeChoices,before.charge,pretty);
  const trim=selectField('Border / trim',['none',...dyeChoices],before.trim==='gold'?'yellow':before.trim,pretty);
  const layout=selectField('Field division',heraldicLayouts,before.layout,pretty);
  const choices=E('div','heraldry-controls');
  [device,field,charge,trim,layout].forEach(p=>choices.append(p.root));
  const preview=E('div','heraldry-preview');
  const cloth=E('div','heraldry-cloth');
  const division=E('div','heraldry-division');
  const chargeShape=E('div','heraldry-charge');
  const border=E('div','heraldry-border');
  const caption=E('div','heraldry-caption');
  cloth.append(division,chargeShape,border);
  preview.append(cloth,caption);
  function value(){
    return 'custom:'+[
      device.select.value,field.select.value,charge.select.value,
      trim.select.value,layout.select.value
    ].join(':');
  }
  function redraw(){
    const base=heraldicColors[field.select.value]||'#b02e26';
    const ink=heraldicColors[charge.select.value]||'#ffffff';
    const trimColor=heraldicColors[trim.select.value]||'transparent';
    cloth.style.background=base;
    division.className='heraldry-division heraldry-'+layout.select.value;
    division.style.setProperty('--heraldry-accent',trim.select.value==='none'?ink:trimColor);
    chargeShape.replaceChildren();
    const silhouette=heraldicGlyphs[device.select.value]||heraldicGlyphs.star;
    silhouette.forEach(row=>{for(const cell of row){
      const pixel=E('i','heraldry-pixel'+(cell==='#'?' lit':''));
      if(cell==='#')pixel.style.backgroundColor=ink;
      chargeShape.append(pixel);
    }});
    border.style.backgroundColor=trimColor;
    border.style.display=trim.select.value==='none'?'none':'block';
    caption.textContent=pretty(field.select.value)+' '+pretty(device.select.value)
      +' • '+pretty(layout.select.value);
  }
  [device,field,charge,trim,layout].forEach(p=>p.select.addEventListener('change',redraw));
  redraw();
  const save=btn('Adopt Heraldry',()=>action('diplomacy',
    {operation:'heraldry',value:value()}),'gold');
  save.disabled=!dip.leader;
  frame.append(preview,choices,save,
    E('p','muted','Your saved design appears on troop markers and official Kingdom Banners. '
      +'Craft a Kingdom Banner from a white banner and stick. Placing it stamps your current heraldry. '
      +'Emblems use matching pixel-art heraldic charges on troop markers and placed standards.'));
  return frame;
}
function renderMyKingdom(){
  const dip=world.diplomacy||{};
  content.append(subtabs([['overview','Royal Overview'],['holdings','Establish Holds'],['identity','Kingdom Identity'],['doctrine','Regiment Doctrines'],['household','Members & Invitations']],mySub,v=>{mySub=v;render();}));
  if(mySub==='holdings'){renderConstructionManager();return;}
  if(mySub==='overview'){
    const mine=holdings().filter(e=>e.mine);const companies=world.companies||[];
    content.append(richStats([['My Kingdom',dip.displayName||'Unregistered',dip.myTeam?'Registered banner':'Found a kingdom to begin'],['Holdings',mine.length,'Owned territory records'],['Field Regiments',companies.length,companies.reduce((n,c)=>n+(Number(c.strength)||0),0)+' soldiers'],['Treasuries',mine.filter(e=>e.treasury).length,'Managed resource stores']]));
    const grid=E('div','grid');const left=section(dip.myTeam?'The Crown at a Glance':'Found Your Kingdom');
    left.append(btn('Establish or Manage Holdings',()=>{mySub='holdings';render();},'gold full'));
    left.append(info(dip.myTeam?'Your kingdom exists in the world scoreboard. Its color, public name, and membership are editable without touching NPC kingdom simulation.':'A registered player kingdom is distinct from the admin-created NPC empires. Begin here; then establish holdings from the Kingdom Holding Manager in Territories.'));
    if(!dip.myTeam){const n=field('Kingdom name','3–24 letters, numbers, or underscores');left.append(n.root,btn('Register My Kingdom',()=>action('diplomacy',{operation:'create',value:n.input.value}),'gold'));}
    else{left.append(E('div','notice','Registered identity: '+dip.displayName+' · heraldic color: '+pretty(dip.color)));left.append(btn('Customize Kingdom',()=>{mySub='identity';render();},'gold'),btn('Organize Members',()=>{mySub='household';render();},'secondary'));}
    const right=section('Territorial Footprint');if(!mine.length)right.append(E('div','empty','No completed holdings. Use Establish Holds above to select a construction site on Xaero World Map.'));
    else mine.slice(0,8).forEach(e=>{const r=E('div','diplomacy-row');add(r,E('div','',e.name),btn('Inspect',()=>{selectedHolding=key(e);activeTab='lands';render();},'secondary compact'));right.append(r);});
    add(grid,left,right);content.append(grid);return;
  }
  if(mySub==='identity'){
    const grid=E('div','grid');const left=section('Royal Identity');
    if(!dip.myTeam){left.append(E('div','notice','Register your kingdom in the Royal Overview before changing its identity.'));}
    else{
      const rename=field('Public kingdom name','A name shown to other realms',dip.displayName||'');rename.input.maxLength=32;
      left.append(rename.root,info('Renaming changes the scoreboard display name, not the stable internal kingdom ID.'));
      const b=btn('Save Kingdom Name',()=>action('diplomacy',{operation:'rename',value:rename.input.value}),'gold');b.disabled=!dip.leader;left.append(b);
      const colors=['white','gray','dark_gray','black','red','dark_red','gold','yellow','green','dark_green','aqua','dark_aqua','blue','dark_blue','light_purple','dark_purple'];
      const pick=selectField('Heraldic team color',colors,dip.color||'white',pretty);left.append(rule(),pick.root);const save=btn('Apply Color',()=>action('diplomacy',{operation:'color',value:pick.select.value}),'gold');save.disabled=!dip.leader;left.append(save);
      left.append(rule(),E('h3','subheading','Royal Heraldry'),heraldryDesigner(dip));
      left.append(E('p','muted','Holding cores are automatically placed when a Ledger construction project finishes and its structure loads. Decorative banners do not establish territory.'));
      if(!dip.leader)left.append(E('p','notice','Only the reigning kingdom leader can change name or heraldic color.'));
    }
    const right=section('Kingdom Identity');
    if(!catalog){right.append(E('div','empty','Loading available kingdom traditions…'));catalogReady().then(()=>{if(activeTab==='mykingdom'&&mySub==='identity')render();}).catch(e=>status(e.message,true));add(grid,left,right);content.append(grid);return;}
    const source=catalog.playerTraits||{};
    for(const [group,label] of [['primary','Primary Kingdom Type'],['secondary','Secondary Kingdom Type'],['personality','Personality']]){
      const kinds=source[group]||[];
      if(!kinds.length)continue;
      const current=dip[group]||kinds[0].id;
      const picker=selectField(label,kinds.map(k=>k.id),current,id=>(kinds.find(k=>k.id===id)||{}).name||pretty(id));
      const notes=E('div','notice');
      const detail=()=>{const choice=kinds.find(k=>k.id===picker.select.value);notes.replaceChildren();if(choice)add(notes,E('strong','',choice.name),E('p','',choice.lore),E('p','', 'Benefit: '+choice.boon),E('p','', 'Drawback: '+choice.bane));};
      picker.select.addEventListener('change',detail);detail();
      const save=btn('Adopt '+label,()=>action('diplomacy',{operation:group,value:picker.select.value}),'secondary compact');save.disabled=!dip.leader;
      right.append(picker.root,notes,save);
    }
    add(grid,left,right);content.append(grid);return;
  }
  if(mySub==='household'){
    const grid=E('div','grid');const left=section('Kingdom Council & Membership');
    if(!dip.myTeam)left.append(info('Your kingdom must be founded before it can invite or govern members.'));
    else{
      const people=E('div','stack tight');(dip.members||[]).forEach(m=>{const row=E('div','diplomacy-row');add(row,E('strong','',m));if(dip.leader&&m!==world.player)row.append(btn('Remove',()=>action('diplomacy',{operation:'kick',value:m},'Remove '+m+'?'),'secondary compact'));people.append(row);});left.append(people);
      if(dip.leader){const f=field('Invite a player','Online Minecraft username');left.append(rule(),f.root,btn('Send Invitation',()=>action('diplomacy',{operation:'invite',value:f.input.value}),'gold'));}
    }
    const right=section('Membership & Governance');if((dip.invites||[]).length){right.append(E('h3','subheading','Invitations'));(dip.invites||[]).forEach(invite=>right.append(E('p','',invite),btn('Accept Invitation',()=>action('diplomacy',{operation:'accept'}),'gold'),btn('Decline',()=>action('diplomacy',{operation:'decline'}),'secondary')));}
    if(dip.myTeam){right.append(E('div','notice','Leaving or disbanding is limited by existing holding-ownership rules.'));right.append(btn(dip.leader?'Disband Kingdom':'Leave Kingdom',()=>action('diplomacy',{operation:dip.leader?'disband':'leave'},'Are you sure? This changes kingdom membership.'),'danger'));}
    add(grid,left,right);content.append(grid);return;
  }
  if(mySub==='doctrine')return renderDoctrine();
}
let doctrinePlans=null, doctrineChoice='', doctrineName='', doctrineSlots=[];
async function renderDoctrine(){
 const dip=world.diplomacy||{};
 if(!dip.myTeam){content.append(E('div','empty','Found a kingdom before creating military doctrines.'));return;}
 const panel=section('Regiment Doctrines');
 panel.append(info('Regiment Manager manages a complete saved troop roster and its equipment. The same doctrine supports mustering at an eligible hold and refitting surviving soldiers when they return.'));
 panel.append(btn('New Regiment Doctrine',()=>openRegimentWorkshop(), 'gold full'));
 panel.append(btn('Manage Regiment Doctrines',()=>openRegimentWorkshop(), 'secondary full'));
 content.append(panel);
}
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
  const dip=world.diplomacy||{};
  content.append(subtabs([['offices','Foreign Office'],['standings','World Standings'],['relations','Foreign Relations'],['dossiers','Intelligence Dossiers'],['intrigue','Espionage']],politicsSub,v=>{politicsSub=v;render();}));
  if(politicsSub==='offices'){
    content.append(richStats([['Known Kingdoms',(dip.kingdoms||[]).length,'Recorded foreign governments'],['Own Standing',dip.myTeam?'Registered':'Independent','Diplomatic actor'],['Foreign Holdings',holdings().filter(e=>!e.mine).length,'Known territories']]));
    const cards=E('div','cards');add(cards,office('World Standings','See the strongest armies, wealthiest realms, widest domains, and earned kingdom reputations.','♛',()=>{politicsSub='standings';render();},'View Kingdom Distinctions'),office('Foreign Courts','Compare relations, declare war, offer tribute and negotiate peace.','⚜',()=>{politicsSub='relations';render();},'Open Diplomatic Register'),office('Intelligence Dossiers','Read discoveries and reports you have actually recorded about neighboring realms.','✦',()=>{politicsSub='dossiers';render();},'Browse Dossiers'),office('Intelligence Bureau','Choose known foreign holdings for covert actions.','✥',()=>{politicsSub='intrigue';render();},'Open Espionage'));
    content.append(cards,E('p','muted','The Chronicle is now its own main tab; your kingdom identity and membership live in My Kingdom.'));return;
  }
  if(politicsSub==='standings'){
    const box=section('Kingdom Distinctions','Live standings · earned reputations');
    box.append(E('p','muted','Standings use recorded holdings, standing soldiers and treasury reserves. Player inventory emeralds are excluded. Leaderboard crowns require a sustained lead; historical titles reflect recorded military events. Titles describe existing strategic conditions without extra stat buffs.'));
    const realms=[];
    if(dip.myTeam)realms.push({name:(dip.displayName||'My Kingdom')+' (Your Kingdom)',standings:dip.myStandings||[]});
    (dip.kingdoms||[]).forEach(k=>realms.push({name:k.name,standings:k.standings||[]}));
    realms.forEach(k=>{
      const panel=E('div','dossier');panel.append(E('h3','subheading',k.name));
      for(const distinction of k.standings)panel.append(E('p','',distinction));
      box.append(panel);
    });
    const stats=world.worldStandings164||[];
    if(stats.length){
      const rankings=[['holdings','Holdings controlled'],['field','Field soldiers'],['regiments','Regiments'],
        ['garrison','Garrison soldiers'],['treasury','Treasury emeralds'],['grossIncome','Gross income/cycle'],
        ['upkeep','Upkeep/cycle'],['netIncome','Net income/cycle'],['development','Territorial development'],
        ['infrastructure','Infrastructure facilities'],['trading','Active trade partners'],['wars','Active wars']];
      const holder=section('Kingdom Statistics','Actual saved values · NPC kingdoms');
      const pick=E('select','input');rankings.forEach(([key,label])=>{
          const option=E('option','',label);option.value=key;pick.append(option);
      });
      pick.setAttribute('aria-label','Leaderboard category');holder.append(pick);
      const list=E('div','stack');holder.append(list);
      const draw=()=>{list.replaceChildren();const key=pick.value;
        [...stats].sort((a,b)=>(Number(b[key])||0)-(Number(a[key])||0)||String(a.name).localeCompare(String(b.name)))
          .forEach((row,i)=>{const div=E('div','foreign-card');
            add(div,E('strong','',`${i+1}. ${row.name}`),E('strong','',safeNumber(row[key]||0)));list.append(div);
          });
      };pick.addEventListener('change',draw);draw();box.append(holder);
    }
    if(!realms.length)box.append(E('div','empty','No registered kingdoms yet.'));
    content.append(box);return;
  }
  if(politicsSub==='relations'){
    const box=section('Known Foreign Powers',(dip.kingdoms||[]).length+' recognized');
    const rows=E('div','stack');(dip.kingdoms||[]).forEach(k=>{
      const row=E('div','foreign-card');const text=E('div','foreign-heading');add(text,E('strong','',k.name),E('small','',k.relation),E('small','',k.id.startsWith('npc:')?'NPC realm · intelligence will expand as your kingdom encounters it':'Player kingdom · scoreboard diplomacy'));
      const actions=E('div','button-group');for(const [caption,op,tone] of [['Declare War','war','danger'],['Seek Peace','peace','secondary'],['Offer Tribute','tribute','gold']]){
        const b=btn(caption,()=>action('diplomacy',{operation:op,value:k.id+(op==='tribute'?':1':'')},op==='war'?'Declare war on '+k.name+'?':''),tone+' compact');b.disabled=!dip.leader;actions.append(b);
      }add(row,text,actions);rows.append(row);
    });box.append(rows.children.length?rows:E('div','empty','You have no known foreign kingdoms yet.'));content.append(box,E('div','notice','Foreign intelligence is limited to information currently exposed by the world. Unobserved troop counts, secret ambitions and hidden plans are not fabricated.'));return;
  }
  if(politicsSub==='dossiers'){
    if(!chronicleData){content.append(E('div','empty','Retrieving your discovered intelligence…'));request('/api/chronicle').then(d=>{chronicleData=d;if(activeTab==='politics'&&politicsSub==='dossiers')render();}).catch(e=>content.replaceChildren(E('div','empty',e.message)));return;}
    const entries=chronicleData.entries||[];
    const sectionD=section('Diplomatic Intelligence Records',entries.length+' journal entries');
    sectionD.append(E('p','muted','These dossiers use your actual recorded Chronicle entries. Reports appear as you learn them. No undiscovered troop positions, treasury, or AI plans are revealed.'));
    (dip.kingdoms||[]).forEach(k=>{
      const name=k.name.replace(/\s*\([^)]*\)\s*$/,'');
      const mentions=entries.filter(e=>[e.title,e.detail,e.source,e.heardIn].join(' ').toLowerCase().includes(name.toLowerCase()));
      const box=E('div','dossier');add(box,E('strong','',name),E('span','badge',mentions.length+' recorded discoveries'));
      if(!mentions.length)box.append(E('p','muted','No personal reports recorded about this realm. Build local familiarity, gather intelligence, and discover news in the world.'));
      else mentions.slice(-6).reverse().forEach(m=>{const row=E('div','chronicle-entry');add(row,E('small','',m.category+' · Day '+m.day),E('strong','',m.title),E('p','',m.detail),E('small','',m.source+' · '+m.heardIn));box.append(row);});
      sectionD.append(box);
    });content.append(sectionD);return;
  }
  if(politicsSub==='intrigue'){
    const box=section('Covert Operations');box.append(info('Select a known foreign holding; game rules check hostility, available resources, and action eligibility.'));
    const targets=holdings().filter(e=>!e.mine);if(!targets.length){box.append(E('div','empty','No foreign holdings have been recorded.'));content.append(box);return;}
    if(!selectedTarget||!targets.some(e=>key(e)===selectedTarget))selectedTarget=key(targets[0]);
    const pick=selectField('Target holding',targets.map(key),selectedTarget,v=>{const e=targets.find(e=>key(e)===v);return e?e.name+' · '+e.owner:v;});pick.select.onchange=()=>{selectedTarget=pick.select.value;};box.append(pick.root);
    const intelExplanations={
      intelligence:'Purchases intelligence on the target holding. Reveals information already observable to your agents; it does not create troops or change their strength.',
      sabotage:'Covertly disrupts target activity when eligible. The server checks the actual intrigue effect and expiry.',
      embargo:'Interferes with target estate exports while active; this may also cost political goodwill.',
      bribe:'Attempts to influence local relations through a paid covert action.',
      unrest:'Encourages instability at the selected holding; effectiveness depends on the server intrigue rules.',
      contamination:'Interferes with estate resource output for a limited period.'
    };
    Object.entries(intelExplanations).forEach(([k,v])=>box.append(E('p','trait-detail',pretty(k)+': '+v)));
    const ops=E('div','button-group screen-link');['intelligence','sabotage','embargo','bribe','unrest','contamination'].forEach(op=>ops.append(btn(pretty(op),()=>{const target=targets.find(e=>key(e)===pick.select.value);if(target)action('intrigue',{operation:op,...coords(target)},'Attempt '+pretty(op)+' at '+target.name+'?');},'compact')));
    box.append(ops);content.append(box);
  }
}
function tacticalMap(places,selected,onChoose,companies=[]){
  const map=E('div','tactical-map');map.setAttribute('aria-label','Interactive holding planner: drag to pan, mouse wheel to zoom');
  const all=[...places,...companies];if(!all.length){map.append(E('div','empty','No coordinates plotted yet.'));return map;}
  const xs=all.map(e=>Number(e.x)||0),zs=all.map(e=>Number(e.z)||0);
  if(!warMapCenter)warMapCenter={x:(Math.min(...xs)+Math.max(...xs))/2,z:(Math.min(...zs)+Math.max(...zs))/2};
  if(!warMapSpan)warMapSpan=Math.max(160,Math.max(...xs)-Math.min(...xs),Math.max(...zs)-Math.min(...zs))*1.3;
  const layer=E('div','map-layer');map.append(layer);
  const controls=E('div','map-controls');const zoom=(factor)=>{warMapSpan=Math.max(32,Math.min(131072,warMapSpan*factor));draw();};
  controls.append(btn('+',()=>zoom(.65),'compact'),btn('−',()=>zoom(1.55),'compact'),btn('Fit',()=>{warMapCenter={x:(Math.min(...xs)+Math.max(...xs))/2,z:(Math.min(...zs)+Math.max(...zs))/2};warMapSpan=Math.max(160,Math.max(...xs)-Math.min(...xs),Math.max(...zs)-Math.min(...zs))*1.3;draw();},'compact'));
  map.append(controls);
  const legend=E('span','map-legend');map.append(legend);
  function draw(){layer.replaceChildren();
    const aspect=map.clientWidth>0?map.clientWidth/map.clientHeight:1.5;
    const px=e=>({left:(50+(Number(e.x)-warMapCenter.x)/warMapSpan*80/aspect)+'%',top:(50+(Number(e.z)-warMapCenter.z)/warMapSpan*80)+'%'});
    for(const e of places){const pos=px(e);const pin=E('button','map-hold'+(selected===key(e)?' active':''));pin.type='button';
      pin.style.left=pos.left;pin.style.top=pos.top;pin.title=e.name+' · '+e.x+', '+e.z;
      pin.append(E('span','map-diamond','◆'),E('span','map-hold-name',e.name));pin.onclick=()=>onChoose(e);layer.append(pin);}
    for(const c of companies){const pos=px(c);const pin=E('div','map-company','● '+c.name);pin.style.left=pos.left;pin.style.top=pos.top;pin.title=c.name+' · '+c.x+', '+c.z;layer.append(pin);}
    legend.textContent='◆ Named holds  ● Regiments   ·   Center '+Math.round(warMapCenter.x)+', '+Math.round(warMapCenter.z)+'   ·   Scale '+Math.round(warMapSpan)+' blocks';
  }
  map.addEventListener('wheel',e=>{e.preventDefault();zoom(e.deltaY<0?.8:1.25);},{passive:false});
  let drag=null;map.addEventListener('pointerdown',e=>{if(e.target.closest('button'))return;drag={x:e.clientX,z:e.clientY,cx:warMapCenter.x,cz:warMapCenter.z};map.setPointerCapture(e.pointerId);});
  map.addEventListener('pointermove',e=>{if(!drag)return;const rect=map.getBoundingClientRect();const aspect=rect.width/rect.height;warMapCenter={x:drag.cx-(e.clientX-drag.x)/rect.width*warMapSpan*aspect/0.8,z:drag.cz-(e.clientY-drag.z)/rect.height*warMapSpan/0.8};draw();});
  map.addEventListener('pointerup',()=>{drag=null;});map.addEventListener('pointercancel',()=>{drag=null;});
  draw();return map;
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
function renderWar(){
  renderConquestDecision();
  content.append(subtabs([['muster','Muster & Reinforce'],['companies','Regiment Rosters'],['map','Strategic Map'],['garrisons','Hold Garrisons']],warSub,v=>{warSub=v;render();}));
  const own=holdings().filter(e=>e.mine&&!e.poi),companies=world.companies||[];
  content.append(richStats([['Eligible Holds',own.length,'Valid places to muster'],['Active Regiments',companies.length,'Up to 16 per player'],['Field Strength',companies.reduce((n,c)=>n+(Number(c.strength)||0),0),'Troops in recorded regiments']]));
  if(warSub==='garrisons'){renderConstructionManager();return;}
  if(warSub==='muster'){
    if(world.diplomacy?.myTeam&&!doctrinePlans){doctrinesReady().then(d=>{doctrinePlans=d;if(activeTab==='war'&&warSub==='muster')render();}).catch(e=>status('Could not load saved doctrines: '+e.message,true));}
    const grid=E('div','grid war-grid');const left=section('Muster a Doctrine Regiment');
    left.append(E('div','notice','Choose a saved doctrine, name the regiment, and muster at an eligible holding. Cost: 50 emeralds per filled soldier slot plus 100 for specialized field roles. The complete saved roster and loadout is used.'));
    const names=Object.keys(doctrinePlans||{});
    if(!names.length){left.append(E('div','empty','No saved doctrines yet. Design one in My Kingdom → Regiment Doctrines before mustering.'));left.append(btn('Design Doctrine',()=>{activeTab='mykingdom';mySub='doctrine';render();},'gold'));}
    else {
      if(!names.includes(warPlanName))warPlanName=names[0];
      const plan=selectField('Regiment doctrine',names,warPlanName);plan.select.onchange=()=>{warPlanName=plan.select.value;render();};
      const pick=selectField('Recruit at holding',own.map(key),selectedWarHolding||own[0]&&key(own[0])||'',v=>own.find(e=>key(e)===v)?.name||v);pick.select.onchange=()=>{selectedWarHolding=pick.select.value;};
      const name=field('Regiment name (optional)','Defaults to doctrine name');name.input.maxLength=32;
      left.append(plan.root,pick.root,name.root);
      const roster=E('div','company-slot-grid');(doctrinePlans[warPlanName]||[]).forEach((unit,i)=>roster.append(E('div','company-slot',(i+1)+'. '+(typeof unit==='string'?unit:unit.item).split(':').pop().replace(/^scroll_/,'').replaceAll('_',' '))));left.append(E('h3','subheading','Planned Regiment Roster'),roster);
      const filled=(doctrinePlans[warPlanName]||[]).filter(u=>Boolean(typeof u==='string'?u:u?.item)).length;
      const musterCost=filled*50+((doctrinePlans[warPlanName]?.[0]?.fieldRole||'line').toLowerCase()==='line'?0:100);
      const muster=btn('Muster Doctrine Regiment · '+musterCost+' emeralds',()=>{const h=own.find(e=>key(e)===pick.select.value);if(h)action('muster',{doctrine:plan.select.value,name:name.input.value.trim(),...coords(h)},'Spend '+musterCost+' emeralds to muster '+(name.input.value.trim()||plan.select.value)+' at '+h.name+'? This creates the entire authorized regiment with its saved loadouts.');},'gold full');muster.disabled=!own.length;left.append(muster);
    }
    if(!own.length)left.append(E('p','muted','Establish a holding in My Kingdom > Establish Holds, then wait for construction to complete.'));
    const right=section('Recruitment & Equipment');[['1','Save a doctrine','My Kingdom → Regiment Doctrines'],['2','Choose a holding','Must be an eligible owned claim'],['3','Muster the regiment','Pay 50 emeralds per filled slot (+100 for specialized roles); custom name optional'],['4','Ready for service','Each regiment uses the complete saved doctrine roster'],['5','Deploy and give orders','Use the existing regiment command system']].forEach(([n,title,desc])=>{const r=E('div','step-row');add(r,E('b','step-num',n),E('div','',title+' — '+desc));right.append(r);});
    add(grid,left,right);content.append(grid);return;
  }
  if(warSub==='companies'){
    if(doctrinePlans===null&&world.diplomacy?.myTeam){doctrinesReady().then(d=>{doctrinePlans=d;if(activeTab==='war'&&warSub==='companies')render();}).catch(e=>status('Doctrine comparison unavailable: '+e.message,true));}
    const main=section('Regiment Registry',companies.length+' regiments');main.append(info('Regiments recruited from doctrines receive their full saved roster and loadouts. Return to a friendly holding and select Refit to change a regiment.'));
    if(!companies.length)main.append(E('div','empty','No regiments mustered. Recruit one at an eligible holding.'));
    for(const c of companies){const card=E('div','company-detail');const header=E('div','company-heading');add(header,E('div','',c.name+' · '+pretty(c.role)),E('strong','',c.strength+' / '+(c.slots?.length||10)+' soldiers'));card.append(header,E('p','muted',pretty(c.order)+' · '+pretty(c.composition)+' · '+c.dimension+' at '+c.x+', '+c.z));
      card.append(richStats([['Doctrine',c.doctrine||'Unassigned','Original muster plan'],['Rank',c.veteranRank||'Recruit','Level '+c.veteranLevel+' · XP '+c.veteranExperience],['Role',pretty(c.role),'Role roll '+(c.roleRollBonus>=0?'+':'')+c.roleRollBonus],['Orders',pretty(c.order),c.marching?'Marching':'Stationary'],['Combat',c.inCombat?'Engaged':'Out of combat','Encamp roll +'+c.encampRollBonus],['Sight',Number(c.effectiveSightChunks||0).toFixed(1)+' chunks','Base '+c.baseSightChunks+' chunks'],['Veteran Bonus','+'+c.veteranRollBonus+' roll','+'+c.soldierHealthBonus+' HP, +'+c.soldierDamageBonus+' damage'],['Artillery',c.artillery||0,'Operational siege units'],['Hero',c.hero||'None',c.heroTrait||'No trait'],['Hero Ability',c.heroAbility||'None','If a living hero is assigned'],['Origin',c.originX+', '+c.originZ,c.dimension],['Target',c.targetX+', '+c.targetZ,c.dimension]]));
      const detail=E('details','company-combat-breakdown');detail.append(E('summary','','Combat, sight & bonus breakdown'),E('pre','',String(c.combatBreakdown||'').replaceAll('|','\n')));card.append(detail);
      const slots=E('div','company-slot-grid');const actual=c.slots||[];
      const plans=doctrinePlans||{};const planNames=Object.keys(plans);
      if(planNames.length){const planPick=selectField('Compare regiment against a saved doctrine',['',...planNames],warPlanName,v=>v||'No comparison');
        planPick.select.onchange=()=>{warPlanName=planPick.select.value;render();};card.append(planPick.root);}
      const plan=plans[c.doctrine]||plans[warPlanName]||null;
      for(let i=0;i<actual.length;i++){
        const held=actual[i]||'';const expected=plan?.[i]?(typeof plan[i]==='string'?plan[i]:plan[i].item):'';const slot=E('div','company-slot'+(plan&&held!==expected?' slot-mismatch':''));
        add(slot,E('small','',String(i+1).padStart(2,'0')),E('span','',held?held.split(':').pop().replace(/^scroll_/,'').replaceAll('_',' '):'Empty slot'));
        if(plan&&held!==expected)slot.title='Planned: '+(expected||'empty')+' · Actual: '+(held||'empty');
        slots.append(slot);
      }card.append(slots);
      const actions=E('div','button-group');if(c.ledgerEquipped){const supply=btn('Resupply · 50 emeralds per replacement',()=>action('patrol',{operation:'resupply',name:c.name},'Reinforce '+c.name+' at 50 emeralds per missing authorized soldier?'),'secondary compact');supply.disabled=!c.canRefit;actions.append(supply);const refit=btn('Refit Regiment',()=>openRegimentWorkshop(c.name),'gold compact');refit.disabled=!c.canRefit;actions.append(refit);if(!c.canRefit)actions.append(E('small','', 'Refit requires a stationary regiment at a friendly holding, out of combat.'));}else actions.append(E('small','','Legacy regiment: retained for world compatibility, but scroll management is retired.'));
      actions.append(btn('Disband',()=>action('patrol',{operation:'disband',name:c.name},'Disband '+c.name+'? Regiment will be disbanded.'),'danger compact'));
      card.append(actions);main.append(card);
    }content.append(main);return;
  }
  if(warSub==='map'){
    const grid=E('div','grid');const left=section('Strategic Plotting Board');left.append(E('p','muted','Named holding markers use actual X/Z positions. Drag to pan, use the mouse wheel or +/− buttons to zoom, and click a holding to choose it. This is a coordinate planner, not rendered Xaero map tiles.'));
    if(!selectedWarHolding||!own.some(e=>key(e)===selectedWarHolding))selectedWarHolding=own[0]?key(own[0]):'';
    left.append(tacticalMap(own,selectedWarHolding,e=>{selectedWarHolding=key(e);render();},companies));
    const right=section('Selected Holding');const h=own.find(e=>key(e)===selectedWarHolding);if(h){right.append(E('h3','subheading',h.name),richStats([['Coordinates',h.x+', '+h.z,'Dimension: '+h.dimension],['Garrison',h.garrison?'Built':'None','Holding inventory remains authoritative']]));right.append(btn('Muster Here',()=>{warSub='muster';render();},'gold full'),btn('Inspect Holding',()=>{selectedHolding=key(h);activeTab='lands';render();},'secondary full'));}else right.append(E('div','empty','No owned holdings found.'));
    right.append(rule(),E('div','notice','New holdings are established from My Kingdom > Establish Holds. Select the site on Xaero World Map, pay the construction cost and wait three economic cycles; the server validates location and ownership.'));
    add(grid,left,right);content.append(grid);return;
  }
  if(warSub==='garrisons'){
    const box=section('Garrison Management',own.length+' holdings');if(!own.length)box.append(E('div','empty','You do not own any eligible garrison holdings.'));
    own.forEach(h=>{const row=E('div','diplomacy-row');const d=E('div');add(d,E('strong','',h.name),E('small','',h.dimension+' · '+h.x+', '+h.z),E('small','',h.garrison?'Garrison established':'Garrison not purchased'));const buttons=E('div','button-group');buttons.append(btn('Open Garrison',()=>action('garrison',coords(h)),'secondary compact'),btn('View Upgrades',()=>{selectedHolding=key(h);activeTab='lands';render();},'compact'));add(row,d,buttons);box.append(row);});content.append(box);
  }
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
  if(!world.canEditFactions){content.append(E('div','empty','Administration requires operator level 2.'));return;}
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
    for(const group of [['Intelligence',['Kingdom info','Kingdom debug','List patrols']],['Economy',['Add 100 emeralds','Remove 100 emeralds','Set growth 30']],['Field Armies',['Deploy patrol','Recall patrol','Destroy patrol','Expand outpost']],['Realm AI',['AI on','AI off','Skirmishes on','Skirmishes off']]]){
      const pane=E('div','operation-group');pane.append(E('h4','',group[0]));const buttons=E('div','button-group');group[1].forEach(cmd=>buttons.append(btn(cmd,()=>sendAdmin('cmd:'+cmd,kingdomPick.select.value,0,'',cmd.includes('Destroy')?'Execute '+cmd+'?':''),'secondary compact')));pane.append(buttons);left.append(pane);
    }
    const target=field('Target claim or player name','Used only by commands requiring a target');right.append(target.root);
    for(const group of [['Claims',['Teleport to claim','End siege','Reset claim cooldown','Reset player cooldown']],['Test & Diagnostics',['Test mode fast','Test mode normal','Test mode off','POI outputs']]]){
      const pane=E('div','operation-group');pane.append(E('h4','',group[0]));const buttons=E('div','button-group');group[1].forEach(cmd=>buttons.append(btn(cmd,()=>sendAdmin('cmd:'+cmd,kingdomPick.select.value,0,target.input.value,cmd==='End siege'?'End the selected siege?':''),'secondary compact')));pane.append(buttons);right.append(pane);
    }add(grid,left,right);content.append(grid);return;
  }
  if(adminSub==='simulation'){
    const grid=E('div','grid');const left=section('Simulation Engine');left.append(E('div','notice','Status: '+(adminData.simulationEnabled?'Enabled':'Paused')));
    left.append(btn(adminData.simulationEnabled?'Pause NPC Simulation':'Resume NPC Simulation',()=>sendAdmin('simulation'),'gold full'));
    left.append(btn('Refresh Snapshot',async()=>{adminData=await request('/api/admin/state');render();},'secondary full'));
    left.append(rule(),E('h3','subheading','Experiment Setup'),E('p','muted','Quickstart creates eight NPC kingdoms through the existing generation command; it is not reversible from this interface.'),btn('Quickstart Eight Kingdoms',()=>sendAdmin('quickstart','',0,'','Generate eight NPC kingdoms in this world?'),'danger full'));
    const right=section('Debugging & Simulation Runs');const cycles=field('Fast-forward economic cycles (1–1,000,000)','30','30');right.append(cycles.root);
    right.append(btn('Run Fast-forward',()=>sendAdmin('debug_sim_start','',0,cycles.input.value,'Start a simulation run?'),'gold full'));
    right.append(btn('Cancel Fast-forward',()=>sendAdmin('debug_sim_cancel'),'secondary'),btn('Status',()=>sendAdmin('debug_sim_status'),'secondary'));
    right.append(rule(),E('h3','subheading','Simulation Recorder'),btn('Start Recording',()=>sendAdmin('debug_record_start'),'secondary'),btn('Stop Recording',()=>sendAdmin('debug_record_stop'),'secondary'),btn('Dump Debug Log',()=>sendAdmin('debug_dump'),'secondary'));
    add(grid,left,right);content.append(grid);return;
  }
}
function changeNum(v){const n=Number(v)||0;return n>0?'+'+n:String(n);}
function linesView(items,placeholder,reversed=false){const box=E('div','admin-lines');const display=reversed?[...items].reverse():items;if(!display.length)return E('div','empty',placeholder);display.slice(0,80).forEach(x=>box.append(E('p','',x)));return box;}
async function renderWorkshop(){
  if(!world.canEditFactions){content.append(E('div','notice','Faction Workshop requires operator permission.'));return;}
  content.append(E('div','notice','NPC FACTION WORKSHOP · Create unique-culture NPC realms, edit their simulation traits, and design actual HYW regiment presets. The Workshop uses its existing server-side draft and recruitment validators. Player regiments are managed under My Kingdom and War Council.'));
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
  const records=E('div','stack tight');
  (chronicleData.entries||[]).forEach(entry=>{
    const card=E('div','chronicle-entry');
    add(card,E('span','label',entry.category+' · Day '+entry.day),E('strong','',entry.title),E('p','',entry.detail),E('small','',entry.source+' · '+entry.heardIn));records.append(card);
  });
  left.append(records.children.length?records:E('div','empty','You have not recorded any discoveries yet.'));
  const right=section('Regional Recognition');
  const regions=E('div','stack tight');
  (chronicleData.renownRegions||[]).forEach(region=>{
    const card=E('div','chronicle-entry');add(card,E('strong','',region.kingdom),E('p','',region.title+' · '+region.tier),E('small','',region.score+' renown · '+region.notoriety+' notoriety'));regions.append(card);
  });
  right.append(regions.children.length?regions:E('div','empty','No regional recognition recorded.'));
  add(grid,left,right);content.append(grid);
}
function selectTab(tab){if(!titles[tab])return;activeTab=tab;render();}
byId('tabs').addEventListener('click',e=>{const button=e.target.closest('button[data-tab]');if(button)selectTab(button.dataset.tab);});
byId('refresh').onclick=()=>refresh();
byId('native').onclick=()=>action('native');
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


/* Ascendancy ledger: display-only until an authenticated Ascendancy server bridge exists.
 * This graph mirrors the 46 VampireGraph nodes in Ascendancy v0.17.1. */
const ascVampireNodes = [["predators_leap","Predator's Leap","predation","ABILITY",""],["mesmerize","Mesmerize","domination","ABILITY",""],["blood_drain","Blood Drain","bloodcraft","ABILITY",""],["monstrous_strength","Monstrous Strength","monstrosity","ABILITY",""],["bloodrush","Bloodrush","monstrosity","ABILITY",""],["night_senses","Night Senses","shadow","PASSIVE",""],["wall_cling","Wall Cling","predation","MODIFIER","predators_leap"],["soft_landing","Soft Landing","predation","TERTIARY","predators_leap,bloodrush"],["target_pounce","Target Pounce","predation","MODIFIER","predators_leap"],["bat_form","Bat Form","predation","ABILITY","wall_cling,night_senses"],["heartbeat_tracking","Heartbeat Tracking","predation","PASSIVE","night_senses,blood_drain"],["patient_hunter","Patient Hunter","predation","TERTIARY","heartbeat_tracking,target_pounce"],["command_thrall","Command Thrall","domination","MODIFIER","mesmerize"],["borrowed_face","Borrowed Face","domination","ABILITY","command_thrall"],["shared_senses","Shared Senses","domination","PASSIVE","command_thrall,night_senses"],["body_possession","Body Possession","domination","ABILITY","borrowed_face,shared_senses"],["lingering_command","Lingering Command","domination","TERTIARY","command_thrall"],["blood_sigils","Blood Sigils","bloodcraft","ABILITY","blood_drain"],["elastic_vein","Elastic Vein","bloodcraft","TERTIARY","blood_drain"],["crimson_threads","Crimson Threads","bloodcraft","MODIFIER","blood_sigils,mesmerize"],["heart_rupture","Heart Rupture","bloodcraft","ABILITY","blood_drain"],["sanguine_puppet","Sanguine Puppet","bloodcraft","MODIFIER","command_thrall,blood_drain"],["measured_grip","Measured Grip","monstrosity","TERTIARY","monstrous_strength"],["impact_mastery","Impact Mastery","monstrosity","TERTIARY","monstrous_strength"],["corner_runner","Corner Runner","monstrosity","TERTIARY","bloodrush"],["controlled_hunger","Controlled Hunger","monstrosity","TERTIARY","bloodrush"],["gentle_hand","Gentle Hand","monstrosity","TERTIARY","monstrous_strength"],["living_shield","Living Shield","monstrosity","ABILITY","monstrous_strength"],["kinetic_pounce","Kinetic Pounce","monstrosity","MODIFIER","predators_leap,bloodrush"],["rending_throw","Rending Throw","monstrosity","MODIFIER","monstrous_strength,blood_drain"],["mist_form","Mist Form","shadow","ABILITY","bat_form,night_senses"],["shadow_anchor","Shadow Anchor","shadow","ABILITY","night_senses,soft_landing"],["uninvited","Uninvited","shadow","ABILITY","shadow_anchor,mist_form"],["silent_predator","Silent Predator","shadow","TERTIARY","shadow_anchor,wall_cling"],["apex_predator","Apex Predator","predation","KEYSTONE","target_pounce,heartbeat_tracking"],["sovereign_circulation","Sovereign Circulation","bloodcraft","KEYSTONE","crimson_threads,sanguine_puppet"],["apex_pursuit","Apex Pursuit","predation","ASCENDANCY","apex_predator,heartbeat_tracking"],["between_heartbeats","Between Heartbeats","predation","ASCENDANCY","apex_pursuit"],["crimson_dominion","Crimson Dominion","bloodcraft","ASCENDANCY","sovereign_circulation,crimson_threads"],["royal_tribute","Royal Tribute","bloodcraft","ASCENDANCY","crimson_dominion"],["dominion_of_will","Dominion of Will","domination","ASCENDANCY","body_possession,command_thrall"],["empty_throne","The Empty Throne","domination","ASCENDANCY","dominion_of_will"],["living_crucible","Living Crucible","bloodcraft","ASCENDANCY","blood_sigils,heart_rupture"],["hemal_construct","Hemal Construct","bloodcraft","ASCENDANCY","living_crucible"],["echoes_of_tomorrow","Echoes of Tomorrow","shadow","ASCENDANCY","heartbeat_tracking,shadow_anchor"],["fatebound","Fatebound","shadow","ASCENDANCY","echoes_of_tomorrow"]];
const ascDisciplines = ['predation','domination','bloodcraft','monstrosity','shadow'];
const ascArchetypes = [
  ['Nightstalker','The Hunt Eternal','predation','apex_pursuit'],
  ['Blood Sovereign','The Crimson Court','bloodcraft','crimson_dominion'],
  ['Dreadlord','The Throne of Will','domination','dominion_of_will'],
  ['Crimson Alchemist','The Living Crucible','bloodcraft','living_crucible'],
  ['Sanguine Oracle','The Veiled Future','shadow','echoes_of_tomorrow']
];
let ascSelected = 'predators_leap', ascPath = 'nightstalker';
let ascView = {x:0,y:0,zoom:1};
function renderAscendancy(){
  document.body.classList.add('ascendancy-active');
  const root=E('div','asc-root');
  const head=E('header','asc-head');
  add(head,E('div','asc-overline','THE BLOOD REMEMBERS'),E('h2','','ASCENDANCY'),E('p','','VAMPIRE · THE SANGUINE PATH'));
  root.append(head);
  const layout=E('div','asc-layout');
  const left=E('aside','asc-portrait');
  add(left,E('div','asc-eyebrow','THE CURSED BLOODLINE'),E('div','asc-portrait-art'),E('h3','','VAMPIRE'),E('p','','A predator bound by blood and darkness.'));
  const warning=E('p','asc-note','Character data is not connected. This page previews the authored Vampire tree; it does not show live unlocks or permit purchases.');
  left.append(warning);
  const center=E('section','asc-wheel-panel');
  const top=E('div','asc-wheel-heading');
  add(top,E('span','','THE SANGUINE CONSTELLATION'),E('span','',ascVampireNodes.length+' AUTHORED NODES'));
  center.append(top);
  const viewport=E('div','asc-viewport');
  const ns='http://www.w3.org/2000/svg';
  const svg=document.createElementNS(ns,'svg');svg.setAttribute('viewBox','0 0 1000 900');svg.setAttribute('class','asc-svg');svg.setAttribute('role','group');svg.setAttribute('aria-label','Vampire skill tree, pan and zoom to explore');
  const layer=document.createElementNS(ns,'g');
  const mk=(tag,attrs,parent=layer)=>{const e=document.createElementNS(ns,tag);Object.entries(attrs).forEach(([k,v])=>e.setAttribute(k,String(v)));parent.append(e);return e;};
  const coords=new Map();
  ascDisciplines.forEach((disc,sector)=>{
    const arr=ascVampireNodes.filter(n=>n[2]===disc&&n[3]!=='ASCENDANCY');
    arr.forEach((n,i)=>{
      const ring=1+Math.floor(i/5), slot=i%5;
      const angle=-Math.PI/2+sector*Math.PI*2/5+(slot-2)*.17;
      const radius=100+ring*86;
      coords.set(n[0],[500+Math.cos(angle)*radius,450+Math.sin(angle)*radius]);
    });
  });
  ascVampireNodes.filter(n=>n[3]==='ASCENDANCY').forEach((n,i)=>{
    const sector=ascDisciplines.indexOf(n[2]);
    const angle=-Math.PI/2+sector*Math.PI*2/5+(i%2?0.12:-0.12);
    const radius=350+(i%2)*35;
    coords.set(n[0],[500+Math.cos(angle)*radius,450+Math.sin(angle)*radius]);
  });
  for(let r=100;r<=400;r+=75)mk('circle',{cx:500,cy:450,r,class:'asc-ring'});
  for(let i=0;i<20;i++){const a=i*Math.PI/10;mk('line',{x1:500,y1:450,x2:500+410*Math.cos(a),y2:450+410*Math.sin(a),class:'asc-ray'});}
  const edges=mk('g',{'class':'asc-edges'});
  ascVampireNodes.forEach(n=>{
    const to=coords.get(n[0]);if(!to)return;
    n[4].split(',').filter(Boolean).forEach(p=>{const from=coords.get(p);if(from)mk('path',{d:'M'+from[0]+' '+from[1]+' Q500 450 '+to[0]+' '+to[1],class:'asc-edge'},edges);});
  });
  mk('circle',{cx:500,cy:450,r:36,class:'asc-core'});
  mk('text',{x:500,y:460,'text-anchor':'middle',class:'asc-core-letter'},layer).textContent='V';
  ascVampireNodes.forEach(n=>{
    const p=coords.get(n[0]);if(!p)return;
    const g=mk('g',{class:'asc-node asc-'+n[2]+(n[3]==='KEYSTONE'?' asc-keystone':'')+(n[3]==='ASCENDANCY'?' asc-major':'')});
    g.setAttribute('tabindex','0');g.setAttribute('role','button');g.setAttribute('aria-label',n[1]);
    mk('circle',{cx:p[0],cy:p[1],r:n[3]==='ASCENDANCY'?22:n[3]==='KEYSTONE'?19:n[3]==='TERTIARY'?10:15},g);
    mk('text',{x:p[0],y:p[1]+4,'text-anchor':'middle'},g).textContent=n[1].split(' ').map(w=>w[0]).join('').slice(0,2).toUpperCase();
    g.addEventListener('click',()=>{ascSelected=n[0];updateInspector();});
    g.addEventListener('keydown',e=>{if(e.key==='Enter'||e.key===' '){e.preventDefault();ascSelected=n[0];updateInspector();}});
  });
  svg.append(layer);viewport.append(svg);center.append(viewport);
  const controls=E('div','asc-controls');
  const updateView=()=>{layer.setAttribute('transform','translate('+ascView.x+' '+ascView.y+') translate(500 450) scale('+ascView.zoom+') translate(-500 -450)');};
  controls.append(btn('−',()=>{ascView.zoom=Math.max(.6,ascView.zoom/1.18);updateView();},'secondary compact'),
    btn('Recenter',()=>{ascView={x:0,y:0,zoom:1};updateView();},'secondary compact'),
    btn('+',()=>{ascView.zoom=Math.min(3,ascView.zoom*1.18);updateView();},'secondary compact'));
  center.append(controls);updateView();
  viewport.addEventListener('wheel',e=>{e.preventDefault();ascView.zoom=Math.max(.6,Math.min(3,ascView.zoom*(e.deltaY>0?.9:1.1)));updateView();},{passive:false});
  let drag=null;
  viewport.addEventListener('pointerdown',e=>{if(e.target.closest('.asc-node'))return;drag={x:e.clientX,y:e.clientY};viewport.setPointerCapture(e.pointerId);});
  viewport.addEventListener('pointermove',e=>{if(!drag)return;const rect=viewport.getBoundingClientRect();ascView.x+=(e.clientX-drag.x)*1000/rect.width;ascView.y+=(e.clientY-drag.y)*900/rect.height;drag={x:e.clientX,y:e.clientY};updateView();});
  viewport.addEventListener('pointerup',()=>{drag=null;});viewport.addEventListener('pointercancel',()=>{drag=null;});
  const right=E('aside','asc-inspector');
  add(right,E('div','asc-eyebrow','THE FIVE ASCENDANCIES'));
  const cards=E('div','asc-paths');
  ascArchetypes.forEach(([id,title,disc])=>{
    const card=E('button','asc-path asc-path-'+disc+(ascPath===id?' active':''));card.type='button';
    add(card,E('span','asc-path-title',id.replaceAll('_',' ').toUpperCase()),E('small','',title));
    card.addEventListener('click',()=>{ascPath=id;renderAscendancy();});
    cards.append(card);
  });
  right.append(cards);
  const inspect=E('div','asc-detail');
  right.append(inspect);
  function updateInspector(){
    inspect.replaceChildren();
    const n=ascVampireNodes.find(x=>x[0]===ascSelected)||ascVampireNodes[0];
    add(inspect,E('div','asc-eyebrow','INSPECTED SKILL'),E('div','asc-detail-icon',n[1].split(' ').map(w=>w[0]).join('').slice(0,2)),E('h3','',n[1]),
      E('p','',n[3].replaceAll('_',' ')+' · '+n[2].toUpperCase()),
      E('p','asc-note',n[4]?'Connections: '+n[4].split(',').map(x=>ascVampireNodes.find(n=>n[0]===x)?.[1]||x).join(', '):'Starting skill · no prerequisite connections'),
      E('p','asc-unavailable','Preview only — server progression integration pending.'));
  }
  updateInspector();
  add(layout,left,center,right);root.append(layout);
  content.append(root);
}
