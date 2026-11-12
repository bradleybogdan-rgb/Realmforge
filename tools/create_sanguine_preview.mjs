/** Export the actual Atlas renderer as a self-contained, read-only HTML preview. */
import fs from 'node:fs/promises';
import path from 'node:path';
import vm from 'node:vm';
import {fileURLToPath} from 'node:url';
import {ledgerSample,ledgerSampleReads,workshopSample} from './ledger-preview-data.mjs';
const project=path.resolve(path.dirname(fileURLToPath(import.meta.url)),'..');
const web=path.join(project,'src/main/resources/assets/bannerclaim/web-ledger');
const output=process.argv[2]?path.resolve(process.argv[2]):path.join(project,'Sanguine_Atlas_Preview.html');
const read=name=>fs.readFile(path.join(web,name),'utf8');
let [html,ledgerCss,atlasCss,atlasJs,ledgerJs]=await Promise.all(['index.html','ledger.css','bloodweb-v2.css','bloodweb-v2.js','ledger.js'].map(read));
const effectsJs=await read('atlas-effects.js'),flowDataJs=await read('atlas-flow-data.js');
const [faithJs,faithCss]=await Promise.all(['faith.js','faith.css'].map(read));
const [callingsJs,callingsCss]=await Promise.all(['callings.js','callings.css'].map(read));
const [experienceJs,experienceCss]=await Promise.all(['ledger-experience.js','ledger-experience.css'].map(read));
const [moonJs,moonCss]=await Promise.all(['moon-ledger.js','moon-ledger.css'].map(read));
const [lichJs,lichCss]=await Promise.all(['lich-ledger.js','lich-ledger.css'].map(read));
const ossuaryAudio=Object.fromEntries(await Promise.all(
  ['ambience','unlock','telekinesis','wheel',...Array.from({length:6},(_,i)=>'pickup-'+(i+1))].map(async name=>
    [name,'data:audio/ogg;base64,'+(await fs.readFile(path.join(web,'ossuary-audio',name+'.ogg'))).toString('base64')])
));
const lichDesign=JSON.parse(await read('../lich/design.json'));
const lich={primary:'vampire',ascendancy:'',finish:'verdigris',coherence:56,echoes:[0,0,0],reserve:0,ink:0,
  owned:[],modulations:{},ranks:{},journal:[],fieldState:'No vessel bound'};
const lycanDesign=JSON.parse(await read('../lycanthrope/design.json'));
const lycanthrope={primary:'vampire',ascendancy:'',lineage:'',coat:'pine',phaseIndex:4,night:true,form:0,
  stamina:100,marks:0,rites:0,owned:[],modulations:{},ranks:{},range:[],signs:[],journal:[]};
