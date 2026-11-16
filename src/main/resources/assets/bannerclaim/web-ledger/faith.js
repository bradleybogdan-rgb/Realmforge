'use strict';

const faiths = [
  {
    id:'dawn', name:'Dawn Covenant', type:'One god', patron:'The First Light', sigil:'☉',
    doctrine:'Keep a light for those still on the road.',
    lore:'The Covenant says the First Light broke an age of darkness. Its churches rebuilt the beacon roads one tower at a time. The god’s patient work is to bind the scattered cities of the old world together again.',
    favor:'Relight ruined beacons, return stolen relics, and honor sanctuary even when the crown pays for it.',
    omen:'At midnight, the shadows of the oldest beacons begin to point east.',
    record:['Beacons restored','Sanctuaries honored','Relics returned'],
    boons:[
      ['Sanctuary Flame','A traveler in mortal danger can petition for refuge at a sworn beacon.'],
      ['Daybreak Watch','Beacon keepers warn nearby holdings when undead regiments move after dark.'],
      ['The Beacon Roads','Linked towers let allied patrols escort relief convoys along threatened roads.'],
      ['The Second Dawn','A second sun hangs over the battlefield through the night.']
    ],
    world:'Exposed undead ignite, invisible creatures cast silhouettes, and vampires scramble for shade. Covered roads and tunnels become the safest routes.',
    campaign:'An undead army loses its hold on exposed ground. A besieged kingdom can use the new daylight to break an encirclement.',
    counter:'Hold under cover or extinguish the beacon that anchors the second sun.'
  },
  {
    id:'mother', name:'The Veiled Mother', type:'One goddess', patron:'Keeper of the Unremembered', sigil:'☾',
    doctrine:'Give the dead a name before you ask them to rise.',
    lore:'The Mother keeps the names the living forget. Her priests tend enemy graves beside their own. She sometimes lends the dead back to a kingdom that has honored them, but expects every borrowed soul to be returned.',
    favor:'Recover bodies, record the fallen, and lay a cherished heirloom in a grave. Killing captives as an offering breaks her rites.',
    omen:'Thread draws itself taut across the mouths of the ossuaries.',
    record:['Fallen named','Ossuaries tended','Heirlooms laid to rest'],
    boons:[
      ['Funeral Thread','A priest can guide you to a fallen companion’s remains.'],
      ['The Named Dead','Rites keep battlefield remains from rising as hostile undead.'],
      ['Ossuary Watch','Consecrated burial sites can lend skeletal sentries to threatened holdings.'],
      ['The Land of Borrowed Dead','Funeral fog raises the fallen in defense of consecrated territory.']
    ],
    world:'Humanoid mobs slain in the fog can rise as skeletal defenders. Silver threads show which ossuary is calling them.',
    campaign:'Destroyed enemy regiments can become temporary skeleton regiments, limited by the capacity of nearby ossuaries.',
    counter:'Draw the fight out of the fog or destroy its ossuaries. The borrowed dead collapse when the fog lifts.'
  },
  {
    id:'iron', name:'The Iron Saint', type:'Ascended patron', patron:'The Smith at the Gate', sigil:'⚒',
    doctrine:'Build what will outlive the hand that made it.',
    lore:'A mortal smith held a fortress gate through the night and was found fused to its iron at dawn. The Saint favors public works built to survive the dynasties that commissioned them.',
    favor:'Maintain defenses in peacetime, finish public works, and melt captured banner fittings into a civic structure.',
    omen:'Hammer blows sound from inside the keep while every forge stands cold.',
    record:['Public works completed','Forts maintained','Banners reforged'],
    boons:[
      ['Witness of Iron','A pilgrim can petition a forge to brace one failing gate long enough for a retreat.'],
      ['Forge Tithe','Dedicated workshops stockpile repair materials for besieged holdings.'],
      ['The Unbroken Line','Linked forts can send reinforcements along a prepared defensive route.'],
      ['The Walking Citadel','A consecrated fortress rises and marches on iron legs.']
    ],
    world:'The citadel crushes hostile siege engines. Players board by ramps and fight from its moving ramparts.',
    campaign:'The stronghold follows one prepared route, breaking a siege or settling into a new forward position.',
    counter:'Break the prepared route or attack the holdings it left exposed.'
  },
  {
    id:'green', name:'The Green Court', type:'Many gods', patron:'The Antlered Regent, River Bride, and Root Elder', sigil:'❧',
    doctrine:'Leave the river room to rise and the forest room to walk.',
    lore:'Three patrons share the wild border. The Regent guards the hunt, the Bride keeps the rivers, and the Elder remembers the land before roads. Their treaties with mortals rarely please all three.',
    favor:'Preserve old groves for the Elder, restore floodplains for the Bride, or leave part of the hunt for the Regent. The Court remembers which bargains conflict.',
    omen:'Milestones disappear under roots. Tracks appear where no beast could have passed.',
    record:['Ancient groves kept','Floodplains restored','Hunts dedicated'],
    boons:[
      ['Hunter’s Truce','The Regent can call off a pursuing pack if you leave the hunt unfinished.'],
      ['River Bride’s Ford','A restored bank reveals a crossing during a flood.'],
      ['Root Elder’s Refuge','Protected groves hide scouts and refugees from passing armies.'],
      ['The Forest Hunts','The Court sends a moving woodland after an invading army.']
    ],
    world:'Roots close roads, briars split formations, and beasts pursue marked invaders as the treeline advances.',
    campaign:'The kingdom can cut supply lines or funnel an army into a defended clearing.',
    counter:'Race the treeline, hold a clearing, or burn a temporary escape route through the undergrowth.'
  },
  {
    id:'flame', name:'Keepers of the Last Flame', type:'Godless tradition', patron:'The Covenant of Hearths', sigil:'♨',
    doctrine:'No hearth goes cold while another still burns.',
    lore:'During the Long Winter, villages carried embers and grain to one another. Their descendants tend the same communal fires. Generations of shared warmth have left something fierce beneath the hearthstones.',
    favor:'Take in refugees, stock public granaries, and share food while your own stores run low.',
    omen:'Every hearth in the compact leans toward the same distant battlefield.',
    record:['Hearths linked','Refugees sheltered','Provisions shared'],
    boons:[
      ['An Ember Carried','A Keeper can call on the nearest hearth for emergency shelter and provisions.'],
      ['Winter Stores','Stocked communal granaries sustain isolated settlements during a shortage.'],
      ['The Hearth Compact','Linked hearths organize relief caravans through contested territory.'],
      ['The Fire Beneath the World','The hearths release the heat they have banked for generations.']
    ],
    world:'White-hot fire rolls across marked ground, burns siege engines, and splits formations with moving walls of flame.',
    campaign:'The advancing fire front can sever a siege or divide an army. It consumes the kingdom’s sacred embers.',
    counter:'Fight for gaps or extinguish a feeding hearth. The spent hearths must be rekindled afterward.'
  },
  {
    id:'cinder', name:'The Cinder Sovereign', type:'One god', patron:'The Sovereign Beneath', sigil:'♜',
    doctrine:'What you take through the gate incurs a debt.',
    lore:'The Sovereign’s priests say the first portal broke the wall of a prison. Their god has spent centuries turning those breaches into roads, markets, and claims on the Overworld.',
    favor:'Supply Nether settlements, honor piglin bargains, and pay costly tribute when the portal flames change. The Sovereign values what your crown would rather keep.',
    omen:'A portal burns without obsidian and begins to rain ash on both sides.',
    record:['Nether outposts supplied','Bargains honored','Tribute surrendered'],
    boons:[
      ['Ember Audience','A pilgrim carrying a valid tribute can petition a nearby piglin patrol for safe passage.'],
      ['Bastion Accord','Nether settlements can arrange protected tribute and supply routes.'],
      ['Roads of Basalt','Linked outposts can stage regiments at a prepared portal anchor.'],
      ['The Nether Breach','A consecrated portal tears a rift across an Overworld battlefield.']
    ],
    world:'Basalt and lava divide the field. Ghasts fire from above the rift while piglin warbands cross below.',
    campaign:'A linked Nether fortress can send troops through while the breach cuts enemy supply roads.',
    counter:'Break the anchor from either dimension. Troops already through must hold their ground after the portal closes.'
  },
  {
    id:'hollow', name:'The Hollow Witness', type:'One god', patron:'The Presence Beyond the Outer Islands', sigil:'◈',
    doctrine:'Some things can only be kept safe by putting them beyond reach.',
    lore:'Pilgrims speak of a presence watching from beyond the outer islands. It answers through empty gateways. Its priests spend generations deciding which rulers, creatures, and relics the world can only survive by exiling.',
    favor:'Seal End relics away, keep dangerous prisoners alive in isolation, and surrender artifacts the kingdom could have wielded.',
    omen:'Stars vanish above a marked fortress. Its outline appears in an empty End gateway.',
    record:['Vaults sealed','Captives held in exile','Relics relinquished'],
    boons:[
      ['The Empty Seat','A pilgrim in mortal danger can petition for brief refuge at a prepared gateway.'],
      ['End Vault','A sealed vault can keep a unique artifact out of ordinary trade and conquest.'],
      ['The Long Exile','A kingdom can prepare an isolated holding for prisoners and hazardous relics.'],
      ['The Severance','A fortress and its battlefield are stranded above the End void.']
    ],
    world:'Players and mobs inside the marked boundary go with the fortress. Endermen gather at the edges and shulkers threaten exposed crossings.',
    campaign:'Ordinary trade and reinforcement routes lose the holding. Both sides can contest the exile through two visible gateways.',
    counter:'Fight for the gateways or survive until the holding returns. Whoever controls it still has to defend it in the Overworld.'
  },
  {
    id:'road', name:'The Wayfarer', type:'Godless tradition', patron:'The First Pilgrim', sigil:'✦',
    doctrine:'Everyone should have somewhere to go.',
    lore:'The first Wayfarer was a mortal pilgrim. Their successors keep guesthouses and mark roads across disputed lands. After generations of walking the same routes, the milestones have begun to remember the travelers.',
    favor:'Escort strangers, keep passes open, and offer safe passage to people your kingdom would ordinarily turn away.',
    omen:'Two faraway wayhouses hear the same footsteps between their doors.',
    record:['Wayhouses supplied','Travelers escorted','Sanctuaries upheld'],
    boons:[
      ['One Night’s Shelter','A traveler in danger can seek refuge in a sworn wayhouse.'],
      ['Lantern Markers','Pilgrims mark safe trails around hazards and closed roads.'],
      ['The Open Road','Wayhouses negotiate a protected corridor for envoys and relief convoys.'],
      ['The Road Between Worlds','Linked wayhouses open onto a single road outside ordinary space.']
    ],
    world:'Players and an entire regiment physically cross a moonlit road that joins two distant wayhouses.',
    campaign:'A prepared army can cross a sea or mountain range, or reinforce an allied city from inside its walls.',
    counter:'Contest the announced exit before the army arrives. If an endpoint falls, those still on the road must turn back.'
  }
];

