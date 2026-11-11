'use strict';
// Independent Banner Claims editor. The secret is held only in memory, never placed in a request URL.
const token=window.location.hash.slice(1);
const doctrineMode=new URLSearchParams(location.search).get('doctrine')==='1';
const outfitMode=doctrineMode&&new URLSearchParams(location.search).get('outfit')==='1';
let doctrineClipboard=null, doctrineRosterScrollTop=0;
let doctrineSelected='', doctrineCompany=null, doctrineRefit=new URLSearchParams(location.search).get('refit')||'';
if(new URLSearchParams(location.search).get('embedded')==='1')document.body.classList.add('embedded');
if(token)history.replaceState(null,'',location.pathname);
let state=null, current='',tab='studio',selectedCompany='',selectedTemplate='MILITIA';
const $=id=>document.getElementById(id);
const E=(name,text,attrs={})=>{const e=document.createElement(name);if(text!==undefined&&text!==null)e.textContent=text;for(const [k,v] of Object.entries(attrs)){if(k==='className')e.className=v;else e.setAttribute(k,v);}return e;};
function notice(message,bad=false){const el=$('status');el.textContent=message;el.classList.toggle('error',bad);}
async function api(path,payload){const options={headers:{'X-BC-Token':token}};if(payload){options.method='POST';options.headers['Content-Type']='application/json';options.body=JSON.stringify(payload);}
 const response=await fetch(path,options);let body;try{body=await response.json();}catch{throw Error('Invalid server response');}if(!response.ok)throw Error(body.error||`HTTP ${response.status}`);return body;}
async function load(preferred=current){try{state=await api('/api/state');if(doctrineMode){render();return;}if(!state.kingdoms.some(k=>k.name===preferred))preferred=state.kingdoms[0]?.name||'';current=preferred;
 updateKingdomPicker();render();}
 catch(e){notice(e.message,true);}}
function updateKingdomPicker(){
 if(!state||doctrineMode)return;
 const choice=$('kingdom'),query=$('kingdom-filter').value.trim().toLowerCase();
 const matches=state.kingdoms.filter(k=>[k.name,k.culture.replaceAll('_',' ')].join(' ').toLowerCase().includes(query));
 const options=matches.map(k=>E('option',`${k.name} (${k.culture.replaceAll('_',' ')})`,{value:k.name}));
 if(!matches.some(k=>k.name===current))options.unshift(E('option',current?current+' (current)':'Select a kingdom',{value:current}));
 choice.replaceChildren(...options);
 choice.value=current;
 $('worldInfo').textContent=query?`${matches.length} of ${state.kingdoms.length} kingdoms match`:`${state.kingdoms.length} / ${state.cultures.length} cultures assigned · ${state.unitItems.length} recruitment items`;
}
$('kingdom-filter').addEventListener('input',updateKingdomPicker);
const currentKingdom=()=>state?.kingdoms.find(k=>k.name===current);
function field(label,element,note){const wrap=E('label',label);wrap.append(element);if(note)wrap.append(E('span',note,{className:'hint'}));return wrap;}
function select(items,selected,show=x=>x,disabled=false){const s=E('select');for(const item of items){const value=typeof item==='string'?item:item.id;const text=show(item);s.append(E('option',text,{value}));}s.value=selected;if(disabled)s.disabled=true;return s;}
function formProfile(pool,selected){const box=E('div');const chosen=()=>pool.find(x=>x.id===box.querySelector('select')?.value);
 const s=select(pool,selected,x=>x.name);const help=E('p','',{className:'hint'});s.addEventListener('change',()=>{const item=chosen();help.replaceChildren(E('span',item?.description||''),E('span',item?.rules||'',{className:'rules'}));});box.append(s,help);s.dispatchEvent(new Event('change'));return {box,select:s};}
function render(){const root=$('view');root.replaceChildren();if(!state)return;
 if(doctrineMode)return renderPlayerDoctrine(root);
 document.querySelectorAll('.tab').forEach(t=>{const active=t.dataset.tab===tab;t.classList.toggle('active',active);t.setAttribute('aria-pressed',String(active));});
 if(tab==='studio')return renderStudio(root);
 if(tab==='create')return renderCreate(root);
 const k=currentKingdom();if(!k){root.append(E('div','No kingdoms exist in this world. Use Create kingdom to add one.',{className:'empty'}));return;}
 if(tab==='identity')renderIdentity(root,k);if(tab==='companies')renderCompanies(root,k);if(tab==='templates')renderTemplates(root,k);
}
function renderIdentity(root,k){const panel=E('section',null,{className:'panel'});panel.append(E('h2',k.name+' · identity'),E('p','These are the actual simulation modifiers and AI preferences already coded into Banner Claims.'));
 const facts=E('div',null,{className:'facts'});[`${k.culture.replaceAll('_',' ')} culture (locked)`,`${k.holdings} holdings`,`${k.regiments.length} field regiments`,`${k.treasury} emeralds`,`AI ${k.ai?'enabled':'disabled'}`].forEach(x=>facts.append(E('span',x,{className:'fact'})));panel.append(facts);
 const grid=E('div',null,{className:'grid'});const p=formProfile(state.primary,k.primaryType),s=formProfile(state.secondary,k.secondaryType),ai=formProfile(state.personalities,k.personality);
 grid.append(field('Primary kingdom type',p.box),field('Secondary kingdom type',s.box),field('Decision-making personality',ai.box));panel.append(grid);
 const foot=E('div',null,{className:'foot'}),btn=E('button','Save kingdom identity');btn.onclick=()=>save('/api/kingdom/update',{name:k.name,primaryType:p.select.value,secondaryType:s.select.value,personality:ai.select.value});foot.append(btn);panel.append(foot);root.append(panel);
}
function unitChoices(selected,disabled=false){const options=state.unitItems;const found=options.includes(selected);const all=found?options:selected? [selected,...options]:options;
 const s=select(all,selected,x=>x.split(':').pop().replace(/^scroll_/,'').replaceAll('_',' '),disabled);s.title=selected;return s;}
