'use strict';
/* Simbiote page: only server snapshot/action handlers control actual gameplay. */
let simPageTab='anatomy',simPathSelection='chimera',simAppearance='';
function simButton(name,operation,enabled){
  const b=btn(name,()=>action('simbiote',{operation}),'sim-button');
  b.disabled=!enabled;return b;
}
function simBar(name,value,detail){
  const root=E('div','sim-bar');
  const label=E('div','sim-bar-label');
  const n=Math.max(0,Math.min(100,Number(value)||0));
  add(label,E('b','',name),E('span','',n+'/100'));
  const track=E('div','sim-bar-track');
  const fill=E('div','sim-bar-fill');fill.style.width=n+'%';
  if(name==='STRAIN')fill.classList.add('sim-strain-fill');
  track.setAttribute('role','progressbar');
  track.setAttribute('aria-label',name);
  track.setAttribute('aria-valuemin','0');
  track.setAttribute('aria-valuemax','100');
  track.setAttribute('aria-valuenow',String(n));
  track.append(fill);
  add(root,label,track,E('small','',detail));
  return root;
}
function simTechnique(title,description,operation,cost,enabled){
  const tile=E('article','sim-technique');
  add(tile,E('h5','',title),E('p','',description),E('small','',cost),simButton('Activate',operation,enabled));
  return tile;
}
function renderSimbioteLedger(){
  const active=world?.simbiote?.active===true;
  const v=world?.simbiote||{};
  const paths=Array.isArray(world?.simbioteDesign)?world.simbioteDesign:[];
  const root=E('section','sim-lab');
  root.append(btn('← All Callings',()=>{openCalling='';render();},'sim-back'));
  const hero=E('header','sim-hero');
  const copy=E('div','sim-hero-copy');
  add(copy,E('span','sim-overline','THE OTHER FLESH · REALMFORGE'),
      E('h3','','SIMBIOTE'),
      E('p','sim-tagline','The boundary between host and parasite no longer exists.'),
      E('p','sim-description','One consciousness inhabits a body of mutable tissue. Extend anatomy, unfurl living weapons and sense the world through temporary creep.'));
  const state=E('div','sim-state');
  add(state,E('strong','',active?'● BONDED HOST':'○ DORMANT ORGANISM'),
      E('span','',active?(v.status||'Anatomy responsive'):'Choose this Calling to awaken.'));
  if(!active)state.append(btn('Awaken as Simbiote',()=>action('simbiote',{operation:'choose'},'Bind the Simbiote as your primary Calling?'),'sim-button sim-awaken'));
  copy.append(state);
  const anatomy=E('div','sim-figure sim-'+(simAppearance||v.form||'contained'));
  anatomy.setAttribute('role','img');
  anatomy.setAttribute('aria-label','Animated silhouette with branching living tissue and mutable limbs');
  add(anatomy,E('div','sim-aura'),E('div','sim-head'),E('div','sim-torso'),
      E('div','sim-limb sim-left'),E('div','sim-limb sim-right'),E('div','sim-spine'),E('div','sim-nucleus'));
  add(hero,copy,anatomy);
  root.append(hero);
  const tabs=E('nav','sim-tabs');tabs.setAttribute('aria-label','Living Laboratory sections');
  for(const [id,name] of [['anatomy','Live Anatomy'],['genome','Evolutionary Genome'],['research','Research Laboratory']]){
    const b=btn(name,()=>{simPageTab=id;render();},'sim-tab');
    b.setAttribute('aria-pressed',String(simPageTab===id));
    tabs.append(b);
  }
  root.append(tabs);
  if(simPageTab==='anatomy'){
    const row=E('div','sim-row');
    const vitals=E('section','sim-panel');
    add(vitals,E('span','sim-overline','SERVER-LINKED PHYSIOLOGY'),E('h4','','Your living tissue'),
      E('p','sim-muted','Biomass powers mutations. Strain rises with demanding transformations and subsides as the organism rests.'),
      simBar('BIOMASS',active?v.biomass:0,'Available tissue and metabolic energy'),
      simBar('STRAIN',active?v.strain:0,'Biological burden; lower is better'));
    const signal=E('div','sim-signals');
    add(signal,E('p','','Morphology: '+(active?v.form:'dormant')),
      E('p','',v.creepActive?'Sensory creep: '+v.creepSeconds+'s remaining':'Sensory creep: inactive'),
      E('p','', 'Hostile presences sensed: '+(active?v.sensedHostiles:0)));
    vitals.append(signal);
    const visual=E('section','sim-panel');
    add(visual,E('span','sim-overline','MORPHOLOGY OBSERVATION'),E('h4','','Inspect the host'),
      E('p','sim-muted','Preview available anatomy without spending biomass. To change the actual body, use an active technique.'));
    const preview=E('div','sim-choices');
    for(const [id,name] of [['contained','Contained'],['carapace','Carapace'],['talons','Talons']]){
      const b=btn(name,()=>{
        simAppearance=id;
        const figure=document.querySelector('.sim-figure');
        if(figure)figure.className='sim-figure sim-'+id;
        document.querySelectorAll('.sim-choices button').forEach(x=>x.setAttribute('aria-pressed',String(x===b)));
      },'sim-choice');
      b.setAttribute('aria-pressed',String((simAppearance||v.form||'contained')===id));
      preview.append(b);
    }
    visual.append(preview,E('p','sim-caption','Anatomical preview only — not a skill unlock.'));
    add(row,vitals,visual);root.append(row);
    const actions=E('section','sim-panel sim-action-panel');
    add(actions,E('span','sim-overline','LIVE FOUNDATION POWERS'),E('h4','','Unleash the organism'),
      E('p','sim-muted','These actions alter your Minecraft character. They are also accessible through the unified ability wheel and the Simbiote command.'));
    const grid=E('div','sim-action-grid');
    const enabled=active&&(Number(v.strain)||0)<95;
    add(grid,
      simTechnique('Reactive Carapace','Unfurl physical defensive tissue and reduce incoming damage at a metabolic cost.','carapace','8 biomass · morph and impact strain',enabled),
      simTechnique('Predatory Talons','Emerge weaponized forearms that increase direct melee damage while consuming biomass.','talons','8 biomass · strike metabolism',enabled),
      simTechnique('Sinew Harpoon','Aim at nearby solid terrain and launch yourself toward the anchor with physical momentum.','tendril','12 biomass · 18 block reach',enabled),
      simTechnique('Sensory Creep','Spread temporary sensory tissue on nearby ground. Detect hostile creatures crossing it.','creep','16 biomass · 12 second duration',enabled),
      simTechnique('Full Retraction','Withdraw extruded anatomy and collapse any active creep.','retract','No biomass cost',active),
      simTechnique('Digestive Recovery','While grounded and fed, convert hunger into biomass while reducing biological strain.','recover','2 hunger · 8 second recovery',active));
    actions.append(grid);root.append(actions);
  }else if(simPageTab==='genome'){
    const panel=E('section','sim-panel');
    add(panel,E('span','sim-overline','THE FIVE EVOLUTIONS'),E('h4','','Evolutionary genome'),
       E('p','sim-muted','Five exclusive futures, with five signature skills per path. The complete 75 behavioral modifiers and 450 tertiaries remain planned, not purchasable in this foundation.'));
    const choices=E('div','sim-choices');
    for(const path of paths){
      const b=btn(path.name,()=>{simPathSelection=path.id;render();},'sim-choice');
      b.setAttribute('aria-pressed',String(path.id===simPathSelection));
      choices.append(b);
    }
    panel.append(choices);
    const chosen=paths.find(p=>p.id===simPathSelection)||paths[0];
    if(chosen){
      add(panel,E('h4','',chosen.name+' — '+chosen.identity),E('p','sim-muted',chosen.description));
      const skills=E('div','sim-skill-grid');
      for(const [i,skill] of (chosen.skills||[]).entries()){
        const item=E('article','sim-skill');
        add(item,E('span','sim-skill-index',String(i+1).padStart(2,'0')),E('h5','',skill.title),
          E('p','',skill.concept),E('small','','Design preview · not implemented'));
        skills.append(item);
      }
      panel.append(skills);
    }
    root.append(panel);
  }else{
    const panel=E('section','sim-panel');
    add(panel,E('span','sim-overline','ANATOMICAL ENGINEERING'),E('h4','','Future interactive research'),
       E('p','sim-muted','These six biological minigames are in the design specification, but are not active, tested, or granting progress in this foundation.'));
    const research=[
      ['Morphogenesis','Build working appendages from bones, tendons and organs.'],
      ['Neural Weaving','Route sensory input through synaptic and motor pathways.'],
      ['Mutation Stabilization','Balance structural requirements during extreme morphing.'],
      ['Mimicry Calibration','Reproduce physical traits of studied creatures.'],
      ['Parasitic Invasion','Engage with compatible fictional host defenses.'],
      ['Host Reconstruction','Rebuild organic anatomy after detachment.']
    ];
    const grid=E('div','sim-research-grid');
    for(const [title,desc] of research){
      const item=E('article','sim-research');
      add(item,E('span','sim-overline','LOCKED RESEARCH'),E('h5','',title),E('p','',desc));
      grid.append(item);
    }
    panel.append(grid);
    root.append(panel);
  }
  root.append(E('p','sim-footnote','No permanent creep claims, block conversion, hive empire, independent companion personality, or unimplemented skills have been introduced. This is the playable anatomical foundation.'));
  return root;
}