const faithThresholds=[15,40,70,100];
const faithScopes=['Personal favor','Holding boon','Kingdom boon','Intervention'];
const faithPreviews=new Map();
let openFaith='';

function faithArt(faith,kind,description){
  const file=faith.id+'-'+kind+'.jpg';
  const image=E('img','faith-art');
  image.src=window.__RF_PREVIEW_IMAGES?.faith?.[file]||'./faith-art/'+file;
  image.alt=description;
  image.decoding='async';
  image.width=1504;
  image.height=846;
  return image;
}

function renderFaithDirectory(parent){
  const grid=E('div','faith-directory');
  for(const faith of faiths){
    const card=btn('',()=>{
      openFaith=faith.id;
      render();
      content.querySelector('.faith-title')?.focus();
    },'pact-card faith-card faith-'+faith.id);
    card.dataset.faith=faith.id;
    const caption=E('span','faith-card-caption');
    add(caption,E('small','',faith.type),E('strong','',faith.name));
    add(card,faithArt(faith,'patron',''),caption);
    grid.append(card);
  }
  parent.append(grid);
}

function renderFaithPage(faith){
  const page=E('article','faith-page faith-'+faith.id);
  page.dataset.faith=faith.id;
  const hero=E('header','faith-hero');
  const heading=E('div','faith-hero-copy');
  const back=btn('← All faiths',()=>{
    openFaith='';
    render();
    content.querySelector('.faith-card[data-faith="'+faith.id+'"]')?.focus();
  },'faith-back');
  const title=E('h3','faith-title',faith.name);
  title.tabIndex=-1;
  const sigil=E('span','faith-sigil',faith.sigil);
  sigil.setAttribute('aria-hidden','true');
  add(heading,back,sigil,E('span','faith-kicker',faith.type),title,
    E('p','faith-patron',faith.patron),E('p','faith-doctrine',faith.doctrine));
  add(hero,faithArt(faith,'patron',faith.patron+' devotional illustration'),heading);

  const body=E('div','faith-body');
  const intro=E('section','faith-panel faith-intro');
  const rites=E('div','faith-rites');
  const lore=E('div');
  add(lore,E('h4','','Lore'),E('p','',faith.lore));
  add(rites,E('h4','','Paths to devotion'),E('p','',faith.favor));
  add(intro,lore,rites);
  add(body,intro,renderFaithDevotion(faith),renderFaithIntervention(faith));

  const records=E('details','faith-panel faith-records');
  const list=E('dl');
  for(const metric of faith.record) add(list,E('dt','',metric),E('dd','','Awaiting world tracking'));
  add(records,E('summary','','Devotion records'),list);
  body.append(records);
  add(page,hero,body);
  return page;
}