function renderRoster(container,roster){const grid=E('div',null,{className:'unitgrid'});const inputs=[];
 for(let i=0;i<roster.length;i++){const unit=roster[i]||'';const slot=E('div',null,{className:'unit'});slot.append(E('span',String(i+1).padStart(2,'0')));
 if(!unit){const dead=E('input');dead.value='Fallen — cannot replace here';dead.disabled=true;slot.append(dead);inputs.push(null);}else{const select=unitChoices(unit);slot.append(select);inputs.push(select);}grid.append(slot);}
 container.append(grid);return()=>inputs.map((input,i)=>input?input.value:'');}
function renderCompanies(root,k){const panel=E('section',null,{className:'panel'});panel.append(E('h2','Existing field regiments'),E('p','Choose a regiment, its Banner Claims composition, and the physical Hundred Years War recruitment item used for each surviving soldier.'));
 if(!k.companies.length){panel.append(E('div','No active field regiments yet. Customize recruitment presets for future ones.',{className:'empty'}));root.append(panel);return;}
 if(!k.companies.some(c=>c.id===selectedCompany))selectedCompany=k.companies[0].id;
 const companySelector=select(k.companies,selectedCompany,c=>`${c.id} · ${c.composition} · ${c.strength} soldiers${c.deployed?' · deployed':''}`);companySelector.addEventListener('change',()=>{selectedCompany=companySelector.value;render();});panel.append(field('Regiment',companySelector));
 const c=k.companies.find(x=>x.id===selectedCompany);panel.append(E('p',`Current order: ${c.order} · ${c.deployed?'Physically deployed':'Virtual / editable'}${c.designName?' · Blueprint: '+c.designName:''}`,{className:'hint'}));
 if(c.unitSettings?.length)panel.append(E('p','This regiment has custom physical unit settings. Saving a replacement roster from the legacy regiment editor will clear those settings; edit the originating design in Blueprint studio for future recruitment.',{className:'warn'}));
 if(c.deployed){panel.append(E('div','This regiment is currently spawned in the world. Move away to virtualize it before changing its roster.',{className:'warn'}));root.append(panel);return;}
 if(!c.roster.length||c.roster.length>50){panel.append(E('div','This regiment does not have a valid roster. Editor will not modify it.',{className:'warn'}));root.append(panel);return;}
 const composition=select(state.compositions,c.composition,x=>x);panel.append(field('Banner Claims regiment composition',composition));panel.append(E('h3','Living unit slots'));
 const readRoster=renderRoster(panel,c.roster);panel.append(E('p','Empty slots are casualties and stay empty. This editor does not heal or recruit soldiers.',{className:'hint'}));
 const btn=E('button','Save regiment');btn.onclick=()=>save('/api/company/update',{kingdom:k.name,id:c.id,composition:composition.value,roster:readRoster()});panel.append(btn);root.append(panel);
}
function renderTemplates(root,k){const panel=E('section',null,{className:'panel'});panel.append(E('h2','Future regiment recruitment'),E('p','Define the 50 real HYW unit items used when Banner Claims generates a new regiment of this composition. Recruitment and upkeep charge for 50 soldiers. Named regiment designs from Blueprint studio take priority over these legacy presets.'));
 const category=select(state.compositions,selectedTemplate,x=>x);category.onchange=()=>{selectedTemplate=category.value;render();};panel.append(field('Regiment composition preset',category));
 const existing=k.companyTemplates[selectedTemplate];const fallback=k.companies.find(c=>c.composition===selectedTemplate&&c.roster.length===10&&c.roster.every(Boolean));
 const defaultItem=state.unitItems.find(x=>x.includes('scroll_warrior'))||state.unitItems[0];
 if(!defaultItem){panel.append(E('div','No compatible Hundred Years War recruitment items detected. Install Hundred Years War first.',{className:'warn'}));root.append(panel);return;}
 const baseRoster=existing||fallback?.roster||Array(50).fill(defaultItem);
 const roster=Array.from({length:50},(_,i)=>baseRoster[i%baseRoster.length]);
 if(existing)panel.append(E('p','Custom preset currently active',{className:'fact'}));else panel.append(E('p','No saved preset: the original Banner Claims automatic roster generator is currently active.',{className:'hint'}));
 // A casualty is not valid for a recruitment template; fill it with a real HYW item.
 const readRoster=renderRoster(panel,roster.map(x=>x||defaultItem));
 const foot=E('div',null,{className:'foot'}),saveBtn=E('button','Save recruitment preset'),resetBtn=E('button','Use original generator',{className:'secondary'});
 saveBtn.onclick=()=>save('/api/template/update',{kingdom:k.name,composition:selectedTemplate,roster:readRoster()});
 resetBtn.onclick=()=>save('/api/template/reset',{kingdom:k.name,composition:selectedTemplate});foot.append(saveBtn,resetBtn);panel.append(foot);
 panel.append(E('p','Preset changes only affect newly raised regiments. Existing regiment rosters are edited separately under Field regiments.',{className:'hint'}));root.append(panel);
}
function renderCreate(root){const panel=E('section',null,{className:'panel'});panel.append(E('h2','Create an NPC kingdom'),E('p','Creates a kingdom in the existing Banner Claims save system with a unique culture and the chosen types. No land or troops appear automatically.'));
 const used=new Set(state.kingdoms.map(k=>k.culture)),remaining=state.cultures.filter(c=>!used.has(c));
 if(!remaining.length){panel.append(E('div','All eight unique cultures are already assigned. The current simulation does not support a ninth kingdom culture.',{className:'warn'}));root.append(panel);return;}
 const name=E('input');name.placeholder='New kingdom name';name.maxLength=40;panel.append(field('Kingdom name',name));
 const culture=select(remaining,remaining[0],x=>x.replaceAll('_',' '));panel.append(field('Unique visual culture',culture,'Culture is immutable after creation because the simulation assigns each culture to one kingdom.'));
 const grid=E('div',null,{className:'grid'}),primary=formProfile(state.primary,state.primary[0].id),secondary=formProfile(state.secondary,state.secondary[0].id),personality=formProfile(state.personalities,state.personalities[0].id);
 grid.append(field('Primary type',primary.box),field('Secondary type',secondary.box),field('AI personality',personality.box));panel.append(grid);
 const btn=E('button','Create kingdom');btn.onclick=()=>save('/api/kingdom/create',{name:name.value,culture:culture.value,primaryType:primary.select.value,secondaryType:secondary.select.value,personality:personality.select.value},name.value.trim());panel.append(btn);root.append(panel);
}
async function save(path,data,preferred=current){try{const result=await api(path,data);notice(result.message);await load(preferred);}catch(e){notice(e.message,true);}}

