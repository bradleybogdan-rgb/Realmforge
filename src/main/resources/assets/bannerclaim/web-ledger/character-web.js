'use strict';

const characterWeb = { room:1, selected:0, planned:new Set(), mastery:'', directory:false };
const characterWebLimit = 20;
const characterWebTiers = [[0],[1,2],[3,4,5],[6,7,8,9],[10,11,12,13],[14,15,16,17],[18,19]];
const characterWebLinks = [
  [0,1],[0,2],[1,3],[1,4],[2,4],[2,5],[3,6],[3,7],[4,7],[4,8],[5,8],[5,9],
  [6,10],[7,10],[7,11],[8,11],[8,12],[9,12],[9,13],[10,14],[10,15],[11,15],
  [12,16],[13,16],[13,17],[15,16],[14,18],[15,18],[16,19],[17,19],
];
const characterWebNodes = characterWebDesign.branches.flatMap(([branch,color,entries],sector) =>
  entries.map(([name,effect],index)=>({
    id:sector*20+index, sector, index, branch, color, name, effect,
    kind:index>=18?'Keystone':[3,5,10,13,15,16].includes(index)?'Notable':'Passive',
  }))
);
const characterWebOrigin = characterWebNodes.length;
const characterWebEdges = characterWebDesign.branches.flatMap((_,sector)=>{
  const base=sector*20,next=(sector+1)%characterWebDesign.branches.length*20;
  return [[characterWebOrigin,base],...characterWebLinks.map(([a,b])=>[base+a,base+b]),[base+13,next+10]];
});
const characterWebNeighbors=Array.from({length:characterWebOrigin+1},()=>[]);
for(const [a,b] of characterWebEdges){
  characterWebNeighbors[a].push(b);
  characterWebNeighbors[b].push(a);
}

function characterWebPath(target, allocated) {
  if(allocated.has(target))return [];
  const queue=[characterWebOrigin,...allocated];
  const previous=new Map(queue.map(id=>[id,null]));
  for(const id of queue){
    for(const next of characterWebNeighbors[id]){
      if(previous.has(next))continue;
      previous.set(next,id);
      if(next===target){
        const path=[];
        for(let current=next;previous.get(current)!==null;current=previous.get(current))path.push(current);
        return path.reverse();
      }
      queue.push(next);
    }
  }
  return [];
}

function characterWebConnected(allocated) {
  const queue=[characterWebOrigin],seen=new Set(queue);
  for(const id of queue){
    for(const next of characterWebNeighbors[id]){
      if(allocated.has(next)&&!seen.has(next)){seen.add(next);queue.push(next);}
    }
  }
  return seen.size===allocated.size+1;
}

// Artwork coordinates are measured against the 2172×724 cutaway master.
const characterWebPainting = {
  size:[2172,724], stone:[1068,302.5,246],
  hall:[208,207,276,226], temple:[1720,177,332,289], rift:[1536,139,96,451],
};
const characterWebColors={martial:'#f0a596',civic:'#b4d8ed',craft:'#edcd91',arcane:'#dbc9f7',wild:'#a8d4aa'};

function characterWebSvg(tag,attrs={},text='') {
  const node=document.createElementNS('http://www.w3.org/2000/svg',tag);
  for(const [key,value] of Object.entries(attrs))node.setAttribute(key,value);
  if(text)node.textContent=text;
  return node;
}

