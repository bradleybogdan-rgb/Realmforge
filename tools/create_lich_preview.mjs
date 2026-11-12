/** Export the same Ossuary renderer the mod uses with an unsaved example character. */
import fs from 'node:fs/promises';
import path from 'node:path';
import {fileURLToPath} from 'node:url';

const project=path.resolve(path.dirname(fileURLToPath(import.meta.url)),'..');
const web=path.join(project,'src/main/resources/assets/bannerclaim/web-ledger');
const output=path.resolve(process.argv[2]||'Realmforge_Lich_Preview.html');
const read=file=>fs.readFile(path.join(web,file),'utf8');
const [base,style,script,design,art,objects]=await Promise.all([
  read('ledger.css'),read('lich-ledger.css'),read('lich-ledger.js'),read('../lich/design.json'),
  fs.readFile(path.join(web,'calling-art/ossuary-plinths.png')),
  fs.readFile(path.join(web,'calling-art/ossuary-objects.png'))
]);
const soundNames=['ambience','unlock','telekinesis','wheel',...Array.from({length:6},(_,i)=>'pickup-'+(i+1))];
const audio=Object.fromEntries(await Promise.all(soundNames.map(async name=>[name,'data:audio/ogg;base64,'+
  (await fs.readFile(path.join(web,'ossuary-audio',name+'.ogg'))).toString('base64')])));
const state={
  primary:'lich',ascendancy:'',finish:'verdigris',coherence:78,echoes:[8,7,6],reserve:1,ink:12,inscriptions:6,returns:1,
  owned:['lich_ossuary','lich_epitaph','lich_seal','lich_exchange','lich_unmoor'],
  modulations:{ossuary:2},ranks:{ossuary:[1,0,0,0,0,0]},fieldState:'Tether stable',looseEchoes:0,
  vessel:{dimension:'minecraft:overworld',x:112,y:-26,z:304,nearby:true,intact:true},
  shelf:[{name:'Heart of the Sea',effect:'Recover one extra coherence per pulse near the vessel.'},null],
  offered:{name:'Echo Shard',effect:'Recover one extra grave ink per captured echo.'},
  plinths:[0,1,2,3,4],
  journal:[
    {title:'Fierce echo',text:'A spider’s last impulse was bound to the vessel.'},
    {title:'Inscription',text:'Bell Frame was bound into the armillary.'},
    {title:'Phylactery bound',text:'The tether was sealed beneath the eastern quarry.'}
  ]
};
const preview=`
window.__RF_LICH_PREVIEW=true;
window.__RF_OSSUARY_AUDIO=${JSON.stringify(audio)};
window.__RF_PREVIEW_IMAGES={ossuary:${JSON.stringify('data:image/png;base64,'+art.toString('base64'))},
  ossuaryObjects:${JSON.stringify('data:image/png;base64,'+objects.toString('base64'))}};
let world={lich:${JSON.stringify(state)},lichDesign:${design}};
const content=document.getElementById('page-content');
const activeTab='ascendancy',openCalling='lich',pactCategory='callings';
function E(tag,cls='',text){const node=document.createElement(tag);node.className=cls;if(text!==undefined)node.textContent=String(text);return node;}
function add(node,...children){node.append(...children.filter(child=>child!=null));return node;}
function btn(label,fn,cls=''){const node=E('button','button '+cls,label);node.type='button';node.addEventListener('click',fn);return node;}
function render(){content.replaceChildren(renderLichLedger());}
function ledgerConfirm(text){return Promise.resolve(window.confirm(text));}
async function request(endpoint,data){
  if(endpoint==='/api/state')return world;
  const state=world.lich, {operation,value,choice}=data;
  const catalogue=world.lichDesign;
  switch(operation){
    case 'arrange':
      [state.plinths[2],state.plinths[choice]]=[state.plinths[choice],state.plinths[2]];
      if(!state.circuit)return {message:''};
      state.circuit=null;
      return {message:'Circuit released. The armillary is ready for the new object.'};
    case 'start': {
      const index=catalogue.skills.findIndex(skill=>skill.id===value), kind=(index+choice)%3;
      state.circuit={skill:value,choice,echo:['Fierce','Still','Hollow'][kind],kind,cost:choice?2:1,rings:[2,7,7],target:[1,4,6],aligned:false};
      return {message:'Align the three rotating glyphs with their brass seals.'};
    }
    case 'turn': {
      const circuit=state.circuit, d=value==='cw'?1:value==='ccw'?-1:Number(value);
      const rings=circuit.rings.slice();rings[choice]=(rings[choice]+d+8)%8;
      if(choice===0)rings[1]=(rings[1]+d+8)%8;
      if(choice===2)rings[0]=(rings[0]-d+8)%8;
      state.circuit={...circuit,rings,aligned:rings.every((n,i)=>n===circuit.target[i])};
      return {message:state.circuit.aligned?'Touch the crystal to seal the inscription.':'The gears turn.'};
    }
    case 'seal': {
      const circuit=state.circuit;
      if(!circuit?.aligned)throw Error('The three rings must be aligned.');
      if(circuit.choice)state.modulations[circuit.skill]=circuit.choice;
      else state.owned.push('lich_'+circuit.skill);
      state.echoes[circuit.kind]-=circuit.cost;
      state.ink+=circuit.choice?4:2;
      state.inscriptions++;
      state.circuit=null;
      return {message:'Inscribed in this sample.'};
    }
    case 'cancel': state.circuit=null;break;
    case 'path': state.ascendancy=value;break;
    case 'rank': {
      const ranks=state.ranks[value] ||= [0,0,0,0,0,0];
      state.ink-=++ranks[choice];break;
    }
    case 'finish': state.finish=value;break;
    case 'display':
      if(!state.offered||state.shelf[choice])throw Error('That alcove cannot accept an artifact.');
      state.shelf[choice]=state.offered;state.offered=null;break;
    case 'retrieve':
      state.offered=state.shelf[choice];state.shelf[choice]=null;break;
    case 'reserve': state.echoes=state.echoes.map(n=>n-1);state.reserve++;break;
    case 'anchor': return {message:'The sample already has an intact phylactery.'};
    default: throw Error('This action needs a connected world.');
  }
  return {message:'Sample updated for this session.'};
}
`;
const escapeScript=source=>source.replaceAll('</script','<\\/script');
const html=`<!doctype html>
<html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1">
<title>Realmforge · The Ossuary</title>
<style>${base.replace(/url\([^)]*\)/g,'none')}
${style}
#demo {max-width:1240px;margin:0 auto;padding:16px}
#demo-note {padding:5px 6px 12px;color:#d3ded0;font:13px system-ui,sans-serif}
</style></head>
<body class="lich-ledger-active">
<main id="demo"><div id="demo-note">Ossuary preview · Changes affect this sample character</div>
<article id="paper" class="paper ledger-chapter"><div id="page-content"></div></article></main>
<script>${escapeScript(preview)}</script>
<script>${escapeScript(script)}</script><script>cryptAudio.sync(true);render();</script></body></html>`;
await fs.mkdir(path.dirname(output),{recursive:true});
await fs.writeFile(output,html);
console.log(output);