// ============= Pre-spawn blueprint workshop =============
// All edits here are to a working copy, not field companies or world entities.
const clone=x=>JSON.parse(JSON.stringify(x));
const studio={mode:'new',key:'',work:null,companyIndex:0,slotIndex:0,newComposition:'INFANTRY',dirty:false};
function supportedUnit(id){
 if(state.unitItems.includes(id))return id;
 const candidate=state.unitItems.find(x=>x.includes('scroll_warrior'))||state.unitItems[0]||'';
 return candidate;
}
function emptyUnit(item){return {item,mainHand:'',offHand:'',head:'',chest:'',legs:'',feet:'',buff:'NONE',health:0,damage:0,armor:0,speed:0};}
function defaultCompany(category,index=1){
 const roster=state.defaultRosters[category]||[];
 return {name:`${category.charAt(0)+category.slice(1).toLowerCase()} Regiment ${index}`,composition:category,
   units:Array.from({length:50},(_,i)=>emptyUnit(supportedUnit(roster[i%Math.max(1,roster.length)]||'')))};
}
function newDraft(){
 const used=new Set(state.kingdoms.map(k=>k.culture));
 return {name:'',culture:state.cultures.find(c=>!used.has(c))||state.cultures[0]||'',
 primaryType:state.primary[0]?.id||'',secondaryType:state.secondary[0]?.id||'',
 personality:state.personalities[0]?.id||'',companies:[]};
}
function activateStudio(mode,key=''){
 studio.mode=mode;studio.key=key;studio.companyIndex=0;studio.slotIndex=0;studio.dirty=false;
 if(mode==='draft')studio.work=clone(state.drafts[key]);
 else if(mode==='kingdom'){
  const k=state.kingdoms.find(x=>x.name.toLowerCase()===key);
  studio.work={name:k.name,culture:k.culture,primaryType:k.primaryType,secondaryType:k.secondaryType,
     personality:k.personality,companies:clone(k.companyDesigns||[])};
 }else studio.work=newDraft();
 render();
}
function ensureStudio(){if(!studio.work)studio.work=newDraft();}
function markStudio(){studio.dirty=true;}
function formText(title,value,change,limit=50){
 const x=E('input');x.value=value||'';x.maxLength=limit;
 x.addEventListener('input',()=>{change(x.value);markStudio();});
 return field(title,x);
}
function formChoice(title,values,value,change,label=x=>x){
 const x=select(values,value,label);x.addEventListener('change',()=>{change(x.value);markStudio();});return field(title,x);
}
function studioSaveButton(label,click,secondary=false){
 const b=E('button',label,secondary?{className:'secondary'}:{});b.onclick=click;return b;
}
async function studioRequest(path,data,action){
 try{const r=await api(path,data);notice(r.message);await load();if(action)action();else render();}
 catch(e){notice(e.message,true);}
}
function workingData(){const x=clone(studio.work);x.companies=x.companies||[];return x;}
function renderStudio(root){
 ensureStudio();const w=studio.work;
 const overview=E('section',null,{className:'panel'});
 overview.append(E('h2','Kingdom blueprint studio'),E('p','Design your kingdom before it exists in the world. Drafting never spawns troops or creates holdings. Regiment designs are used by the existing recruitment system, not granted for free.'));
 const chooser=E('select');chooser.append(E('option','+ New kingdom blueprint',{value:'new'}));
 for(const [key,d] of Object.entries(state.drafts||{}))chooser.append(E('option','Draft · '+d.name,{value:'draft:'+key}));
 for(const k of state.kingdoms)chooser.append(E('option','Active kingdom · '+k.name,{value:'kingdom:'+k.name.toLowerCase()}));
 chooser.value=studio.mode==='new'?'new':studio.mode+':'+studio.key;
 chooser.addEventListener('change',()=>{if(studio.dirty&&!confirm('Discard unsaved blueprint edits?')){chooser.value=studio.mode==='new'?'new':studio.mode+':'+studio.key;return;}const [mode,...rest]=chooser.value.split(':');activateStudio(mode,rest.join(':'));});
 overview.append(field('Select a new draft, saved draft or an existing kingdom',chooser));
 const steps=E('div',null,{className:'facts'});['1. Identity','2. Regiment composition','3. Customize each unit','4. Save presets','5. Save / finalize'].forEach(t=>steps.append(E('span',t,{className:'fact'})));overview.append(steps);
 if(studio.dirty)overview.append(E('p','Unsaved changes in this editor. Save the draft or active kingdom designs to keep them.',{className:'warn'}));
 const identity=E('div',null,{className:'grid'});
 if(studio.mode!=='kingdom'){
  identity.append(formText('Kingdom name',w.name,v=>w.name=v,40));
  const used=new Set(state.kingdoms.map(k=>k.culture));
  identity.append(formChoice('Visual culture',state.cultures.filter(c=>!used.has(c)||c===w.culture),w.culture,v=>w.culture=v,x=>x.replaceAll('_',' ')));
 }else identity.append(E('p',w.name+' · '+w.culture.replaceAll('_',' ')+' (identity unchanged in this section)',{className:'hint'}));
 if(studio.mode!=='kingdom'){
  identity.append(formChoice('Primary type',state.primary,w.primaryType,v=>w.primaryType=v,x=>x.name));
  identity.append(formChoice('Secondary type',state.secondary,w.secondaryType,v=>w.secondaryType=v,x=>x.name));
  identity.append(formChoice('Personality',state.personalities,w.personality,v=>w.personality=v,x=>x.name));
 }else identity.append(E('p','Use Kingdom identity to edit an active kingdom’s types and personality.',{className:'hint'}));
 overview.append(identity);root.append(overview);
 const companies=E('section',null,{className:'panel'});
 companies.append(E('h2','Regiment designs'),E('p','Each new regiment starts with a 50-soldier composition based on the original Banner Claims generator at the basic recruitment tier. You can redesign any of its soldiers before saving.'));
 const addTools=E('div',null,{className:'foot'}),composition=select(state.compositions,studio.newComposition,x=>x);
 composition.onchange=()=>studio.newComposition=composition.value;
 const addButton=studioSaveButton('+ Create regiment',()=>{if(w.companies.length>=32){notice('Maximum 32 regiment designs',true);return;}
  w.companies.push(defaultCompany(composition.value,w.companies.length+1));studio.companyIndex=w.companies.length-1;studio.slotIndex=0;markStudio();render();});
 addTools.append(composition,addButton);companies.append(addTools);
 const presetNames=Object.keys(state.companyPresets||{});
 if(presetNames.length){const addPreset=E('div',null,{className:'foot'}),presetSelect=select(presetNames,presetNames[0],x=>x);
  addPreset.append(presetSelect,studioSaveButton('Add from saved regiment preset',()=>{
    if(w.companies.length>=32){notice('Regiment design limit reached',true);return;}
    const copy=clone(state.companyPresets[presetSelect.value]);copy.name+=' '+(w.companies.length+1);
    w.companies.push(copy);studio.companyIndex=w.companies.length-1;studio.slotIndex=0;markStudio();render();},true));companies.append(addPreset);}
 if(!state.unitItems.length)companies.append(E('div','No HYW unit items detected. Install Hundred Years War before editing rosters.',{className:'warn'}));
 if(!w.companies.length)companies.append(E('p','No regiments designed yet. Select a composition and click Create regiment.',{className:'empty'}));
 const menu=E('div',null,{className:'design-list'});
 w.companies.forEach((c,i)=>{const b=studioSaveButton(`${c.name} · ${c.composition}`,()=>{studio.companyIndex=i;studio.slotIndex=0;render();},i!==studio.companyIndex);
  if(i===studio.companyIndex)b.classList.add('selected');menu.append(b);});companies.append(menu);
 if(w.companies.length){studio.companyIndex=Math.min(studio.companyIndex,w.companies.length-1);renderCompanyDesigner(companies,w,w.companies[studio.companyIndex]);}
 root.append(companies);
 const actions=E('section',null,{className:'panel'});actions.append(E('h2','Save or finalize'));
 const footer=E('div',null,{className:'foot'});
 if(studio.mode==='kingdom'){
  actions.append(E('p','These designs are used by future recruited regiments. Existing regiments are not re-equipped or regenerated.'));
  footer.append(studioSaveButton('Save designs to active kingdom',()=>studioRequest('/api/kingdom/designs',{name:w.name,companies:w.companies},()=>{studio.dirty=false;activateStudio('kingdom',studio.key);})));}
 else{
  actions.append(E('p','Save your unspawned kingdom draft. Finalize it only when all regiments and unit types are ready. Finalizing registers its identity and regiment designs but does not grant free territory or soldiers.'));
  footer.append(studioSaveButton('Save kingdom draft',()=>studioRequest('/api/draft/save',workingData(),()=>{studio.dirty=false;activateStudio('draft',w.name.toLowerCase());})));
  footer.append(studioSaveButton('Finalize kingdom',async()=>{
    if(!confirm('Finalize this kingdom in the existing world save? It will have no holdings or troops until normal game actions create them.'))return;
    try{await api('/api/draft/save',workingData());const result=await api('/api/draft/finalize',{name:w.name});notice(result.message);await load(w.name);activateStudio('kingdom',w.name.toLowerCase());}
    catch(e){notice(e.message,true);}},true));
  if(studio.mode==='draft')footer.append(studioSaveButton('Delete saved draft',async()=>{
    if(!confirm('Delete this draft? This does not remove any active kingdom.'))return;
    await studioRequest('/api/draft/delete',{name:w.name},()=>activateStudio('new'));},true));
 }
 actions.append(footer);root.append(actions);
}
function renderCompanyDesigner(panel,w,company){
 const detail=E('div',null,{className:'design-detail'});
 detail.append(E('h3','Selected regiment design'));
 const header=E('div',null,{className:'grid'});
 header.append(formText('Regiment name',company.name,v=>company.name=v,50));
 const comp=select(state.compositions,company.composition,x=>x);
 comp.onchange=()=>{if(comp.value===company.composition)return;
   if(!confirm('Use the original '+comp.value+' roster defaults? This resets all customized unit slots in this regiment.')){comp.value=company.composition;return;}
   const replacement=defaultCompany(comp.value);company.composition=comp.value;company.units=replacement.units;studio.slotIndex=0;markStudio();render();};
 header.append(field('Regiment composition (changing resets to matching defaults)',comp));detail.append(header);
 const actions=E('div',null,{className:'foot'});
 actions.append(studioSaveButton('Duplicate regiment',()=>{
  if(w.companies.length>=32){notice('Maximum 32 designs',true);return;}
  const duplicated=clone(company);duplicated.name+=' Copy';w.companies.push(duplicated);studio.companyIndex=w.companies.length-1;markStudio();render();},true));
 actions.append(studioSaveButton('Remove regiment',()=>{
  if(!confirm('Remove this unsaved regiment design?'))return;
  w.companies.splice(studio.companyIndex,1);studio.companyIndex=Math.max(0,studio.companyIndex-1);markStudio();render();},true));
 const presetName=E('input');presetName.placeholder='Preset name, e.g. Royal Guard';presetName.maxLength=40;
 actions.append(presetName,studioSaveButton('Save regiment preset for other kingdoms',()=>{
  studioRequest('/api/preset/save',{kind:'company',name:presetName.value,value:company});}));
 detail.append(actions);
 detail.append(E('h3','Regiment roster · 50 real unit slots'));
 const rosterGrid=E('div',null,{className:'roster-grid'});
 company.units.forEach((unit,i)=>{
  const b=E('button',null,{className:'roster-card'+(studio.slotIndex===i?' selected':'')});
  b.append(E('strong',`Unit ${String(i+1).padStart(2,'0')}`),E('span',unit.item?.split(':').pop().replace(/^scroll_/,'').replaceAll('_',' ')||'Unknown'),
   E('small',`${unit.buff==='NONE'?'No buff':unit.buff.replaceAll('_',' ')} · HP +${unit.health} · DMG +${unit.damage}`));
  b.onclick=()=>{studio.slotIndex=i;render();};rosterGrid.append(b);
 });detail.append(rosterGrid);
 studio.slotIndex=Math.min(studio.slotIndex,company.units.length-1);
 renderUnitDesigner(detail,company,studio.slotIndex);
 panel.append(detail);
}
function renderUnitDesigner(parent,company,slot){
 const u=company.units[slot];
 const heading=E('div',null,{className:'unit-header'});
 heading.append(E('h3',`Unit customizer · slot ${slot+1}`),E('p','Select a Hundred Years War troop or vanilla mob. Vanilla mobs retain their own appearance, attacks, and abilities. Mixed regiments mirror HYW squad move, hold, patrol, follow and attack orders. For direct mob commands, use a Hundred Years War command staff: click a recruited mob to select its regiment, then click the ground to move (sneak-click to hold) or a target to attack/follow. Pure-mob regiments also obey War Council routes. HYW F4 cannot directly select vanilla entities.'));
 parent.append(heading);
 const fields=E('div',null,{className:'grid unit-fields'});
 const troop=select(state.unitItems,u.item,x=>x.split(':').pop().replace(/^scroll_/,'').replaceAll('_',' '));
 troop.onchange=()=>{u.item=troop.value;if(/hundred_years_war:(?!scroll_)/.test(u.item)){
  Object.assign(u,{mainHand:'',offHand:'',head:'',chest:'',legs:'',feet:'',health:0,damage:0,armor:0,speed:0,buff:'NONE'});
 }markStudio();render();};
 fields.append(field('Unit type / vanilla mob species',troop));
 const siege=state.unitItems.includes(u.item)&&!u.item.split(':')[1].startsWith('scroll_');
 for(const [key,label] of [['mainHand','Mainhand weapon'],['offHand','Offhand'],['head','Helmet'],['chest','Chest armor'],['legs','Leg armor'],['feet','Boots']]){
  const options=state.equipment[key];
  fields.append(formChoice(label,options,u[key]||'',v=>u[key]=v,x=>x?x.split(':').pop().replaceAll('_',' '):'Keep unit default'));
 }
 fields.append(formChoice('Active buff (physical units only)',state.equipment.buffs,u.buff||'NONE',v=>u.buff=v,x=>x.replaceAll('_',' ')));
 for(const [key,label,max] of [['health','Extra maximum health',10],['damage','Extra attack damage',3],['armor','Extra armor points',4],['speed','Extra movement speed (%)',20]]){
  const options=Array.from({length:max+1},(_,i)=>String(i));
  fields.append(formChoice(label,options,String(u[key]||0),v=>u[key]=Number(v)));
 }
 if(siege){
  fields.classList.add('is-siege');
  const warn=E('div','Siege engines cannot receive equipment, stats or potion buffs. Clear customization if you switch to an engine.',{className:'warn'});
  parent.append(warn);
 }
 const layout=E('div',null,{className:'unit-designer-layout'});
 const previewHost=E('div',null,{className:'preview-panel'});
 const preview=createUnitPreview(previewHost,u);
 fields.addEventListener('change',()=>preview.render());
 layout.append(previewHost,fields);
 parent.append(layout);
 const actions=E('div',null,{className:'foot'}),presetName=E('input');presetName.placeholder='Unit preset name (e.g. Veteran Crossbowman)';presetName.maxLength=40;
 if(!doctrineMode)actions.append(presetName,studioSaveButton('Save unit as reusable preset',()=>studioRequest('/api/preset/save',{kind:'unit',name:presetName.value,value:u})));
 const names=Object.keys(state.unitPresets||{});
 if(names.length){const saved=select(names,names[0],x=>x);
  actions.append(saved,studioSaveButton('Apply unit preset',()=>{company.units[slot]=clone(state.unitPresets[saved.value]);markStudio();render();},true));}
 actions.append(studioSaveButton('Copy this customization to matching troop types',()=>{
  let count=0;for(let i=0;i<company.units.length;i++)if(i!==slot&&company.units[i].item===u.item){company.units[i]=clone(u);count++;}
  markStudio();render();notice(`Applied unit customization to ${count} matching slots`);},true));
 parent.append(actions);
}