function paintCharacterWebWheel(svg,select) {
  const mark=characterWebSvg;
  const group=mark('g');
  const positions=Array.from({length:characterWebOrigin+1},()=>[0,0]);
  const polar=(angle,radius)=>[Math.sin(angle)*radius,-Math.cos(angle)*radius];
  for(const radius of [34,67,100,142])group.append(mark('circle',{r:radius,class:'cw-engraving'}));
  for(const [sector,[name,color]] of characterWebDesign.branches.entries()){
    const theta=sector*Math.PI/5;
    for(const [tier,indices] of characterWebTiers.entries()){
      for(const [column,index] of indices.entries()){
        const angle=theta+(column-(indices.length-1)/2)*(tier<3?.195:.152);
        positions[sector*20+index]=polar(angle,25+16.5*tier);
      }
    }
    const forward=Math.cos(theta)>=0,half=forward?.275:-.275;
    const begin=polar(theta-half,164),end=polar(theta+half,164);
    const id='character-web-branch-'+sector;
    group.append(mark('path',{id,fill:'none',d:'M '+begin.join(' ')+' A 164 164 0 0 '+Number(forward)+' '+end.join(' ')}));
    const label=mark('text',{class:'cw-branch','text-anchor':'middle','dominant-baseline':'central',fill:characterWebColors[color]});
    label.append(mark('textPath',{href:'#'+id,startOffset:'50%'},name));
    group.append(label);
  }
  const planned=new Set([characterWebOrigin,...characterWeb.planned]);
  const route=new Set(characterWebPath(characterWeb.selected,characterWeb.planned));
  const edges=characterWebEdges.map(([a,b])=>[a,b,planned.has(a)&&planned.has(b),route.has(a)&&route.has(b)]);
  edges.sort((a,b)=>Number(a[2])-Number(b[2]));
  for(const [a,b,active,trace] of edges) {
    group.append(mark('line',{x1:positions[a][0],y1:positions[a][1],x2:positions[b][0],y2:positions[b][1],
      class:'cw-connection'+(active?' cw-lit':trace?' cw-trace':'')}));
  }
  for(const node of characterWebNodes){
    const [x,y]=positions[node.id],owned=planned.has(node.id),radius=node.kind==='Keystone'?4.4:node.kind==='Notable'?3.4:2.7;
    const socket=mark('g',{class:'cw-socket'+(owned?' cw-lit':''),transform:'translate('+x+' '+y+')','data-node':node.id});
    const cut=(size,attrs)=>node.kind==='Passive'?mark('circle',{r:size,...attrs}):
      mark('rect',{x:-size,y:-size,width:2*size,height:2*size,transform:node.kind==='Notable'?'rotate(45)':'',...attrs});
    socket.append(cut(radius+1.1,{class:'cw-rim'}),cut(radius,{class:'cw-gem',stroke:characterWebColors[node.color]}),
      mark('circle',{r:radius+2.2,fill:'transparent'}));
    if(node.id===characterWeb.selected)socket.append(mark('circle',{r:8,class:'cw-selected'}));
    socket.addEventListener('click',()=>select(node.id));
    group.append(socket);
  }
  group.append(mark('circle',{r:18,class:'cw-origin'}),mark('text',{class:'cw-origin-label','text-anchor':'middle','dominant-baseline':'central'},'Origin'));
  svg.replaceChildren(group);
}