function renderFaithDevotion(faith){
  const panel=E('section','faith-panel faith-devotion');
  const head=E('div','faith-devotion-head');
  const readout=E('output','faith-readout');
  const input=E('input','faith-range');
  Object.assign(input,{id:'faith-preview',type:'range',min:'0',max:'100',value:String(faithPreviews.get(faith.id)??0)});
  readout.htmlFor=input.id;
  add(head,E('h4','','Devotion'),readout);
  const meter=E('div','faith-meter');
  meter.setAttribute('aria-hidden','true');
  const fill=E('div','faith-fill');
  meter.append(fill);
  for(const threshold of faithThresholds.slice(0,-1)){
    const marker=E('span','faith-meter-marker');
    marker.style.left=threshold+'%';
    meter.append(marker);
  }
  const milestones=E('div','faith-milestones');
  milestones.setAttribute('role','group');
  milestones.setAttribute('aria-label','Devotion milestones');
  const detail=E('div','faith-boon-detail');
  detail.setAttribute('aria-live','polite');
  let selected=0;
  const buttons=faith.boons.map(([name],i)=>{
    const button=btn('',()=>{selected=i;update();},'faith-milestone');
    add(button,E('span','faith-milestone-mark',faith.sigil),E('strong','',name),E('small','',faithThresholds[i]+' devotion'));
    button.firstChild.setAttribute('aria-hidden','true');
    return button;
  });
  milestones.append(...buttons);

  function update(){
    const value=Number(input.value);
    readout.textContent=value+' / 100';
    fill.style.setProperty('--devotion',value/100);
    buttons.forEach((button,i)=>{
      const reached=value>=faithThresholds[i];
      button.classList.toggle('reached',reached);
      button.setAttribute('aria-pressed',String(i===selected));
      button.setAttribute('aria-label',faith.boons[i][0]+', '+faithThresholds[i]+' devotion, '+(reached?'preview unlocked':'preview locked'));
    });
    const threshold=faithThresholds[selected];
    detail.replaceChildren(E('span','faith-kicker',faithScopes[selected]+' · '+(value>=threshold?'Preview unlocked':'Unlocks at '+threshold)),
      E('h5','',faith.boons[selected][0]),E('p','',faith.boons[selected][1]));
  }
  input.addEventListener('input',()=>{
    faithPreviews.set(faith.id,Number(input.value));
    update();
  });
  add(panel,head,E('p','faith-preview-note','Concept preview. Adjust devotion to see which boons would unlock.'),meter,
    E('label','faith-slider-label','Preview devotion'),input,milestones,detail);
  panel.querySelector('label').htmlFor=input.id;
  update();
  return panel;
}