// Native geometry viewer: the Minecraft client captures the selected entity renderer's
// triangles, UVs, textures and equipment. WebGL only rotates that actual geometry.
// No browser-generated humanoid and no screenshot polling while dragging.
let nativePreviewYaw=-0.35,nativePreviewPitch=0.1,nativePreviewZoom=1;
function createUnitPreview(host,unit){
 const heading=E('h3','Actual Minecraft entity viewer');
 const hint=E('p','Drag to rotate the actual model · Scroll to zoom · Changing gear recaptures the equipped entity.',{className:'hint'});
 const stage=E('div',null,{className:'preview-stage native-stage'});
 const canvas=E('canvas',null,{className:'native-mesh-canvas',width:'600',height:'680'});
 const overlay=E('div','Capturing entity geometry from Minecraft…',{className:'native-preview-message'});
 stage.append(canvas,overlay);
 const caption=E('p','',{className:'hint native-preview-caption'});
 const choose=select(['',...(state.previewEntityTypes||[])],'',x=>x?x.replaceAll('_',' '):'Automatic · same unit as your HYW troop');
 const reset=E('button','Reset rotation and zoom',{className:'secondary',type:'button'});
 host.append(heading,hint,stage,caption,field('Inspect another entity (visual preview only)',choose,'This does not alter the company roster.'),reset);
 const gl=canvas.getContext('webgl',{alpha:false,antialias:true,preserveDrawingBuffer:false});
 if(!gl){overlay.textContent='WebGL is unavailable in this browser. Enable hardware acceleration to use the actual-entity viewer.';return {render:()=>{}};}
 let model=null,resources=[],revision=0,pending=false,repeat=false,entityOverride='',timer=null;
 const resolvedEntity=()=>entityOverride||(state.unitEntityTypes||{})[unit.item]||'';
 function compileShader(kind,source){
  const shader=gl.createShader(kind);gl.shaderSource(shader,source);gl.compileShader(shader);
  if(!gl.getShaderParameter(shader,gl.COMPILE_STATUS))throw Error(gl.getShaderInfoLog(shader)||'Shader compilation failed');
  return shader;
 }
 let program;
 try{
  const vert=compileShader(gl.VERTEX_SHADER,`attribute vec3 aPosition;
   attribute vec2 aUv; attribute vec4 aColor;
   uniform vec3 uCenter; uniform float uScale,uYaw,uPitch,uZoom,uAspect;
   varying vec2 vUv; varying vec4 vColor;
   void main(){
     vec3 p=(aPosition-uCenter)*uScale;
     float c=cos(uYaw),s=sin(uYaw);
     p=vec3(c*p.x+s*p.z,p.y,-s*p.x+c*p.z);
     c=cos(uPitch);s=sin(uPitch);
     p=vec3(p.x,c*p.y-s*p.z,s*p.y+c*p.z);
     float distance=4.0/uZoom-p.z;
     gl_Position=vec4(p.x*2.5/uAspect,p.y*2.5,distance*1.002-0.2,distance);
     vUv=aUv;vColor=aColor;
   }`);
  const frag=compileShader(gl.FRAGMENT_SHADER,`precision mediump float;
   varying vec2 vUv; varying vec4 vColor;
   uniform sampler2D uTexture; uniform float uHasTexture;
   void main(){
     vec4 tex=uHasTexture>0.5?texture2D(uTexture,vUv):vec4(0.8,0.8,0.8,1.0);
     vec4 color=tex*vColor;
     if(color.a<0.08)discard;
     gl_FragColor=color;
   }`);
  program=gl.createProgram();gl.attachShader(program,vert);gl.attachShader(program,frag);gl.linkProgram(program);
  if(!gl.getProgramParameter(program,gl.LINK_STATUS))throw Error(gl.getProgramInfoLog(program)||'WebGL link failed');
 }catch(e){overlay.textContent='WebGL setup error: '+e.message;return {render:()=>{}};}
 gl.useProgram(program);
 const positionLoc=gl.getAttribLocation(program,'aPosition'),uvLoc=gl.getAttribLocation(program,'aUv'),colorLoc=gl.getAttribLocation(program,'aColor');
 const uniforms={};for(const name of ['uCenter','uScale','uYaw','uPitch','uZoom','uAspect','uHasTexture','uTexture'])uniforms[name]=gl.getUniformLocation(program,name);
 gl.enable(gl.DEPTH_TEST);gl.depthFunc(gl.LEQUAL);gl.disable(gl.CULL_FACE);
 gl.enable(gl.BLEND);gl.blendFunc(gl.SRC_ALPHA,gl.ONE_MINUS_SRC_ALPHA);
 gl.uniform1i(uniforms.uTexture,0);
 function clearResources(){const textures=new Set();for(const r of resources){if(r.buffer)gl.deleteBuffer(r.buffer);if(r.texture)textures.add(r.texture);}for(const t of textures)gl.deleteTexture(t);resources=[];}
 function renderFrame(){
  if(!model||!host.isConnected)return;
  const dpr=Math.min(2,window.devicePixelRatio||1);
  const w=Math.max(320,Math.floor(canvas.clientWidth*dpr)),h=Math.max(350,Math.floor(canvas.clientHeight*dpr));
  if(canvas.width!==w||canvas.height!==h){canvas.width=w;canvas.height=h;}
  gl.viewport(0,0,w,h);gl.clearColor(.065,.095,.125,1);gl.clear(gl.COLOR_BUFFER_BIT|gl.DEPTH_BUFFER_BIT);
  gl.useProgram(program);
  gl.uniform3fv(uniforms.uCenter,model.center);gl.uniform1f(uniforms.uScale,model.scale);
  gl.uniform1f(uniforms.uYaw,nativePreviewYaw);gl.uniform1f(uniforms.uPitch,nativePreviewPitch);
  gl.uniform1f(uniforms.uZoom,nativePreviewZoom);gl.uniform1f(uniforms.uAspect,w/h);
  for(const r of resources){
   gl.bindBuffer(gl.ARRAY_BUFFER,r.buffer);
   gl.enableVertexAttribArray(positionLoc);gl.vertexAttribPointer(positionLoc,3,gl.FLOAT,false,36,0);
   gl.enableVertexAttribArray(uvLoc);gl.vertexAttribPointer(uvLoc,2,gl.FLOAT,false,36,12);
   gl.enableVertexAttribArray(colorLoc);gl.vertexAttribPointer(colorLoc,4,gl.FLOAT,false,36,20);
   gl.activeTexture(gl.TEXTURE0);gl.bindTexture(gl.TEXTURE_2D,r.texture||null);
   gl.uniform1f(uniforms.uHasTexture,r.texture?1:0);
   gl.drawArrays(gl.TRIANGLES,0,r.count);
  }
 }
 async function textureFromBase64(encoded){
  const bytes=Uint8Array.from(atob(encoded),c=>c.charCodeAt(0));
  return createImageBitmap(new Blob([bytes],{type:'image/png'}));
 }
 async function applyCapture(captured,stamp){
  if(!host.isConnected||stamp!==revision)return;
  const parts=(captured.parts||[]).filter(p=>Array.isArray(p.data)&&p.data.length>=27);
  if(!parts.length)throw Error('Minecraft emitted no triangle geometry for this entity.');
  let min=[Infinity,Infinity,Infinity],max=[-Infinity,-Infinity,-Infinity];
  for(const part of parts)for(let i=0;i+8<part.data.length;i+=9){
   for(let axis=0;axis<3;axis++){const v=part.data[i+axis];if(!Number.isFinite(v))continue;min[axis]=Math.min(min[axis],v);max[axis]=Math.max(max[axis],v);}
  }
  if(!Number.isFinite(min[0]))throw Error('Minecraft returned invalid model bounds.');
  clearResources();
  model={center:min.map((v,i)=>(v+max[i])/2),scale:2.65/Math.max(.1,...min.map((v,i)=>max[i]-v))};
  const textures=captured.textures||{},textureJobs={};
  for(const part of parts){
   const buffer=gl.createBuffer();gl.bindBuffer(gl.ARRAY_BUFFER,buffer);
   gl.bufferData(gl.ARRAY_BUFFER,new Float32Array(part.data),gl.STATIC_DRAW);
   const r={buffer,texture:null,count:part.data.length/9};resources.push(r);
   if(part.texture && textures[part.texture]){
    if(!textureJobs[part.texture])textureJobs[part.texture]=textureFromBase64(textures[part.texture]).then(bitmap=>{
     if(!host.isConnected||stamp!==revision){bitmap.close();return null;}
     const texture=gl.createTexture();gl.bindTexture(gl.TEXTURE_2D,texture);
     gl.pixelStorei(gl.UNPACK_FLIP_Y_WEBGL,true);
     gl.texImage2D(gl.TEXTURE_2D,0,gl.RGBA,gl.RGBA,gl.UNSIGNED_BYTE,bitmap);
     gl.texParameteri(gl.TEXTURE_2D,gl.TEXTURE_MIN_FILTER,gl.NEAREST);
     gl.texParameteri(gl.TEXTURE_2D,gl.TEXTURE_MAG_FILTER,gl.NEAREST);
     gl.texParameteri(gl.TEXTURE_2D,gl.TEXTURE_WRAP_S,gl.CLAMP_TO_EDGE);
     gl.texParameteri(gl.TEXTURE_2D,gl.TEXTURE_WRAP_T,gl.CLAMP_TO_EDGE);
     bitmap.close();return texture;
    });
    textureJobs[part.texture].then(texture=>{if(texture&&host.isConnected&&stamp===revision){r.texture=texture;renderFrame();}})
     .catch(err=>{if(stamp===revision){caption.textContent+=' · texture could not load';console.warn('Faction texture',err);}});
   }
  }
  renderFrame();overlay.hidden=true;
  const warningCount=(captured.warnings||[]).length;
  caption.textContent=`${captured.name||captured.entity} · ${captured.vertices} real renderer vertices`+(warningCount?` · ${warningCount} inaccessible texture(s) (check log)`:'');
  if(warningCount)console.warn('[Banner Claims] Preview textures:',captured.warnings);
 }
 function queueCapture(){
  revision++;if(timer)clearTimeout(timer);timer=setTimeout(capture,130);
 }
 async function capture(){
  if(pending){repeat=true;return;}
  const entity=resolvedEntity();
  if(!entity){overlay.hidden=false;overlay.textContent='No entity is mapped to this recruitment item. Choose an entity in the selector below.';return;}
  pending=true;const stamp=revision;
  overlay.textContent=`Capturing ${entity} in Minecraft…`;overlay.hidden=false;
  const equipment={mainHand:unit.mainHand||'',offHand:unit.offHand||'',head:unit.head||'',chest:unit.chest||'',legs:unit.legs||'',feet:unit.feet||''};
  try{
   const response=await fetch('/api/previewmesh',{method:'POST',headers:{'X-BC-Token':token,'Content-Type':'application/json'},body:JSON.stringify({entity,equipment})});
   const result=await response.json();
   if(!response.ok)throw Error(result.error||`Minecraft preview request failed (${response.status})`);
   if(stamp===revision)await applyCapture(result,stamp);
  }catch(error){if(host.isConnected&&stamp===revision){overlay.hidden=false;overlay.textContent=error.message;caption.textContent='Capture failed. See latest.log for the native renderer error.';}}
  finally{pending=false;if(repeat||stamp!==revision){repeat=false;queueCapture();}}
 }
 choose.onchange=()=>{entityOverride=choose.value;queueCapture();};
 let dragging=false,lastX=0,lastY=0;
 stage.addEventListener('pointerdown',e=>{if(e.button!==0)return;dragging=true;lastX=e.clientX;lastY=e.clientY;stage.setPointerCapture(e.pointerId);e.preventDefault();});
 stage.addEventListener('pointermove',e=>{if(!dragging)return;
  nativePreviewYaw+=(e.clientX-lastX)*.012;nativePreviewPitch=Math.max(-1.25,Math.min(1.25,nativePreviewPitch+(e.clientY-lastY)*.008));
  lastX=e.clientX;lastY=e.clientY;renderFrame();e.preventDefault();});
 stage.addEventListener('pointerup',()=>dragging=false);
 stage.addEventListener('pointercancel',()=>dragging=false);
 stage.addEventListener('wheel',e=>{nativePreviewZoom=Math.max(.45,Math.min(2.8,nativePreviewZoom*(e.deltaY>0?.90:1.1)));renderFrame();e.preventDefault();},{passive:false});
 reset.onclick=()=>{nativePreviewYaw=-.35;nativePreviewPitch=.1;nativePreviewZoom=1;renderFrame();};
 queueCapture();
 return {render:queueCapture};
}