const startInFaith=process.argv.includes('--faith');
const fullLedger=process.argv.includes('--ledger');
ledgerJs=ledgerJs.replace('const sessionToken = decodeURIComponent(location.hash.substring(1));',"const sessionToken = 'offline-preview';");
ledgerJs=ledgerJs.replaceAll('Connected to your world','Offline design preview · Sample character · Purchases disabled');
const context={window:{}};vm.runInNewContext(atlasJs.slice(0,atlasJs.indexOf('\n')),context);
const aliases={hunt_mark:'target_pounce',blood_scent:'heartbeat_tracking',graveguard:'living_shield'};
const asset=async name=>'data:image/png;base64,'+(await fs.readFile(path.join(web,'ascendancy',name))).toString('base64');
const images={moonConstellations:'data:image/png;base64,'+(await fs.readFile(path.join(web,'calling-art/moon-constellations-outline.png'))).toString('base64'),moonRites:'data:image/png;base64,'+(await fs.readFile(path.join(web,'calling-art/moon-rites.png'))).toString('base64'),moon:'data:image/png;base64,'+(await fs.readFile(path.join(web,'calling-art/moonrange.png'))).toString('base64')};
for(const kind of ['faith','calling','ledger']){
  const art=path.join(web,kind+'-art');
  const files=(await fs.readdir(art)).filter(file=>file.endsWith('.jpg'));
  images[kind]=Object.fromEntries(await Promise.all(files.map(async file=>
    [file,'data:image/jpeg;base64,'+(await fs.readFile(path.join(art,file))).toString('base64')])));
}
images.heart=await asset('vampire_heart_origin.png');
images.ossuary='data:image/png;base64,'+(await fs.readFile(path.join(web,'calling-art/ossuary-plinths.png'))).toString('base64');
images.ossuaryObjects='data:image/png;base64,'+(await fs.readFile(path.join(web,'calling-art/ossuary-objects.png'))).toString('base64');
images.heartBed=await asset('vampire_heart_vascular_bed.png');
images.veinTiles={};for(const file of ['crimson_decay_core_6k.png',...['nightstalker','blood_sovereign','dreadlord','crimson_alchemist','sanguine_oracle'].map(id=>'crimson_decay_'+id+'.png')])images.veinTiles[file]=await asset(file);
atlasJs=atlasJs.replaceAll("'./ascendancy/vampire_heart_origin.png'",'window.__RF_PREVIEW_IMAGES.heart');
atlasJs=atlasJs.replaceAll("'./ascendancy/vampire_heart_vascular_bed.png'",'window.__RF_PREVIEW_IMAGES.heartBed');
atlasJs=atlasJs.replace(/^const bw2VeinImage=.*$/m,'const bw2VeinImage=file=>window.__RF_PREVIEW_IMAGES.veinTiles[file];');
atlasCss=atlasCss.replace("'./ascendancy/vampire_ascendancy_background.png'",JSON.stringify(await asset('vampire_ascendancy_background.png')));
// Unused legacy panels have external art. The active Atlas has its own inline artwork.
ledgerCss=ledgerCss.replace(/url\([^)]*\)/g,'none');
const mock={lycanDesign,lycanthrope,diplomacy:{displayName:startInFaith?'OFFLINE FAITH PREVIEW':'OFFLINE PACTS PREVIEW'},ledger:{entries:[]},canEditFactions:false,player:'Preview',ascendancy:{primary:'vampire',blood:78,bloodState:'Sated',bloodlineRank:8,bloodlineExperience:28,bloodlineNext:44,points:7,archetype:'',unlocked:['predators_leap','mod_predators_leap__wall_latch','aug_predators_leap__tempo_1','aug_predators_leap__tempo_2','aug_predators_leap__reach_1'],nodes:[]}};
const safeScript=text=>text.replaceAll('</script','<\\/script');
const readApis=fullLedger?{'/api/state':{...mock,...ledgerSample},...ledgerSampleReads}:{'/api/state':mock};
Object.assign(readApis['/api/state'],{lichDesign,lich});
let heraldryJs='',heraldryCss='';
if(fullLedger){
  [heraldryJs,heraldryCss]=await Promise.all(['heraldry-studio.js','heraldry-studio.css'].map(read));
  const art=path.join(web,'../textures/heraldry_studio');
  images.heraldry={};
  for(const kind of ['fabric','trim','hardware/poles','hardware/hangers','hardware/finials','stamps']){
    const files=(await fs.readdir(path.join(art,kind))).filter(file=>file.endsWith('.png'));
    for(const file of kind==='stamps'?files.slice(0,32):files){
      images.heraldry[kind+'/'+file]='data:image/png;base64,'+(await fs.readFile(path.join(art,kind,file))).toString('base64');
    }
  }
  heraldryJs=heraldryJs.replace(/const url=.*$/m,
    'const url=(kind,name)=>window.__RF_PREVIEW_IMAGES.heraldry[kind+"/"+name+".png"]||"data:image/gif;base64,R0lGODlhAQABAIAAAAAAAP///yH5BAEAAAAALAAAAAABAAEAAAIBRAA7";');
  const workshop=path.join(web,'../faction-editor');
  const [document,style,script]=await Promise.all(['index.html','style.css','app.js'].map(name=>fs.readFile(path.join(workshop,name),'utf8')));
  const offlineWorkshop=script.replace("const token=window.location.hash.slice(1);","const token='offline-preview';")
    .replace("if(token)history.replaceState(null,'',location.pathname);","");
  const frame=document.replace('<link rel="stylesheet" href="/style.css">',()=>'<style>'+style+'</style>')
    .replace('<script src="/app.js" defer></script>',()=>'<script>'+safeScript('window.fetch=async (path,opts)=>new Response(JSON.stringify(opts?.method==="POST"?{error:"Read-only preview"}:'+JSON.stringify(workshopSample)+'),{status:opts?.method==="POST"?403:200});'+offlineWorkshop)+'</script>');
  readApis['/api/workshop']={url:'data:text/html;charset=utf-8;base64,'+Buffer.from(frame).toString('base64')};
}
const init='window.__RF_PREVIEW_IMAGES='+JSON.stringify(images)+';window.__RF_OSSUARY_AUDIO='+JSON.stringify(ossuaryAudio)+';const previewApis='+JSON.stringify(readApis)+';'+
  'window.fetch=async (path,opts)=>{const key=String(path);const ok=key==="/api/ready"||opts?.method!=="POST"&&Object.hasOwn(previewApis,key);return new Response(JSON.stringify(ok?previewApis[key]||{}:{error:"This action requires the connected Minecraft world."}),{status:ok?200:403,headers:{"Content-Type":"application/json"}});};';
