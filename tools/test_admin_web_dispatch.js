'use strict';
// Focused browser integration test; no Minecraft runtime required.
const fs=require('fs'),vm=require('vm'),assert=require('assert');
const source=fs.readFileSync(process.argv[2],'utf8');
const requests=[];
let failRefresh=false;
class El {
  constructor(tag='div') {this.tagName=tag;this.children=[];this.className='';this.value='';this.style={setProperty(){}};this.classList={toggle(){}};this.listeners={};this.hidden=false;this.textContent='';}
  append(...els){this.children.push(...els)}
  replaceChildren(...els){this.children=els}
  addEventListener(name,fn){this.listeners[name]=fn}
  setAttribute(){}
}
const ids={};
const document={body:new El(),documentElement:new El(),createElement:t=>new El(t),getElementById:id=>ids[id]??(ids[id]=new El()),querySelectorAll:()=>[]};
const state={player:'Tester',paused:false,canEditFactions:true,ledger:{entries:[]},diplomacy:{displayName:'Tester',kingdoms:[]},companies:[]};
const fetch=async(path,options={})=>{
  if(path==='/api/admin/action'){
    assert.strictEqual(options.method,'POST');
    const body=JSON.parse(options.body);requests.push(body);
    return {ok:true,json:async()=>({message:'Action accepted'})};
  }
  if(path==='/api/admin/state')return failRefresh ? {ok:false,json:async()=>({error:'Simulated snapshot failure'})} : {ok:true,json:async()=>({simulationEnabled:true,kingdoms:[]})};
  if(path==='/api/state')return {ok:true,json:async()=>state};
  if(path==='/api/catalog')return {ok:true,json:async()=>({units:[],primary:[],secondary:[],personalities:[]})};
  return {ok:true,json:async()=>({message:'ok'})};
};
const logger={log:()=>{},warn:()=>{},error:()=>{}};
const ctx=vm.createContext({document,window:{confirm:()=>true},localStorage:{getItem:()=>null,setItem(){}},fetch,location:{hash:'#testtoken'},console:logger,Math,Number,String,JSON,decodeURIComponent,Promise,setTimeout,URLSearchParams});
vm.runInContext(source,ctx);
(async()=>{
  // Each of these previously shared one error-producing numeric parser.
  const normal=['quickstart','simulation','force_cycle','toggle_ai','refresh','cycle_primary','cycle_secondary','cycle_personality','debug_record_start','debug_record_stop','debug_dump','debug_sim_cancel','debug_sim_status','cmd:Kingdom debug','cmd:Expand outpost'];
  for(const action of normal)await vm.runInContext(`sendAdmin(${JSON.stringify(action)},'Khazrad')`,ctx);
  for(const body of requests){assert.strictEqual(body.index,0,`${body.action} sent a nonzero index`);assert.strictEqual(typeof body.argument,'string');}
  assert.strictEqual(requests.length,normal.length);
  await vm.runInContext("sendAdmin('upgrade_holding','Khazrad',3)",ctx);
  assert.strictEqual(requests.at(-1).index,3);
  await vm.runInContext("sendAdmin('upgrade_garrison','Khazrad','')",ctx);
  assert.strictEqual(requests.at(-1).index,0);
  failRefresh=true;
  await vm.runInContext("sendAdmin('simulation')",ctx);
  assert(ids.status.textContent.includes('Dashboard refresh failed'));
  assert(!ids.status.textContent.includes('Admin simulation failed'));
  console.log('PASS: '+requests.length+' admin operations send numeric indices; refresh errors are distinct from command errors.');
})().catch(e=>{console.error(e);process.exitCode=1});