function confirmDoctrineDelete(message){
 return new Promise(resolve=>{
  const shade=E('div',null,{className:'doctrine-confirm-shade'});
  const dialog=E('div',null,{className:'doctrine-confirm-dialog'});
  dialog.append(E('h3','Confirm deletion'),E('p',message));
  const cancel=studioSaveButton('Cancel',()=>{shade.remove();resolve(false)},true);
  const yes=studioSaveButton('Delete Doctrine',()=>{shade.remove();resolve(true)});
  dialog.append(cancel,yes);shade.append(dialog);document.body.append(shade);
 });
}
// Player kingdom regiment doctrine editor. Shares the Faction Workshop's native
// 3D model capture, slot picker, equipment controls and validation schema.
function renderPlayerDoctrine(root){
 document.body.classList.add('player-doctrine');
 document.querySelector('header h1').textContent='Regiment Manager';
 document.querySelector('header p').textContent=doctrineRefit?'Refit the selected regiment at its friendly holding.':'Design a regiment outfit and field role for your kingdom.';
 document.querySelector('.notice').textContent='KINGDOM WAR COUNCIL · Saved doctrines are reusable templates. Muster finished regiments in the Ledger War Room.';
 document.querySelector('.toolbar').hidden=true;
 document.querySelector('.tabs').hidden=true;
 if(outfitMode&&!document.getElementById('outfit-back')){
  const back=E('button','← Return to Ledger',{id:'outfit-back',className:'secondary outfit-back'});
  back.onclick=()=>{if(history.length>1)history.back();else notice('Close Regiment Manager and reopen the Ledger in Minecraft.');};
  document.querySelector('header').append(back);
 }
 const plans=state.doctrines||{};
 const names=Object.keys(plans);
 const panel=E('section',null,{className:'panel'});
 const toolbar=E('div',null,{className:'foot'});
 if(!doctrineRefit){
  const picker=select(['',...names],doctrineSelected,x=>x||'New Regiment Doctrine');
  picker.onchange=()=>{doctrineSelected=picker.value;doctrineCompany=null;studio.slotIndex=0;doctrineRosterScrollTop=0;render();};
  toolbar.append(field('Saved regiment doctrines',picker));
 }
 if(!doctrineCompany){
  const existing=doctrineRefit?state.refitCompanies?.[doctrineRefit]?.units:plans[doctrineSelected];
  const first=state.unitItems.find(x=>x==='hundred_years_war:scroll_warrior')||state.unitItems.find(x=>x.includes('scroll_warrior'))||state.unitItems[0]||'';
  doctrineCompany={name:doctrineRefit||doctrineSelected||'New Regiment',composition:'INFANTRY',fieldRole:(state.refitCompanies?.[doctrineRefit]?.fieldRole||existing?.[0]?.fieldRole||'line'),units:Array.from({length:existing?.length?existing.length:10},(_,i)=>{
   const entry=existing?.[i];return typeof entry==='string'?emptyUnit(entry):entry?clone(entry):emptyUnit(first);
  })};
 }
 const c=doctrineCompany;
 toolbar.append(formText('Regiment doctrine name',c.name,v=>c.name=v,32));
 const roles=['line','stealth','scout','strike','artillery','sentinel','raider','support','ranger'];
 const roleSelect=select(roles,c.fieldRole||'line',x=>x.charAt(0).toUpperCase()+x.slice(1));
 roleSelect.onchange=()=>{c.fieldRole=roleSelect.value;};
 toolbar.append(field('Field role',roleSelect));
 panel.append(E('h2',doctrineRefit?'Refit '+doctrineRefit:'Design your ten-slot regiment'),toolbar);
 if(!state.unitItems.length){panel.append(E('p','No Hundred Years War units are installed.',{className:'warn'}));root.append(panel);return;}
 const cards=E('div',null,{className:'roster-grid'});
 cards.scrollTop=doctrineRosterScrollTop;cards.addEventListener('scroll',()=>{doctrineRosterScrollTop=cards.scrollTop;});
 c.units.forEach((u,i)=>{
  const b=E('button',null,{className:'roster-card'+(studio.slotIndex===i?' selected':'')});
  b.append(E('strong','Soldier '+String(i+1).padStart(2,'0')),
   E('span',u.item?u.item.split(':').pop().replace(/^scroll_/,'').replaceAll('_',' '):'EMPTY SLOT'),
   E('small',u.item?(u.mainHand?.split(':').pop().replaceAll('_',' ')||'Default weapon'):'Right-click to paste a unit'));
  b.onclick=()=>{studio.slotIndex=i;render();};
  b.oncontextmenu=e=>{
   e.preventDefault();e.stopPropagation();
   document.querySelectorAll('.doctrine-slot-context').forEach(node=>node.remove());
   const menu=E('div',null,{className:'doctrine-slot-context'});
   Object.assign(menu.style,{position:'fixed',left:Math.min(e.clientX,innerWidth-175)+'px',top:Math.min(e.clientY,innerHeight-125)+'px',zIndex:'99999',display:'grid',gap:'4px',padding:'8px',width:'160px',background:'#17232b',border:'1px solid #b8a174',borderRadius:'6px',boxShadow:'0 8px 24px #000a'});
   const action=(label,enabled,fn)=>{const el=E('button',label);el.disabled=!enabled;el.onclick=()=>{menu.remove();fn();};menu.append(el);};
   action('Copy unit + loadout',!!u.item,()=>{doctrineClipboard=clone(u);notice('Copied soldier '+(i+1)+' and all equipment.');});
   action('Paste unit + loadout',!!doctrineClipboard,()=>{c.units[i]=clone(doctrineClipboard);studio.slotIndex=i;render();});
   action('Clear slot',!!u.item&&!doctrineRefit,()=>{c.units[i]=emptyUnit('');studio.slotIndex=i;render();});
   document.body.append(menu);
   setTimeout(()=>document.addEventListener('pointerdown',function close(ev){if(!menu.contains(ev.target)){menu.remove();document.removeEventListener('pointerdown',close);}}, {capture:true}),0);
  };
  cards.append(b);
 });panel.append(cards);
 studio.slotIndex=Math.min(c.units.length-1,studio.slotIndex);
 if(c.units[studio.slotIndex]?.item)renderUnitDesigner(panel,c,studio.slotIndex);
 else {const empty=E('p','This slot is empty. Paste a copied soldier with right-click, or add a HYW Warrior.');panel.append(empty);panel.append(studioSaveButton('Add HYW Warrior',()=>{c.units[studio.slotIndex]=emptyUnit(first);render();}));}
 const buttons=E('div',null,{className:'foot'});
 const save=studioSaveButton(doctrineRefit?'Save Regiment Refit':'Save Regiment Doctrine',async()=>{
  try{
   if(!doctrineRefit && !/^[A-Za-z0-9][A-Za-z0-9 _'-]{1,31}$/.test(c.name))throw Error('Doctrine name must be 2–32 characters');
   const endpoint=doctrineRefit?'/api/company/refit':'/api/doctrine/save';
   const roster=c.units.map((unit,i)=>({...unit,...(i===0?{fieldRole:c.fieldRole||'line'}:{})}));
   const data=doctrineRefit?{name:doctrineRefit,roster}:{operation:'save',name:c.name,roster};
   const result=await api(endpoint,data);notice(result.message);
   if(!doctrineRefit){doctrineSelected=c.name;state.doctrines=await api('/api/state').then(x=>x.doctrines);}
  }catch(e){notice(e.message,true);}
 });buttons.append(save);
 if(!doctrineRefit && doctrineSelected){
  buttons.append(studioSaveButton('Delete Doctrine',async()=>{
   if(!await confirmDoctrineDelete('Delete doctrine '+doctrineSelected+'?'))return;
   try{const response=await api('/api/doctrine/save',{operation:'delete',name:doctrineSelected});
    notice(response.message);doctrineSelected='';doctrineCompany=null;state.doctrines=(await api('/api/state')).doctrines;render();}
   catch(e){notice(e.message,true);}
  },true));
 }
 panel.append(buttons);root.append(panel);
}

$('kingdom').addEventListener('change',e=>{current=e.target.value;selectedCompany='';render();});
$('refresh').addEventListener('click',()=>{notice('');load();});
document.querySelectorAll('.tab').forEach(btn=>btn.addEventListener('click',()=>{tab=btn.dataset.tab;render();}));
if(!token)notice('Missing workshop session. Reopen the Ledger.',true);else load();
