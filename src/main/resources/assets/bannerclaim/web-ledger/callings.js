'use strict';

const callings = [
  {
    id:'vampire', name:'Vampire', mark:'♰', role:'Blood hunter', mechanic:'Blood reserve',
    premise:'The ancient bloodline turns hunger into a weapon. Hunt for blood and decide what kind of predator you become.',
    build:[
      ['Nightstalker','Ambush','Use Night Senses and Shadow Anchor to choose where the hunt begins.'],
      ['Blood Sovereign','Bloodcraft','Build around Blood Drain and blood sigils to sustain longer fights.'],
      ['Dreadlord','Control','Use Mesmerize and its modifiers to break an enemy formation.']
    ],
    quests:[
      ['The First Thirst','Find the old crypt and survive your first night after the turning.','Bloodline journal'],
      ['A Debt in Blood','Trace the lineage of the creature that turned you. Choose whether to answer its summons.','Crimson Veil'],
      ['Beneath the Ancient Heart','Find the chambers where the bloodline splintered and claim a keepsake from one of them.','Ivory Nocturne']
    ],
    looks:[['Bloodline Red','A dark mantle with garnet thread.','#a62a48','♰'],['Crimson Veil','A veil and a sharper crimson accent.','#ed4662','☾'],['Ivory Nocturne','Pale embroidery and a silver mourning clasp.','#ead1b6','◇']]
  },
  {
    id:'lycanthrope', name:'Lycanthrope', mark:'☾', role:'Pack hunter', mechanic:'Scent and frenzy',
    premise:'Follow trails other hunters can’t see. Give in to the beast for speed and power, then fight for control before frenzy scatters the pack.',
    build:[
      ['Moonrunner','Pursuit','Hold a scent through rain or across water. Trade raw fury for a transformation you can sustain while moving.'],
      ['Packwarden','Protection','Mark prey for allied wolves and pull the pack back to defend an injured ally.'],
      ['Redmaw','Frenzy','Chain takedowns to extend a feral burst. The longer it lasts, the harder it is to retreat on command.']
    ],
    quests:[
      ['Tracks at Dusk','Follow a broken scent trail to the pack that survived the last full moon.','Scent journal'],
      ['Run With the Pack','Bring the whole pack home after a hunt through contested territory.','Frostfang'],
      ['The Red Moon','Hold your ground through a blood moon without turning on your own pack.','Redmoon Pelt']
    ],
    looks:[['Pine Wolf','A dark woodland pelt.','#93bcae','☾'],['Frostfang','Silver fur and white frost along the muzzle.','#bde6fa','❄'],['Redmoon Pelt','Ruddy guard hairs and a scarlet moon mark.','#da6672','◐']]
  },
  {
    id:'lich', name:'Lich', mark:'◇', role:'Soul architect', mechanic:'Phylactery tether',
    premise:'Your body is a temporary vessel. Anchor your soul in a phylactery and choose how much power to draw through the tether.',
    build:[
      ['Bone Regent','Minions','Bind a few durable bone servants to the phylactery. A longer leash leaves the vessel exposed.'],
      ['Soul Scribe','Rituals','Inscribed tombs store a ritual you can trigger from inside the tether’s range.'],
      ['Grave Lantern','Recovery','Spend a stored soul to recover at your vessel. Each return reveals a clue to its location.']
    ],
    quests:[
      ['Name the Vessel','Recover an empty reliquary and inscribe a name it will remember.','Phylactery journal'],
      ['The Tomb That Answers','Retrieve the fragments of a ritual from three sealed chambers.','Graveglass'],
      ['What Death Keeps','Defend the vessel while your old body crumbles and the new one takes shape.','Ossuary Crown']
    ],
    looks:[['Tomb Robes','Weathered burial cloth and a tarnished clasp.','#79dedb','◇'],['Graveglass','A glassy blue light within exposed bone.','#5cbfff','✧'],['Ossuary Crown','An ivory crown woven through the ribs of a veil.','#e5ce9e','♜']]
  },
  {
    id:'simbiote', name:'Simbiote', mark:'✣', role:'Parasitic infection', mechanic:'Biomass and host control',
    premise:'A parasite infects a human host and grows beneath their skin. Feed it to shape its growths. Starve it, and it starts feeding on the host.',
    build:[
      ['Carapace','Defense','Grow a shield from the parasite. If it runs out of biomass while absorbing blows, it draws on the host’s stamina.'],
      ['Tendril','Mobility','Spend biomass to latch onto ledges, pull equipment back, or drag an enemy out of position.'],
      ['Sporecaster','Scouting','Shed a brood to scout ahead. Until it returns, the infection leaves the host weaker and short on biomass.']
    ],
    quests:[
      ['The Second Pulse','Survive the initial infection after a larva burrows into your skin in a collapsed cavern.','Infection journal'],
      ['Learn Its Hunger','Survive a cave expedition by alternating feeding, armor, and escape growths.','Rose Chitin'],
      ['A Body for Two','Recover a separated brood before it finds another human host. Decide whether to contain it or let it grow back into you.','Starless Membrane']
    ],
    looks:[['Night Chitin','Dark plates around the shoulder and forearm.','#ca8ce9','✣'],['Rose Chitin','Translucent burgundy armor with bright veins.','#f46e9d','✿'],['Starless Membrane','Glossy black folds with a violet edge.','#8f85ff','✦']]
  },
  {
    id:'dragonborn', name:'Dragonborn', mark:'▲', role:'Draconic vanguard', mechanic:'Breath pressure',
    premise:'Build pressure in a draconic lung. Release it as breath, or spend it in short bursts to control your descent and position.',
    build:[
      ['Furnace Lung','Siege','Hold pressure for a focused breath attack. An interrupted charge vents it early.'],
      ['Ridgewing','Movement','Spend short bursts to catch an updraft or brake a steep dive.'],
      ['Scaleguard','Defense','Set your scales against incoming force. Unbrace at the right moment to release the pressure you absorbed.']
    ],
    quests:[
      ['The Eggshell Trail','Track a scorched fragment back to a high mountain eyrie.','Eyrie journal'],
      ['A Lesson in Wind','Cross the ridge without losing the clutch you’re escorting.','Storm Bronze'],
      ['The Old Brood','Defend the eyrie while an ancient drake decides whether to acknowledge you.','Obsidian Scale']
    ],
    looks:[['Copper Brood','Copper scales and swept horns.','#f1aa63','▲'],['Storm Bronze','Dark bronze scales with pale lightning seams.','#ded5a6','ϟ'],['Obsidian Scale','Black scales lit orange along the edges.','#f46b42','◈']]
  },
  {
    id:'dreamwalker', name:'Dreamwalker', mark:'✧', role:'Oneiric scout', mechanic:'Waking anchor',
    premise:'Leave a waking anchor and slip through the dreams of sleeping creatures. The farther you travel, the more real the things following you become.',
    build:[
      ['Lucid Cartographer','Scouting','Map nearby rooms through a sleeper’s dream before risking the crossing in person.'],
      ['Night Tether','Escape','Strengthen the anchor so you can return with an ally at the cost of carrying less gear.'],
      ['Dread Echo','Misdirection','Leave a fragment of a nightmare behind to draw hostile attention away from your waking body.']
    ],
    quests:[
      ['The Room Behind Sleep','Find a sleeper who dreams of a door that doesn’t exist while awake.','Dream journal'],
      ['Carry the Lantern','Escort a lost dreamer back to their waking anchor.','Lucid Mantle'],
      ['The False Awakening','Recognize a copied world and find the detail your nightmare got wrong.','Nightglass Veil']
    ],
    looks:[['Sleeper’s Hood','A dusky blue hood with a plain lantern.','#9aaeff','✧'],['Lucid Mantle','A pale lilac cloak with a luminous seam.','#dcc0ff','☽'],['Nightglass Veil','An ink-blue veil over a cold star clasp.','#74d5ed','✦']]
  },
  {
    id:'seraph', name:'Seraph', mark:'✦', role:'Winged guardian', mechanic:'Vows and radiance',
    premise:'Bind your wings to a vow. Radiance grows when you honor it under pressure and fades when you abandon what you promised to defend.',
    build:[
      ['Wingwall','Protection','Spread your wings to shield allies. Each saved hit feeds radiance while you hold the line.'],
      ['Dawn Courier','Rescue','Spend radiance to lift an injured ally across a hazard. You land with little reserve left.'],
      ['Vowkeeper','Retaliation','Bind yourself to a person or a place, then spend stored radiance against whoever threatens it.']
    ],
    quests:[
      ['The Broken Halo','Find a fallen feather and swear your first vow at the place it landed.','Vow journal'],
      ['Between Two Banners','Carry someone from each side of a battle out alive.','Gilded Pinions'],
      ['A Promise Kept','Return to the place of your vow when honoring it costs you a victory.','Storm Halo']
    ],
    looks:[['Ivory Wings','Layered pale feathers and a simple halo.','#f4dda6','✦'],['Gilded Pinions','Gold edging along the longest feathers.','#fbc24f','☉'],['Storm Halo','A broken ring and gray-tipped feathers.','#b9d3ef','◌']]
  },
  {
    id:'ashen', name:'Ashen', mark:'◆', role:'Ember survivor', mechanic:'Heat and cinders',
    premise:'You came back from a fire carrying its last heat. Bank it in ash, shed it to survive an impact, or spend it to rekindle where you fell.',
    build:[
      ['Cinderstep','Evasion','Scatter into a short-lived ash trail. Re-form before wind or water disperses it.'],
      ['Kilnskin','Endurance','Store heat in brittle outer armor, then shed it to break free of a grapple.'],
      ['Rekindler','Recovery','Bank embers at a brazier. A fatal blow can return you there at the cost of the entire reserve.']
    ],
    quests:[
      ['The Place You Burned','Return to the fire’s remains and find a coal that still knows your name.','Ember journal'],
      ['Walk the Cold Road','Carry the coal through a rainstorm without letting it go out.','Kilnplate'],
      ['Rise From the Hearth','Rekindle a dead brazier using the heat you brought from the fire.','White Ash']
    ],
    looks:[['Sootwrap','Charcoal wrappings with dim ember cracks.','#fa936b','◆'],['Kilnplate','Fired-clay armor with hot seams.','#f15a42','♨'],['White Ash','Powder-pale layers and a nearly extinguished glow.','#eadbc8','◇']]
  }
];