function renderFaithIntervention(faith){
  const [name]=faith.boons.at(-1);
  const panel=E('section','faith-panel faith-intervention');
  const stage=E('div','faith-intervention-stage');
  const effect=E('div','faith-intervention-effect');
  effect.setAttribute('aria-hidden','true');
  const overlay=E('div','faith-intervention-copy');
  const preview=btn('Preview intervention',()=>{
    effect.getAnimations().forEach(animation=>animation.cancel());
    if(!matchMedia('(prefers-reduced-motion: reduce)').matches){
      effect.animate([{opacity:.08,transform:'scale(.97)'},{opacity:.9,offset:.38},{opacity:0,transform:'scale(1.1)'}],
        {duration:1350,easing:'ease-out'});
    }
    signal.textContent='Omen revealed · '+faith.omen;
  },'faith-replay');
  const signal=E('p','faith-omen','Omen · '+faith.omen);
  signal.setAttribute('role','status');
  add(overlay,E('span','faith-kicker','Signature intervention'),E('h4','',name),preview);
  add(stage,faithArt(faith,'intervention',name+' concept illustration'),effect,overlay);
  const effects=E('div','faith-consequences');
  for(const [label,text] of [['Minecraft world',faith.world],['Campaign map',faith.campaign],['Counterplay',faith.counter]]){
    const item=E('div');
    add(item,E('h5','',label),E('p','',text));
    effects.append(item);
  }
  add(panel,stage,signal,effects);
  return panel;
}
