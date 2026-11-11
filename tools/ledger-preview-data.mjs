const overworld='minecraft:overworld', nether='minecraft:the_nether';
const holding=(name,x,z,properties={})=>({
  name,x,y:68,z,dimension:overworld,owner:'Westreach',liege:'—',size:3,mine:true,treasury:true,
  siege:'Peaceful',outputs:'Wheat, timber',stored:'24 wheat, 8 logs',emeralds:240,cooldown:0,
  garrison:true,travelAllowed:true,capacity:4,growth:22,...properties
});
const soldier='hundred_years_war:scroll_warrior';
const slots=Array.from({length:10},()=>soldier);
const traits={
  primary:[{id:'frontier',name:'Frontier Realm',lore:'Settled around the border forts.',boon:'Stronger patrols near home.',bane:'Longer supply routes.'}],
  secondary:[{id:'trade',name:'Trade Charter',lore:'Caravan roads bind the realm.',boon:'More trade connections.',bane:'More to defend.'}],
  personality:[{id:'watchful',name:'Watchful',lore:'The court watches its borders.',boon:'Prepared defenses.',bane:'Slow to mobilize.'}]
};
export const ledgerSample={
  diplomacy:{displayName:'Westreach',myTeam:'westreach',leader:true,color:'dark_green',
    members:['Elin','Marek','Tamsin'],invites:[],primary:'frontier',secondary:'trade',personality:'watchful',
    myStandings:['Keeper of the Western Road'],
    kingdoms:[
      {id:'npc:ironvale',name:'Ironvale',relation:'ALLY (60)',standings:['Master of the Forges']},
      {id:'npc:redmarch',name:'Redmarch',relation:'HOSTILE (-45)',standings:['Marcher Kingdom']}
    ]},
  player:'Elin', canEditFactions:true, creative:true,
  foreignRelations:[{first:'npc:ironvale',second:'npc:redmarch',status:'PACT',score:18}],
  ledger:{nextCycleMillis:360000,entries:[
    holding('Westwatch',0,0,{size:5,emeralds:820,infrastructure:'granary:1:'}),
    holding('Millbrook',96,48,{emeralds:385}),
    holding('Cinder Gate',-32,48,{dimension:nether,outputs:'Quartz',stored:'12 quartz',emeralds:115}),
    holding('Redmarch Crossing',150,-80,{owner:'Redmarch',ownerKingdom:'npc:redmarch',mine:false,treasury:false,travelAllowed:false,emeralds:-1,siege:'Contested'})
  ]},
  construction:[
    {name:'Westwatch',x:0,z:0,dimension:overworld,completed:true,progress:100,garrisonStrength:8,garrisonCapacity:10,
      detachments:[{name:'Westwatch Guard',tier:1,strength:8,roster:slots.map((item,index)=>({item,alive:index<8}))}]},
    {name:'Alder’s Reach',x:176,z:56,dimension:overworld,completed:false,progress:66,cycleCount:3,workers:4,
      garrisonStrength:0,garrisonCapacity:10,detachments:[]}
  ],
  infrastructureCatalog:[
    {id:'granary',label:'Provisions',base:'Granary',baseEffects:{income:2},maintenance:[1,2,3],baseCost:{emeralds:200,growth:8},
      branches:[{id:'guild',label:'Provisioners’ Guild',effectsII:{income:4},effectsIII:{income:6},costII:{emeralds:300,growth:12},costIII:{emeralds:450,growth:18},slotsII:2,slotsIII:3}]}
  ],
  companies:[
    {name:'Westwatch Guard',dimension:overworld,x:10,z:4,role:'line',order:'hold',composition:'infantry',strength:8,
      doctrine:'Border Guard',ledgerEquipped:true,canRefit:true,slots,hero:'Marek',heroTrait:'Guardian',veteranRank:'Seasoned',veteranLevel:2,veteranExperience:70},
    {name:'Cinder Scouts',dimension:nether,x:-32,z:48,role:'scout',order:'patrol',composition:'ranged',strength:5,
      doctrine:'Pathfinders',ledgerEquipped:true,canRefit:false,slots:slots.slice(0,5),veteranRank:'Recruit',veteranLevel:1,veteranExperience:18}
  ],
  worldStandings164:[{name:'Ironvale',holdings:6,field:48,treasury:1200},{name:'Redmarch',holdings:4,field:52,treasury:540}]
};
const realm={name:'Ironvale',treasury:1200,income:85,upkeep:48,netIncome:37,holdings:6,companies:3,cap:6,power:62,
  garrison:24,ai:true,trends:{treasury:37},economyObjectives:['Maintain treasury reserve','Expand the iron road'],
  economyHistory:['Treasury grew by 37 emeralds','Road to Millbrook surveyed'],militaryObjectives:['Hold the northern pass'],
  militaryHistory:['Western company returned to Ironvale'],politicsObjectives:['Renew the border treaty'],
  politicsHistory:['Envoy arrived from Westreach'],identityDetails:['Border keepers'],identityEffects:['Watchful patrols'],
  identitySummary:['Frontier Realm · Watchful'],garrisons:['Ironvale Keep · 10 soldiers'],
  relations:[{name:'Redmarch',score:-24,recentDelta:-2}]};
const discovered=['Envoy at Ironvale','The sealed pass','A debt paid','The Ash Road','Survey at Millbrook','Cinder Gate sighted',
  'Treaty at Westwatch','Redmarch scouts','The broken milestone','A road reopened'];
export const ledgerSampleReads={
  '/api/catalog':{playerTraits:traits},
  '/api/doctrines':{'Border Guard':slots.map(item=>({item,fieldRole:'line'})),Pathfinders:slots.slice(0,5).map(item=>({item,fieldRole:'scout'}))},
  '/api/admin/state':{simulationEnabled:true,kingdoms:[realm]},
  '/api/chronicle':{totalRenown:85,totalNotoriety:12,entries:discovered.map((title,i)=>({
    title,category:i%2?'Discovery':'Diplomacy',day:i+3,detail:title+' was entered in the Westreach records after an eyewitness report.',
    source:'Council dispatch',heardIn:i%2?'Westwatch':'Ironvale'
  })),renownRegions:[{kingdom:'Ironvale',title:'Familiar Face',tier:'Known',score:42,notoriety:3},
    {kingdom:'Redmarch',title:'Border Raider',tier:'Watched',score:4,notoriety:9}]}
};

export const workshopSample={
  kingdoms:[{name:'Ironvale',culture:'borderfolk',primaryType:'frontier',secondaryType:'trade',personality:'watchful',
    treasury:1200,holdings:6,regiments:['Ironvale Watch'],companyTemplates:{},
    companies:[{id:'Ironvale Watch',composition:'MILITIA',strength:8,order:'Hold',deployed:false,
      roster:slots.map((item,index)=>index<8?item:'')}],ai:true}],
  cultures:['borderfolk','highlanders'],unitItems:[soldier],compositions:['INFANTRY','MILITIA'],
  primary:traits.primary,secondary:traits.secondary,personalities:traits.personality,
  defaultRosters:{INFANTRY:[soldier],MILITIA:[soldier]},drafts:{},companyPresets:{},unitPresets:{},
  equipment:{mainHand:[],offHand:[],head:[],chest:[],legs:[],feet:[],buffs:['NONE']}
};
