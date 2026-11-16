'use strict';

const callings = [
  {
    id:'planeswalker', name:'Planeswalker', mark:'◈', role:'Cartographer of the impossible', mechanic:'Planar Charge and Instability',
    premise:'Study the planes, trace five Ascendancy paths, and turn the rings of the astrolabe.'
  },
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
    id:'lycanthrope', name:'Lycanthrope', mark:'☾', role:'Territorial hunter', mechanic:'Moon rites and home ranges',
    premise:'Read tracks and tend a home range by day. At dusk, take the shape of a wolf, bear, or lynx and hunt by moonlight.'
  },
  {
    id:'lich', name:'Lich', mark:'◇', role:'Soul architect', mechanic:'Phylactery and soul circuits',
    premise:'Anchor your soul, recover echoes from the fallen, and inscribe the arts that will outlast your body.'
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
    id:'dragonborn', name:'Dragonborn', mark:'▲', role:'Draconic archaeologist', mechanic:'Expeditions and soul bonding',
    premise:'Read the traces of extinct dragons, reconstruct their anatomy at your research desk, and raise a dragon of your own.',
    build:[
      ['Furnace Breath','Pressure','Vent pressure as a narrow jet, cloud of steam, or pulling backdraft.'],
      ['Wingbeat','Movement','Steer a descent, vault from solid ground, or dash across the wind.'],
      ['Scalebrace','Defense','Set scales against a blow and study how they redirect the force.']
    ],
    quests:[
      ['The Empty Nest','Find bone, a clay vessel, and open flame.','Dragonkeeping'],
      ['The Loaded Spar','Measure a high ridge, a waterfall, and a sheer drop.','Wingbeat'],
      ['The Soul Bond','Raise your dragon and bind one of five greater bloodlines.','Greater Shape']
    ],
    looks:[['Strata','Heavy slate plates.','#898985','▲'],['Aerie','Long wings and a narrow build.','#b3d0da','ϟ'],['Parallax','Violet scales and a long silhouette.','#c5b8ff','◈']]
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

function renderCallingPage(calling){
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