function renderCharacterWeb() {
  const root=E('section','character-web');
  const frame=E('div','cw-frame');
  const panorama=E('div','cw-panorama');
  const svg=characterWebSvg('svg',{class:'cw-wheel',viewBox:'-194 -194 388 388','aria-hidden':'true'});
  const hall=E('div','cw-tapestry cw-mastery-tapestry'),temple=E('div','cw-tapestry cw-calling-tapestry');
  const rift=E('div','cw-rift'),wash=E('div','cw-rift-wash');
  rift.setAttribute('aria-hidden','true');wash.setAttribute('aria-hidden','true');
  const arrows=E('nav','cw-edges');
  arrows.setAttribute('aria-label','Character Web locations');
  const title=E('h2','cw-title');
  const dock=E('div','cw-dock'),detail=E('div','cw-specialty'),directory=E('div','cw-directory');
  const bar=E('div','cw-tools');
  const statusLabel=E('span','cw-points');
  statusLabel.setAttribute('role','status');
  const allCallings=btn('Calling directory',()=>{
    characterWeb.directory=!characterWeb.directory;
    if(characterWeb.directory&&characterWeb.room!==2)go(2);
    updateDirectory();
    if(characterWeb.directory)directory.scrollIntoView({block:'nearest'});
  });
  const primary=callings.find(entry=>entry.id===world?.ascendancy?.primary);
  add(bar,statusLabel,allCallings,primary?btn('Open '+primary.name,()=>openActualCalling(primary.id)):null);
  add(panorama,svg,hall,temple,rift);
  add(frame,panorama,wash,title,arrows);
  add(root,frame,dock,detail,bar,directory);

  const reduced=matchMedia('(prefers-reduced-motion: reduce)');
  let camera=characterWeb.room,stops=[],moving=false;
  const names=['Natural Mastery','Aptitude Web','Discovered Callings'];

  function openActualCalling(id){
    characterWeb.room=2;
    openCalling=id;
    vampireAtlasOpen=false;
    render();
    content.querySelector('button')?.focus({preventScroll:true});
  }

  function updateDirectory(){
    directory.hidden=!characterWeb.directory;
    allCallings.setAttribute('aria-expanded',String(characterWeb.directory));
    allCallings.textContent=characterWeb.directory?'Hide Calling directory':'Calling directory';
    if(characterWeb.directory&&!directory.childElementCount)renderCallingDirectory(directory);
  }

  function makeFigure(parent,id,label,activate){
    const hotspot=btn('',activate,'cw-figure');hotspot.dataset.figure=id;
    hotspot.setAttribute('aria-label',label);
    hotspot.append(E('span','cw-figure-name',label));
    parent.append(hotspot);
  }
  for(const [id,[name]] of Object.entries(characterWebDesign.masteries)){
    makeFigure(hall,id,name,()=>{characterWeb.mastery=id;updateDetail();});
  }
  for(const [id,label] of characterWebDesign.callings){
    makeFigure(temple,id,label,()=>{
      if(callings.some(entry=>entry.id===id)){openActualCalling(id);return;}
      detail.hidden=false;
      detail.replaceChildren(E('h3','',label),E('p','','This Calling is in development.'));
    });
  }

  function picker(label,options,value,change){
    const wrapper=E('label','cw-field'),input=E('select');
    wrapper.append(E('span','',label),input);
    input.append(...options.map(([id,name])=>new Option(name,id)));
    input.value=value;
    input.addEventListener('change',()=>change(Number(input.value)));
    return wrapper;
  }
  function select(id){
    characterWeb.selected=id;
    updatePlanner();
  }
  function updatePlanner(){
    const node=characterWebNodes[characterWeb.selected];
    const owned=characterWeb.planned.has(node.id),route=characterWebPath(node.id,characterWeb.planned);
    const refund=new Set(characterWeb.planned);refund.delete(node.id);
    const allowed=owned?characterWebConnected(refund):route.length+characterWeb.planned.size<=characterWebLimit;
    const action=btn(owned?'Refund plan point':route.length===1?'Plan aptitude':'Plan route · '+route.length,()=>{
      if(!allowed)return;
      characterWeb.planned=owned?refund:new Set([...characterWeb.planned,...route]);
      updatePlanner();dock.querySelector('.cw-allocate')?.focus({preventScroll:true});
    },'gold cw-allocate');
    action.disabled=!allowed;
    const info=E('div','cw-aptitude');
    const restriction=allowed?'':owned?'Refund dependent aptitudes first.':'This route exceeds the 20-point limit.';
    add(info,E('small','',node.branch+' · '+node.kind),E('strong','',node.name),E('p','',node.effect),
      restriction?E('small','',restriction):null);
    const activeField=document.activeElement.closest('.cw-field');
    const focus=activeField&&dock.contains(activeField)?[...dock.children].indexOf(activeField):-1;
    dock.replaceChildren(
      picker('Branch',characterWebDesign.branches.map(([name],i)=>[i,name]),node.sector,index=>select(index*20)),
      picker('Aptitude',characterWebNodes.filter(n=>n.sector===node.sector).map(n=>[n.id,n.name]),node.id,select),
      info,action);
    if(focus>=0)dock.children[focus]?.querySelector('select')?.focus({preventScroll:true});
    statusLabel.textContent=characterWeb.planned.size+' / '+characterWebLimit+' planned Aptitude points';
    paintCharacterWebWheel(svg,select);
  }
  function updateDetail(){
    detail.hidden=characterWeb.room!==0||!characterWeb.mastery;
    if(detail.hidden)return;
    const [name,domain,signature,tradeoff,trial]=characterWebDesign.masteries[characterWeb.mastery];
    detail.replaceChildren(E('h3','',name),E('small','',domain+' · Mastery concept'),E('p','',signature),
      E('p','',tradeoff),E('p','','Trial · '+trial));
  }
  function put(node,x,y,w,h){Object.assign(node.style,{left:x+'px',top:y+'px',width:w+'px',height:h+'px'});}
  function layout(){
    const width=frame.clientWidth,height=frame.clientHeight;
    if(!width||!height)return;
    const art=characterWebPainting,scale=Math.min(height/art.size[1],width/(art.stone[2]*2.1));
    const imageW=art.size[0]*scale,imageH=art.size[1]*scale;
    const [cx,cy,radius]=art.stone.map(n=>n*scale);
    put(panorama,0,0,imageW,imageH);
    put(svg,cx-radius,cy-radius,2*radius,2*radius);
    for(const [node,rect] of [[hall,art.hall],[temple,art.temple],[rift,art.rift]])put(node,...rect.map(n=>n*scale));
    const clamp=(x,min,max)=>Math.max(min,Math.min(max,x));
    function roomStop(rect,left,right) {
      const zoom=Math.min(1.18,Math.max(1,width/(right-left)));
      const w=width/zoom,h=height/zoom;
      const x=left===0?Math.max(left,right-w):Math.min(left,right-w);
      return {x:w>right-left?x:clamp((rect[0]+rect[2]/2)*scale-w/2,left,right-w),
        y:clamp((rect[1]+rect[3]/2)*scale-h*.46,0,Math.max(0,imageH-h)),zoom};
    }
    const gap=22*scale;
    stops=[roomStop(art.hall,0,cx-radius-gap),{x:cx-width/2,y:0,zoom:1},
      roomStop(art.temple,cx+radius+gap,imageW)];
    place(camera);
  }
  function place(position){
    camera=position;
    if(stops.length!==3)return;
    const index=Math.min(1,Math.floor(position)),a=stops[index],b=stops[index+1];
    const lerp=key=>a[key]+(b[key]-a[key])*(position-index);
    const zoom=lerp('zoom'),x=lerp('x'),y=lerp('y');
    panorama.style.transform='translate('+(-x*zoom)+'px,'+(-y*zoom)+'px) scale('+zoom+')';
    const aperture=rift.offsetLeft+rift.offsetWidth/2;
    const fraction=(aperture-x)*zoom/Math.max(1,frame.clientWidth);
    wash.style.opacity=moving?Math.max(0,1-Math.abs(.5-fraction)*5)*.62:0;
  }
  function syncRoom(){
    const room=characterWeb.room;
    title.textContent=names[room];
    dock.inert=room!==1||moving;
    hall.inert=moving||room!==0;
    temple.inert=moving||room!==2;
    svg.style.pointerEvents=room===1&&!moving?'':'none';
    frame.toggleAttribute('data-moving',moving);
    arrows.replaceChildren(...(room===1?[[0,'left'],[2,'right']]:[[1,room===0?'right':'left']]).map(([to,side])=>{
      const arrow=btn('',()=>go(to),'cw-edge');
      arrow.dataset.side=side;
      arrow.setAttribute('aria-label',names[to]);
      const label=E('span','cw-edge-label');
      const glyph=E('b','',side==='left'?'←':'→');glyph.setAttribute('aria-hidden','true');
      label.append(glyph,document.createTextNode(names[to]));
      arrow.append(label);
      return arrow;
    }));
    updateDetail();
    updateDirectory();
  }
  function go(room){
    if(moving||room===characterWeb.room)return;
    const from=camera;
    characterWeb.room=room;
    if(reduced.matches){place(room);syncRoom();title.focus({preventScroll:true});return;}
    moving=true;syncRoom();
    const start=performance.now();
    function step(now){
      if(!root.isConnected)return;
      const t=Math.min(1,(now-start)/1210),eased=t*t*(3-2*t);
      place(from+(room-from)*eased);
      if(t<1)requestAnimationFrame(step);
      else {moving=false;place(room);syncRoom();title.focus({preventScroll:true});}
    }
    requestAnimationFrame(step);
  }
  title.tabIndex=-1;
  updatePlanner();syncRoom();
  const observer=new ResizeObserver(layout);
  observer.observe(frame);
  // The Ledger replaces its chapter on refresh, so each detached scene releases its observer.
  const removal=new MutationObserver(()=>{
    if(!root.isConnected){observer.disconnect();removal.disconnect();}
  });
  removal.observe(content,{childList:true});
  return root;
}
