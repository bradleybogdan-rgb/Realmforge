'use strict';
/* Simbiote page: only server snapshot/action handlers control actual gameplay. */
let simPageTab='anatomy',simPathSelection='chimera',simAppearance='',simTertiarySelection='',simSelectedSkill='';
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
  const skillNodes=Array.isArray(world?.simbioteSkillNodes)?world.simbioteSkillNodes:[];
  const genetic=world?.simbioteResearch||{};
  const morph=world?.simbioteMorphogenesis||{};
  const stability=world?.simbioteStabilization||{};
  const mimic=world?.simbioteMimicry||{};
  const invasion=world?.simbioteInvasion||{};
  const reconstruction=world?.simbioteReconstruction||{};
  const tertiaryDesign=Array.isArray(world?.simbioteTertiaryDesign)?world.simbioteTertiaryDesign:[];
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
  if(active&&(Number(v.ultimateSeconds)||0)>0)
    state.append(E('p','sim-apex-status','APEX MORPHOLOGY · '+String(v.ultimateSkill||'').replace(/_/g,' ')+
      ' · '+String(v.ultimateMode||'').replace(/_/g,' ')+
      ' · '+v.ultimateSeconds+' seconds remaining'));
  copy.append(state);
  const anatomy=E('div','sim-figure sim-'+(simAppearance||v.form||'contained')+
    ((Number(v.ultimateSeconds)||0)>0&&!simAppearance?' sim-ultimate-'+v.ultimateSkill:''));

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
      simTechnique('Tendon Lash','Aim at nearby solid terrain and launch yourself toward the anchor with physical momentum.','tendril','12 biomass · 18 block reach',enabled),
      simTechnique('Sensory Creep','Spread temporary sensory tissue on nearby ground. Detect hostile creatures crossing it.','creep','16 biomass · 12 second duration',enabled),
      simTechnique('Full Retraction','Withdraw extruded anatomy and collapse any active creep.','retract','No biomass cost',active),
      simTechnique('Digestive Recovery','While grounded and fed, convert hunger into biomass while reducing biological strain.','recover','2 hunger · 8 second recovery',active));
    const evolved=world?.ascendancy?.archetype;
    const trained=skillNodes.filter(n=>n.kind==='skill'&&n.owned&&n.path===evolved);
    for(const skill of trained){
      const shortId=skill.id.substring('sim_skill_'.length);
      const mode=skillNodes.find(n=>n.path===skill.path&&n.kind==='mode'&&n.owned&&
        n.id.startsWith('sim_mode_'+shortId+'_'));
      grid.append(simTechnique(skill.title+(mode?' · '+mode.title:''),skill.description,shortId,
        'Ascendancy signature · '+(mode?mode.description:'default behavior'),enabled));
    }
    actions.append(grid);root.append(actions);
  }else if(simPageTab==='genome'){
    const panel=E('section','sim-panel');
    add(panel,E('span','sim-overline','FIVE EXCLUSIVE EVOLUTIONS'),
        E('h4','','The evolving genome'),
        E('p','sim-muted','Five different ways of inhabiting a biological body. All five signature skills per path now have server-side behaviors and three selectable modes each. Tertiary gameplay and final custom entity animations remain in development.'));
    const chosenPath=genetic.currentPath||'';
    const progress=E('div','sim-progression');
    add(progress,E('span','sim-overline','BIOLOGICAL INTEGRATION'),
        E('strong','',chosenPath?'Evolution secured: '+chosenPath.replace(/_/g,' '):
            'Undifferentiated · '+(genetic.discoveriesNeeded??2)+' neural imprints remaining'),
        E('span','', 'Unspent skill points: '+(world?.ascendancy?.points??0)));
    panel.append(progress);
    const choices=E('nav','sim-choices sim-evolution-nav');
    choices.setAttribute('aria-label','Evolutionary Ascendancy selection');
    for(const path of paths){
      const b=btn(path.name,()=>{simPathSelection=path.id;simSelectedSkill='';simTertiarySelection='';render();},'sim-choice');
      b.setAttribute('aria-pressed',String(path.id===simPathSelection));
      choices.append(b);
    }
    panel.append(choices);
    const chosen=paths.find(p=>p.id===simPathSelection)||paths[0];
    if(chosen){
      add(panel,E('h4','',chosen.name+' — '+chosen.identity),E('p','sim-muted',chosen.description));
      if(active&&!chosenPath){
        const settle=btn('Commit to '+chosen.name,()=>action('simbiote',{operation:'evolve',value:chosen.id},
          'Your Simbiote will permanently specialize as '+chosen.name+'. Continue?'),'sim-button sim-commit');
        settle.disabled=!genetic.canEvolve;
        panel.append(settle);
        if(!genetic.canEvolve)panel.append(E('p','sim-caption','Complete two different neural-weaving specimens in Biological Research to qualify.'));
      }else if(chosenPath&&chosenPath!==chosen.id){
        panel.append(E('p','sim-locked-notice','This is an alternate evolutionary future. Your host is already committed to another path.'));
      }
      const skills=E('div','sim-skill-grid');
      for(const [i,skill] of (chosen.skills||[]).entries()){
        const item=E('article','sim-skill');
        const node=skillNodes.find(n=>n.kind==='skill'&&n.path===chosen.id&&n.title===skill.title);
        add(item,E('span','sim-skill-index',String(i+1).padStart(2,'0')),E('h5','',skill.title),
          E('p','',skill.concept));
        if(node){
          const mark=E('small','',node.owned?'Integrated into your anatomy':'Executable skill · 1 point');
          item.append(mark);
          if(simSelectedSkill===node.id)item.classList.add('sim-selected-skill');
          const choose=btn('Inspect anatomy & modifiers',()=>{simSelectedSkill=node.id;simTertiarySelection='';render();},'sim-choice sim-detail-button');
          choose.setAttribute('aria-pressed',String(simSelectedSkill===node.id));
          item.append(choose);
          const button=btn(node.owned?'Integrated':'Integrate skill',()=>action('simbiote',{operation:'integrate',value:node.id}),'sim-button');
          button.disabled=!!node.reason||node.owned;
          item.append(button);
          if(node.reason&&!node.owned)item.append(E('p','sim-requirement',node.reason));
        }else item.append(E('small','','Design concept · not purchasable'));
        skills.append(item);
      }
      panel.append(skills);
      const main=skillNodes.find(n=>n.path===chosen.id&&n.kind==='skill'&&n.id===simSelectedSkill)
         ||skillNodes.find(n=>n.path===chosen.id&&n.kind==='skill');
      if(main){
        const modes=E('section','sim-modes');
        add(modes,E('span','sim-overline','EXCLUSIVE ANATOMICAL MODIFIER'),
          E('h4','','Choose how '+main.title+' works'),
          E('p','sim-muted','Only one of the three behaviors can be integrated per skill. All choices are validated by the server and persist in your Calling data.'));
        const modeGrid=E('div','sim-mode-grid');
        for(const node of skillNodes.filter(n=>n.kind==='mode'&&n.path===chosen.id&&
             n.id.startsWith('sim_mode_'+main.id.substring('sim_skill_'.length)+'_'))){
          const item=E('article','sim-mode');
          add(item,E('strong','',node.title),E('p','',node.description),
              E('span','sim-overline',node.owned?'ACTIVE MODIFIER':'ONE SKILL POINT'));
          const button=btn(node.owned?'Integrated':'Integrate modifier',()=>action('simbiote',{operation:'integrate',value:node.id}),'sim-button');
          button.disabled=!!node.reason||node.owned;item.append(button);
          if(node.reason&&!node.owned)item.append(E('small','sim-requirement',node.reason));
          const inspect=btn('Inspect six tertiary directions',()=>{
            simTertiarySelection=node.id;render();
          },'sim-choice sim-detail-button');
          inspect.setAttribute('aria-pressed',String(simTertiarySelection===node.id));
          item.append(inspect);
          modeGrid.append(item);
        }
        modes.append(modeGrid);
        const chosenMode=skillNodes.find(n=>n.id===simTertiarySelection&&n.path===chosen.id&&n.kind==='mode'&&
           n.id.startsWith('sim_mode_'+main.id.substring('sim_skill_'.length)+'_'));
        if(chosenMode){
          const source=tertiaryDesign.find(f=>f.skill===main.id.substring('sim_skill_'.length)&&
            chosenMode.id==='sim_mode_'+f.skill+'_'+f.mode);
          if(source){
            const detail=E('section','sim-tertiary-detail');
            add(detail,E('span','sim-overline','PROPOSED TERTIARY MORPHOLOGY'),
              E('h4','',chosenMode.title+' — six evolutionary directions'),
              E('p','sim-muted','All six effects have individual design specifications. They remain locked until separately implemented and tested.'));
            const tiers=E('div','sim-tertiary-grid');
            for(const [i,entry] of source.tertiaries.entries()){
              const tile=E('article','sim-tertiary');
              add(tile,E('span','sim-skill-index',String(i+1).padStart(2,'0')),
                E('strong','',entry.title),E('p','',entry.effect),
                E('small','','DESIGN ONLY · NOT PURCHASABLE'));
              tiers.append(tile);
            }
            detail.append(tiers);modes.append(detail);
          }
        }
        panel.append(modes);
        panel.append(E('p','sim-caption','The first, third and fourth skills of each path have 270 individually authored tertiary proposals available for inspection. Second-skill tertiary designs and all tertiary gameplay implementations remain in development.'));
      }
    }
    root.append(panel);
  }else{
    const panel=E('section','sim-panel');
    add(panel,E('span','sim-overline','OBSERVE · LEARN · BECOME'),
      E('h4','','Biological Research'),
      E('p','sim-muted','Observe a living creature by looking directly at it within eight blocks, then weave its tissue imprint through three neural gates. Each distinct completed imprint grants one server-authoritative skill point. Complete two to unlock your Ascendancy selection.'));
    const summary=E('div','sim-progression');
    add(summary,E('strong','',String((genetic.completed||[]).length)+' / '+String((genetic.observed||[]).length)+' stable imprints'),
      E('span','',genetic.canEvolve?'Ascendancy specialization available':'Study and stabilize at least two tissue types'));
    panel.append(summary);
    const tools=E('div','sim-research-actions');
    const observe=btn('Observe creature',()=>action('simbiote',{operation:'observe'}),'sim-button');
    observe.disabled=!active;tools.append(observe);
    const begin=btn('Start new neural weave',()=>action('simbiote',{operation:'weave_begin'}),'sim-button');
    begin.disabled=!active||!Array.isArray(genetic.observed)||genetic.observed.every(t=>(genetic.completed||[]).includes(t));
    tools.append(begin);
    panel.append(tools);
    panel.append(E('p','sim-caption','Tip: look at an eligible animal or monster before opening the Ledger, or use /ascendancy simbiote observe in-world.'));
    const samples=E('div','sim-sample-list');
    for(const type of ['arthropod','aquatic','predator','wildlife','other']){
      const observed=(genetic.observed||[]).includes(type),complete=(genetic.completed||[]).includes(type);
      const chip=E('div','sim-sample');
      add(chip,E('span','',type.toUpperCase()),E('strong','',complete?'◆ Stabilized':observed?'◈ Observed':'◇ Unknown'));
      if(complete)chip.classList.add('sim-completed');
      samples.append(chip);
    }
    panel.append(samples);
    if(genetic.activeSample){
      const weave=E('section','sim-weave');
      add(weave,E('span','sim-overline','LIVE NEURAL WEAVING · '+genetic.activeSample.toUpperCase()),
        E('h4','','Align the nerve gates'),
        E('p','sim-muted','Rotate each organic gate so the central signal glyph matches the destination glyph. The server holds the specimen, state, and reward; clicking the seal only succeeds when all gates are aligned.'));
      const ringRow=E('div','sim-ring-row');
      const symbols=Array.isArray(genetic.glyphs)?genetic.glyphs:['◆','⬡','✣','◈'];
      for(let i=0;i<3;i++){
        const position=genetic.signal?.[i]??0,goal=genetic.output?.[i]??0;
        const ring=E('div','sim-ring');
        if(position===goal)ring.classList.add('sim-ring-aligned');
        const glyph=E('div','sim-ring-glyph',symbols[position]||'◆');
        glyph.setAttribute('aria-label','Current signal '+(position+1));
        const rotate=btn('Rotate gate '+(i+1),()=>action('simbiote',{operation:'weave_rotate',value:String(i)}),'sim-button');
        add(ring,E('span','sim-overline','NERVE GATE '+(i+1)),glyph,
          E('small','','Target: '+(symbols[goal]||'◆')),rotate);
        ringRow.append(ring);
      }
      weave.append(ringRow);
      const done=btn('Seal neural pattern',()=>action('simbiote',{operation:'weave_seal'}),'sim-button sim-commit');
      done.disabled=!(genetic.signal||[]).every((v,i)=>v===genetic.output?.[i]);
      weave.append(done);
      panel.append(weave);
    }
    const engineering=E('section','sim-panel sim-morphogenesis');
    add(engineering,E('span','sim-overline','A SECOND LIVING LABORATORY MINIGAME'),
      E('h4','','Morphogenesis — engineer a functional body'),
      E('p','sim-muted','Choose skeletal support, tendon tension and membrane structure. The three organs interact physically: a heavier skeleton provides protection but reduces mobility and raises strain. Assemble a combination that meets your creature specimen’s design constraints. The server checks and archives the successful blueprint.'));
    const morphHeader=E('div','sim-progression');
    add(morphHeader,E('strong','',(morph.completed||[]).length+' / 5 body plans stabilized'),
      E('span','',(morph.completed||[]).length>0?'Advanced anatomy unlocked':'Stabilize one plan to unlock your second Ascendancy skill'));
    engineering.append(morphHeader);
    if(!morph.activeSample){
      const morphStart=btn('Begin Morphogenesis',()=>action('simbiote',{operation:'morph_begin'}),'sim-button sim-commit');
      morphStart.disabled=!active||!morph.available;
      engineering.append(morphStart);
      if(!morph.available)engineering.append(E('p','sim-caption','Complete Neural Weaving for a new biological sample first.'));
    }else{
      add(engineering,E('span','sim-overline','ACTIVE SPECIMEN · '+morph.activeSample.toUpperCase()),
        E('p','sim-muted','Required support '+morph.requiredSupport+' or higher · Required mobility '+morph.requiredMobility+
        ' or higher · Maximum strain '+morph.maximumStrain+' · '+(morph.specialRule||'')));
      const frameNames=['Light Lattice','Balanced Skeleton','Chitin Brace','Heavy Bone'];
      const tendonNames=['Rapid Fiber','Elastic Coil','Anchor Tendon','Dense Muscle'];
      const membraneNames=['Porous Skin','Streamlined Skin','Adhesive Skin','Insulated Hide'];
      const organ=E('div','sim-organ-grid');
      for(const [i,entry] of [[0,frameNames],[1,tendonNames],[2,membraneNames]]){
        const tile=E('article','sim-organ');
        const title=['Skeletal frame','Tendon engine','Outer membrane'][i];
        const icon=['⬡','⌁','◈'][i];
        add(tile,E('span','sim-overline','BIOLOGICAL MODULE '+(i+1)),
          E('div','sim-organ-icon',icon),E('strong','',title),
          E('p','',entry[morph.choices?.[i]??0]||entry[0]),
          btn('Change module',()=>action('simbiote',{operation:'morph_change',value:String(i)}),'sim-button'));
        organ.append(tile);
      }
      engineering.append(organ);
      const predicted=E('div','sim-physiology');
      for(const [name,value,target,high] of [
        ['SUPPORT',morph.support,morph.requiredSupport,false],
        ['MOBILITY',morph.mobility,morph.requiredMobility,false],
        ['STRAIN',morph.strain,morph.maximumStrain,true]]){
        const valueLabel=E('div','sim-physiology-metric');
        const passed=high?value<=target:value>=target;
        valueLabel.classList.add(passed?'sim-valid':'sim-invalid');
        add(valueLabel,E('small','',name),E('strong','',String(value)),
          E('span','',(high?'Maximum ':'Minimum ')+target));
        predicted.append(valueLabel);
      }
      engineering.append(predicted);
      const controls=E('div','sim-research-actions');
      controls.append(btn('Test biomechanical design',()=>action('simbiote',{operation:'morph_test'}),'sim-button'));
      const seal=btn('Archive stable genome',()=>action('simbiote',{operation:'morph_seal'}),'sim-button sim-commit');
      seal.disabled=!morph.stable;
      controls.append(seal);engineering.append(controls);
      engineering.append(E('p','sim-caption',morph.stable?
        'Biomechanical load test: PASS. The organ arrangement can be permanently archived.':
        'Biomechanical load test: incomplete. Reconfigure the three modules until all requirements pass.'));
    }
    panel.append(engineering);

    const stabilizer=E('section','sim-panel sim-stabilization');
    add(stabilizer,E('span','sim-overline','THIRD INTERACTIVE BIOLOGICAL LABORATORY'),
      E('h4','','Mutation Stabilization · three physical stress tests'),
      E('p','sim-muted','Balance bone density, tendon response and neural control. Stronger tissue increases strain or constrains movement. The server selects specimen-specific targets and validates all three stages.'));
    const stabHeader=E('div','sim-progression');
    add(stabHeader,E('strong','',(stability.completed||[]).length+' / 5 completed stress tests'),
      E('span','',(stability.completed||[]).length>0?'Advanced regulation discovered':'Fourth-generation organs require one successful three-stage test'));
    stabilizer.append(stabHeader);
    if(!stability.activeSample){
      const start=btn('Begin Mutation Stabilization',()=>action('simbiote',{operation:'stability_begin'}),'sim-button sim-commit');
      start.disabled=!active||!stability.available;stabilizer.append(start);
      if(!stability.available)stabilizer.append(E('p','sim-caption','Archive an additional Morphogenesis specimen before starting this test.'));
    }else{
      add(stabilizer,E('span','sim-overline',stability.activeSample.toUpperCase()+' BIOLOGICAL SPECIMEN'),
        E('h4','','Phase '+(Number(stability.phase)+1)+' / 3 · '+stability.phaseName));
      const valves=E('div','sim-stability-valves');
      for(let i=0;i<3;i++){
        const level=Number(stability.valves?.[i]??0),tile=E('article','sim-stability-valve');
        const name=stability.valveNames?.[i]||'Organ valve';
        add(tile,E('span','sim-overline','BIOLOGICAL REGULATOR '+(i+1)),
          E('strong','',name),E('div','sim-stability-dial',String(level)),
          E('small','','Tissue intensity '+level+' / 3'),
          btn('Adjust '+name,()=>action('simbiote',{operation:'stability_tune',value:String(i)}),'sim-button'));
        valves.append(tile);
      }
      stabilizer.append(valves);
      const numbers=E('div','sim-physiology');
      for(const [name,value,target,limit] of [
        ['SUPPORT',stability.support,stability.requiredSupport,false],
        ['MOBILITY',stability.mobility,stability.requiredMobility,false],
        ['NEURAL CONTROL',stability.control,stability.requiredControl,false],
        ['STRAIN',stability.strain,stability.allowedStrain,true]]){
        const cell=E('div','sim-physiology-metric');
        cell.classList.add((limit?value<=target:value>=target)?'sim-valid':'sim-invalid');
        add(cell,E('small','',name),E('strong','',String(value??0)),
          E('span','',(limit?'Maximum ':'Minimum ')+target));
        numbers.append(cell);
      }
      stabilizer.append(numbers);
      const advance=btn(Number(stability.phase)===2?'Archive stable mutation':'Survive this stress test',
        ()=>action('simbiote',{operation:'stability_advance'}),'sim-button sim-commit');
      advance.disabled=!stability.stable;
      stabilizer.append(advance,E('p','sim-caption',stability.stable?
        'All systems are stabilized. Continue to the next physical load.':
        'Adjust the three valves until all demands are met under the strain limit.'));
    }
    panel.append(stabilizer);
    panel.append(renderSimbioteAdvancedLabs(active,mimic,invasion,reconstruction));
    const other=E('section','sim-future-research');
    add(other,E('span','sim-overline','FUTURE RESEARCH DISCIPLINES'),E('p','sim-muted','All six biological research experiences now have server-side rules. Live Mimicry exercises require moving your actual character; the original host remains vulnerable during the laboratory.'));
    panel.append(other);
    root.append(panel);
  }
  root.append(E('p','sim-footnote','No permanent creep claims, block conversion, hive empire, companion personality, or uncontrolled infection. All six research experiences and five skills per Ascendancy now have source implementations; 450 tertiary designs are complete but their gameplay upgrades remain in development.'));
  return root;
}