let openCalling='';
const callingDrafts=new Map();
const callingSections=['Build','Questline','Appearance'];

function callingArt(calling,alt=''){
  const file=calling.id+'.jpg';
  const image=E('img','calling-art');
  image.src=window.__RF_PREVIEW_IMAGES?.calling?.[file]||'./calling-art/'+file;
  image.alt=alt;
  image.decoding='async';
  return image;
}

function renderCallingDirectory(parent){
  const grid=E('div','calling-directory');
  for(const calling of callings){
    const card=btn('',()=>{
      openCalling=calling.id;
      render();
      content.querySelector('.calling-title')?.focus();
    },'calling-card calling-'+calling.id);
    card.dataset.calling=calling.id;
    const title=E('span','calling-card-title');
    add(title,E('strong','',calling.name),E('small','',calling.role));
    add(card,callingArt(calling),title);
    grid.append(card);
  }
  parent.append(grid);
}


/** Renderer for authored Calling systems. The legacy concept cards must never
 * masquerade as the live Lycanthrope, Lich or Dragonborn progression.
 */
const authoredCallingPresentation={
  lycanthrope:{
    role:'BEAST LINEAGE · THE MOON LEDGER',
    premise:'Awaken distinct beast bodies, read real tracks, learn the movement of the hunt and master one of five paths.',
    mechanic:'Beast forms · track reading · rites',
    themes:['Shared arts','Five hunt paths','Beast identities']
  },
  lich:{
    role:'SOUL ARCHITECT · THE OSSUARY',
    premise:'Bind a phylactery, command physical constructs, inscribe conditional magic and develop a soul-tethered discipline.',
    mechanic:'Phylactery · inscriptions · soul echoes',
    themes:['Shared arts','Five soul paths','Vessel identities']
  },
  dragonborn:{
    role:'WYRMHEART · THE FIRST WYRM CODEX',
    premise:'Awaken your dormant draconic nature through earned discoveries, physical Breathcraft and wing mastery. True dragons await their trials.',
    mechanic:'Anatomy · Breathcraft · wing flight',
    themes:['Awakened arts','Five lost bloodlines','Codex discoveries']
  }
};
function authoredCallingPage(calling){
  const data=world?.ascendancy?.callingCatalog?.[calling.id];
  const meta=authoredCallingPresentation[calling.id];
  const stored=callingDrafts.get(calling.id)||{section:0,build:0,skill:0};
  stored.section=Math.max(0,Math.min(2,stored.section||0));
  stored.skill=stored.skill||0;
  stored.build=stored.build||0;
  callingDrafts.set(calling.id,stored);
  const page=E('article','calling-page calling-'+calling.id+' calling-authored');
  page.dataset.calling=calling.id;
  const hero=E('header','calling-hero');
  const copy=E('div','calling-hero-copy');
  const title=E('h3','calling-title',calling.name);
  title.tabIndex=-1;
  const back=btn('← All callings',()=>{
    openCalling='';render();
    content.querySelector('.calling-card[data-calling="'+calling.id+'"]')?.focus();
  },'calling-action');
  add(copy,back,E('span','calling-mark',calling.mark),
      E('span','calling-label',meta.role),title,E('p','calling-premise',meta.premise));
  add(hero,callingArt(calling,calling.name+' illustration'),copy);
  page.append(hero);
  const root=E('section','calling-authored-main');
  if(!data||data.status==='missing-source'){
    const note=E('section','calling-panel calling-catalog-unavailable');
    note.append(E('span','calling-label','AUTHORITATIVE CLASS DATA UNAVAILABLE'));
    note.append(E('h4','','This build does not contain the updated Calling catalog'));
    note.append(E('p','','The old concept skills have been hidden rather than displayed as current abilities. This Realmforge build needs the matching newer '+
      calling.name+' design resources and source code. The Vampire Atlas is maintained separately.'));
    root.append(note);page.append(root);return page;
  }
  const skills=Array.isArray(data.skills)?data.skills:[];
  const paths=Array.isArray(data.paths)?data.paths:(Array.isArray(data.bloodlines)?data.bloodlines:[]);
  const authored=data.status==='authored-design';
  const chip=E('p','calling-authored-status',
      authored?'Authored design catalog · runtime abilities depend on the installed build'
              :'Server-authored foundation · true dragon forms are still sealed');
  root.append(chip);
  const nav=E('nav','calling-sections calling-authored-tabs');
  nav.setAttribute('aria-label',calling.name+' Codex sections');
  const body=E('div','calling-body');
  const buttons=meta.themes.map((name,index)=>{
    const item=btn(name,()=>{stored.section=index;draw();},'calling-action');
    nav.append(item);return item;
  });
  function named(x){return x.title||x.name||x.id||'Unnamed art';}
  function renderArt(){
    const holder=E('div','calling-authored-art');
    const list=E('div','calling-authored-list');
    const detail=E('div','calling-panel calling-authored-detail');
    if(!skills.length){body.append(E('p','', 'This build has not provided authored abilities.'));return;}
    stored.skill=Math.max(0,Math.min(skills.length-1,stored.skill));
    const choices=skills.map((skill,index)=>{
      const choice=btn(named(skill),()=>{stored.skill=index;draw();},'calling-choice');
      choice.setAttribute('aria-pressed',String(stored.skill===index));
      const subtype=skill.chapter||skill.path||'SHARED ART';
      choice.prepend(E('small','',String(subtype).replaceAll('_',' ').toUpperCase()));
      list.append(choice);
      return choice;
    });
    const chosen=skills[stored.skill];
    detail.append(E('span','calling-label',String(chosen.chapter||chosen.path||'SHARED ART').replaceAll('_',' ').toUpperCase()));
    detail.append(E('h4','',named(chosen)));
    detail.append(E('p','',chosen.description||'No authored description in this build.'));
    if(calling.id==='dragonborn'){
      const unlocked=(data.unlocked||[]).includes(chosen.id);
      const clue=chosen.clue&&!(data.discoveries||[]).includes(chosen.clue);
      const text=unlocked?'AWAKENED':clue?'UNDISCOVERED CLUE · '+chosen.clue.replaceAll('_',' '):
        (chosen.parent&&!((data.unlocked||[]).includes(chosen.parent)))?'PREREQUISITE NOT YET AWAKENED':
        'CODEX NODE · '+(chosen.cost||1)+' MASTERY POINT';
      detail.append(E('p','calling-authored-status',text));
    }
    for(const [field,heading] of [['modulations','Modulations'],['tertiaries','Tertiary mastery']]){
      const entries=chosen[field];
      if(!Array.isArray(entries)||!entries.length)continue;
      detail.append(E('h4','calling-authored-subtitle',heading));
      const grid=E('div','calling-authored-mods');
      entries.forEach(m=>{
        const card=E('div','calling-authored-mod');
        add(card,E('strong','',named(m)),E('p','',m.description||''));
        grid.append(card);
      });
      detail.append(grid);
    }
    add(holder,list,detail);body.append(holder);
  }
  function renderPaths(){
    body.append(E('span','calling-label',calling.id==='dragonborn'?'True-dragon Ascendancies':'Authored Ascendancy paths'));
    body.append(E('h4','calling-section-title',meta.mechanic));
    if(!paths.length){body.append(E('p','', 'This build has not provided Ascendancy paths.'));return;}
    stored.build=Math.max(0,Math.min(paths.length-1,stored.build));
    const choices=E('div','calling-authored-paths');
    paths.forEach((path,index)=>{
      const choice=btn(named(path),()=>{stored.build=index;draw();},'calling-choice');
      choice.setAttribute('aria-pressed',String(stored.build===index));
      choices.append(choice);
    });
    body.append(choices);
    const path=paths[stored.build];
    const info=E('div','calling-panel calling-authored-detail');
    add(info,E('span','calling-label',path.origin||path.id||'ANCIENT DISCIPLINE'),
        E('h4','',named(path)),E('p','',path.description||path.role||''));
    if(calling.id==='dragonborn'){
      info.append(E('p','calling-authored-status','SEALED · Ascendancy Trials and full-dragon forms are not implemented yet.'));
    }else if(Array.isArray(path.skills)){
      const list=E('div','calling-authored-mods');
      for(const id of path.skills){
        const skill=skills.find(s=>s.id===id);
        if(!skill)continue;
        const tile=E('div','calling-authored-mod');
        add(tile,E('strong','',named(skill)),E('p','',skill.description||''));
        list.append(tile);
      }
      info.append(list);
    }
    body.append(info);
  }
  function renderIdentity(){
    body.append(E('span','calling-label','INHERITANCE & WORLD KNOWLEDGE'));
    if(calling.id==='lycanthrope'){
      body.append(E('h4','calling-section-title','Beast lineages'));
      for(const form of data.forms||[]){
        const item=E('div','calling-authored-identity');
        add(item,E('strong','',named(form)),E('p','',form.description||''));
        body.append(item);
      }
      body.append(E('h4','calling-authored-subtitle','Coats'));
      const colors=E('div','calling-authored-coats');
      for(const coat of data.coats||[]){
        const item=E('span','calling-authored-coat',named(coat));
        if(/^#[0-9a-fA-F]{6}$/.test(coat.color||'')) item.style.setProperty('--coat',coat.color);
        colors.append(item);
      }
      body.append(colors);
    }else if(calling.id==='lich'){
      body.append(E('h4','calling-section-title','Phylactery finishes'));
      for(const finish of data.finishes||[]){
        const item=E('div','calling-authored-identity');
        add(item,E('strong','',named(finish)),E('p','',finish.description||'An authored finish from the Ossuary.'));
        body.append(item);
      }
    }else{
      body.append(E('h4','calling-section-title','Ancestral discoveries'));
      const discoveries=Array.isArray(data.discoveries)?data.discoveries:[];
      if(!discoveries.length)body.append(E('p','', 'No Codex discoveries recorded for this character.'));
      for(const key of discoveries)body.append(E('div','calling-authored-identity',String(key).replaceAll('_',' ')));
      body.append(E('p','calling-authored-status','Mastery points: '+(data.active?data.points:'viewing unbound class')));
    }
  }
  function draw(){
    buttons.forEach((b,i)=>b.setAttribute('aria-pressed',String(stored.section===i)));
    body.replaceChildren();
    if(stored.section===0)renderArt();
    else if(stored.section===1)renderPaths();
    else renderIdentity();
  }
  root.append(nav,body);page.append(root);
  draw();
  return page;
}

function renderCallingPage(calling){
  if(Object.hasOwn(authoredCallingPresentation,calling.id))
    return authoredCallingPage(calling);
  if(!callingDrafts.has(calling.id))callingDrafts.set(calling.id,{section:0,build:0,quest:0,completed:0,look:0});
  const draft=callingDrafts.get(calling.id);
  const page=E('article','calling-page calling-'+calling.id);
  page.dataset.calling=calling.id;
  const hero=E('header','calling-hero');
  const copy=E('div','calling-hero-copy');
  const mark=E('span','calling-mark',calling.mark);
  mark.setAttribute('aria-hidden','true');
  const title=E('h3','calling-title',calling.name);
  title.tabIndex=-1;
  const back=btn('← All callings',()=>{
    openCalling='';
    render();
    content.querySelector('.calling-card[data-calling="'+calling.id+'"]')?.focus();
  },'calling-action');
  add(copy,back,mark,E('span','calling-label',calling.role),title,E('p','calling-premise',calling.premise));
  if(calling.id==='vampire'){
    const atlas=btn('Open Sanguine Atlas',()=>{
      vampireAtlasOpen=true;
      render();
      content.querySelector('.pact-back')?.focus();
    },'calling-action calling-primary pact-atlas-button');
    add(copy,atlas);
    const bloodline=world.ascendancy;
    if(bloodline?.primary==='vampire') copy.append(E('p','calling-live','Bloodline rank '+(bloodline.bloodlineRank??'—')+' · '+(bloodline.points??0)+' unspent skill points'));
  }
  add(hero,callingArt(calling,calling.name+' character illustration'),copy);
  const tabs=E('nav','calling-sections');
  tabs.setAttribute('aria-label','Character page sections');
  const body=E('div','calling-body');
  const renderSection=()=>{
    sectionButtons.forEach((button,i)=>button.setAttribute('aria-pressed',String(i===draft.section)));
    body.replaceChildren();
    if(draft.section===0)renderCallingBuild(body,calling,draft);
    else if(draft.section===1)renderCallingQuests(body,calling,draft);
    else renderCallingAppearance(body,calling,draft);
  };
  const sectionButtons=callingSections.map((section,i)=>btn(section,()=>{
    draft.section=i;
    renderSection();
  },'calling-action'));
  add(tabs,...sectionButtons);
  const note=calling.id==='vampire'
    ? 'Builds, quests, and looks are previews. Manage live skills in the Sanguine Atlas.'
    : 'Builds, quests, and looks are previews for this Calling.';
  add(page,hero,tabs,E('p','calling-preview-note',note),body);
  renderSection();
  return page;
}

function renderCallingBuild(body,calling,draft){
  const options=E('div','calling-options');
  const detail=E('section','calling-panel calling-detail');
  detail.setAttribute('aria-live','polite');
  function update(){
    const [name,role,description]=calling.build[draft.build];
    choices.forEach((choice,i)=>choice.setAttribute('aria-pressed',String(i===draft.build)));
    detail.replaceChildren(E('span','calling-label',role),E('h4','',name),E('p','',description));
  }
  const choices=calling.build.map(([name,role],i)=>{
    const choice=btn('',()=>{draft.build=i;update();},'calling-choice');
    add(choice,E('small','',role),E('strong','',name));
    return choice;
  });
  add(options,...choices);
  add(body,E('span','calling-label','Core mechanic'),E('h4','calling-section-title',calling.mechanic),options,detail);
  update();
}

function renderCallingQuests(body,calling,draft){
  const grid=E('div','calling-quest-grid');
  const steps=E('ol','calling-steps');
  const detail=E('section','calling-panel calling-detail');
  const progress=E('p','calling-label');
  const meter=E('div','calling-quest-progress');
  meter.setAttribute('aria-hidden','true');
  const status=E('span','calling-label');
  const name=E('h4');
  const objective=E('p');
  const reward=E('p','calling-reward');
  const advance=btn('Preview quest completion',()=>{
    if(draft.quest===draft.completed)draft.completed++;
    update();
  },'calling-action calling-primary');
  const reset=btn('Reset quest preview',()=>{draft.completed=0;draft.quest=0;update();},'calling-action');
  const choices=calling.quests.map(([title],i)=>{
    const item=E('li');
    const choice=btn(title,()=>{draft.quest=i;update();},'calling-choice');
    item.append(choice);
    steps.append(item);
    meter.append(E('span'));
    return choice;
  });
  function update(){
    const [title,task,unlock]=calling.quests[draft.quest];
    const complete=draft.quest<draft.completed;
    progress.textContent=draft.completed+' / '+calling.quests.length+' chapters previewed';
    choices.forEach((choice,i)=>{
      choice.setAttribute('aria-pressed',String(i===draft.quest));
      choice.classList.toggle('completed',i<draft.completed);
      meter.children[i].classList.toggle('completed',i<draft.completed);
    });
    status.textContent=complete?'Preview complete':draft.quest===draft.completed?'Ready to preview':'Previous chapter required';
    name.textContent=title;
    objective.textContent=task;
    reward.textContent=(complete?'Preview unlocked · ':'Reward · ')+unlock;
    advance.disabled=draft.quest!==draft.completed;
    reset.disabled=draft.completed===0;
  }
  const summary=E('div');
  add(summary,status,name,objective,reward);
  summary.setAttribute('aria-live','polite');
  const controls=E('div','calling-controls');
  add(controls,advance,reset);
  add(detail,summary,controls);
  add(grid,steps,detail);
  add(body,E('h4','calling-section-title','Quest journal'),progress,meter,grid);
  update();
}

function renderCallingAppearance(body,calling,draft){
  const grid=E('div','calling-wardrobe');
  const stage=E('div','calling-look');
  const sigil=E('span','calling-look-sigil');
  sigil.setAttribute('aria-hidden','true');
  add(stage,callingArt(calling),sigil);
  const wardrobe=E('div','calling-panel');
  const options=E('div','calling-options calling-swatches');
  const detail=E('div','calling-look-detail');
  detail.setAttribute('aria-live','polite');
  const choices=calling.looks.map(([name,,color],i)=>{
    const choice=btn(name,()=>{draft.look=i;update();},'calling-choice');
    const swatch=E('span','calling-swatch');
    swatch.setAttribute('aria-hidden','true');
    swatch.style.backgroundColor=color;
    choice.prepend(swatch);
    return choice;
  });
  function update(){
    const [name,description,color,mark]=calling.looks[draft.look];
    choices.forEach((choice,i)=>choice.setAttribute('aria-pressed',String(i===draft.look)));
    stage.style.setProperty('--look-color',color);
    sigil.textContent=mark;
    const requirement=draft.look===0?'Starting style':draft.completed>draft.look?'Unlocked in quest preview':'Quest reward · '+calling.quests[draft.look][0];
    detail.replaceChildren(E('h4','',name),E('p','',description),E('p','calling-label',requirement));
  }
  add(options,...choices);
  add(wardrobe,E('h4','','Wardrobe'),E('p','','Inspect concept styles with a color and crest preview.'),options,detail);
  add(grid,stage,wardrobe);
  body.append(grid);
  update();
}