const entry=fullLedger?'':'window.addEventListener("load",()=>{'+(startInFaith?'pactCategory="faith";':'')+
  'document.querySelector("[data-tab=ascendancy]").click();});';
html=html.replace('<title>Banner Claims · Kingdom Ledger</title>',fullLedger?'<title>Realmforge · Kingdom Ledger Preview</title>':startInFaith?'<title>Realmforge · Faith Preview</title>':'<title>Realmforge · Callings Preview</title>')
  .replace('<link rel="stylesheet" href="ledger.css">','<style>'+ledgerCss+'</style>')
  .replace('<link rel="stylesheet" href="bloodweb-v2.css">','<style>'+atlasCss+'</style>')
  .replace('<link rel="stylesheet" href="heraldry-studio.css">',()=>heraldryCss?'<style>'+heraldryCss+'</style>':'')
  .replace('<link rel="stylesheet" href="faith.css">',()=>'<style>'+faithCss+'</style>')
  .replace('<link rel="stylesheet" href="callings.css">',()=>'<style>'+callingsCss+'</style>')
  .replace('<link rel="stylesheet" href="ledger-experience.css">',()=>'<style>'+experienceCss+'</style>')
  .replace('<script src="bloodweb-v2.js" defer></script>','')
  .replace('<script src="atlas-flow-data.js" defer></script>','')
  .replace('<script src="atlas-effects.js" defer></script>','')
  .replace('<script src="heraldry-studio.js" defer></script>','')
  .replace('<link rel="stylesheet" href="moon-ledger.css">',()=>'<style>'+moonCss+'</style>')
  .replace('<link rel="stylesheet" href="lich-ledger.css">',()=>'<style>'+lichCss+'</style>')
  .replace('<script src="lich-ledger.js" defer></script>','')
  .replace('<script src="moon-ledger.js" defer></script>','')
  .replace('<script src="ledger.js" defer></script>','')
  .replace('<script src="faith.js" defer></script>','')
  .replace('<script src="callings.js" defer></script>','')
  .replace('<script src="ledger-experience.js" defer></script>','')
  .replace('</body>',()=>[init,flowDataJs,effectsJs,atlasJs,heraldryJs,faithJs,callingsJs,experienceJs,moonJs,lichJs,ledgerJs,entry].map(script=>'<script>'+safeScript(script)+'</script>').join('')+'</body>');
await fs.mkdir(path.dirname(output),{recursive:true});await fs.writeFile(output,html);
console.log('Read-only preview: '+output);
