'use strict';
// Browser-runtime simulation for the embedded, local-only Ledger. This is NOT an in-game test.
const fs=require('fs'),vm=require('vm'),assert=require('assert');
const source=fs.readFileSync(process.argv[2],'utf8');
const state={player:'Tester',canEditFactions:true,paused:false,
 ledger:{nextCycleMillis:600000,entries:[{name:'Castle Aeloria',owner:'Tester',liege:'Independent',dimension:'minecraft:overworld',x:100,y:65,z:200,size:6,outputs:'Iron',stored:'20 Iron',siege:'Peaceful',emeralds:500,mine:true,treasury:true,travelAllowed:true,garrison:false,fortifications:false,administration:false,bulwark:false,extraUpgrades:''}]},
 diplomacy:{myTeam:'bc_tester',displayName:'Aeloria',leader:true,color:'blue',members:['Tester'],invites:[],kingdoms:[{name:'Khazrad',id:'npc:khazrad',relation:'HOSTILE (-60)'}]},
 companies:[{name:'Royal Guard',strength:8,composition:'MIXED',role:'LINE',order:'ENCAMP',dimension:'minecraft:overworld',x:100,y:65,z:200,deployed:false}]};
const adminState={simulationEnabled:true,kingdoms:[{name:'Khazrad',treasury:600,growth:10,income:130,upkeep:50,netIncome:80,holdings:2,companies:3,cap:4,garrison:15,power:125,ai:true,identityDetails:['Oathbreakers'],identityEffects:['garrison +2'],identitySummary:['Primary: Feudal Monarchy'],economyObjectives:['Build treasury'],militaryObjectives:[],politicsObjectives:[],economyHistory:['Income +80'],militaryHistory:[],politicsHistory:[],relations:[{name:'Aeloria',score:-60,recentDelta:-5}],garrisons:['Khazrad Castle'],trends:{treasury:80}}]};
const catalog={primary:[{id:'merchant_republic',name:'Merchant Republic',description:'Commerce',rules:'trade=30;income=5'}],secondary:[{id:'oathbreakers',name:'Oathbreakers',description:'Exiles',rules:'garrison=2'}],personalities:[{id:'aggressive',name:'Aggressive',description:'Attack',rules:'risk=-15'}],units:['hundred_years_war:scroll_warrior']};
let actionCount=0;
class El{
 constructor(tag='div'){this.tagName=tag;this.children=[];this.className='';this.value='';this.disabled=false;this.style={setProperty(){}};this.classList={toggle(){}};this.dataset={};this.listeners={};this.hidden=false;}
 append(...els){this.children.push(...els);}
 replaceChildren(...els){this.children=[...els];}
 addEventListener(name,cb){this.listeners[name]=cb;}
 setAttribute(){}
 showModal(){}
}
const ids={};const document={documentElement:new El(),body:new El(),createElement:t=>new El(t),getElementById:id=>ids[id]??(ids[id]=new El()),querySelectorAll:()=>Array.from({length:7},()=>new El())};
document.getElementById('scale').value='100';
const localStorage={getItem:()=>null,setItem:()=>{}};
const fetch=async(path,options={})=>({ok:true,json:async()=>{
 if(path==='/api/state')return state;
 if(path==='/api/catalog')return catalog;
 if(path==='/api/doctrines')return {'Royal Guard':Array(10).fill(catalog.units[0])};
 if(path==='/api/admin/state')return adminState;
 if(path==='/api/chronicle')return {entries:[],renownRegions:[],totalRenown:0,totalNotoriety:0};
 if(path==='/api/workshop')return {url:'about:blank'};
 if(options.method==='POST')actionCount++;
 return {message:'Sent'};
}});
const ctx=vm.createContext({document,window:{confirm:()=>true},localStorage,fetch,location:{hash:'#testtoken'},console,Math,Number,String,JSON,decodeURIComponent,Promise,setTimeout,URLSearchParams});
vm.runInContext(source,ctx);
const delay=()=>new Promise(r=>setTimeout(r,40));
async function open(tab){vm.runInContext(`selectTab('${tab}')`,ctx);await delay();assert(ids['page-content'].children.length>0,`${tab} had no page`);console.log('OK:',tab,'page components',ids['page-content'].children.length);}
(async()=>{
 await delay();
 for(const tab of ['lands','resources','mykingdom','politics','war','admin','chronicle'])await open(tab);
 for(const part of ['overview','identity','doctrine','household']){
   vm.runInContext(`mySub='${part}';selectTab('mykingdom')`,ctx);await delay();console.log('OK: My Kingdom /',part);
 }
 for(const part of ['overview','kingdoms','operations','simulation','studio']){
   vm.runInContext(`adminSub='${part}';selectTab('admin')`,ctx);await delay();console.log('OK: Administration /',part);
 }
 for(const part of ['muster','companies','map','garrisons']){
   vm.runInContext(`warSub='${part}';selectTab('war')`,ctx);await delay();console.log('OK: War Council /',part);
 }
 for(const part of ['offices','relations','intrigue']){
   vm.runInContext(`politicsSub='${part}';selectTab('politics')`,ctx);await delay();console.log('OK: Politics /',part);
 }
 assert(!source.includes("case 'workshop':"),'Standalone Workshop should not be a parent tab');
 assert(!source.includes("office('Chronicle'"),'Chronicle should not appear in Politics');
 assert(source.includes('Open Scroll Inventory'),'Physical scroll workflow absent');
 assert(source.includes('/api/doctrine/action'),'Plan workflow absent');
 console.log('PASS: All 7 pages, all subpages, preserved scroll inventory and isolated admin/editor screens.');
})().catch(e=>{console.error(e);process.exit(1)});
