'use strict';

const ledgerChapters={
  mykingdom:{mark:'⚜',tone:'moss',art:()=>mySub==='holdings'?'lands':'mykingdom'},
  politics:{mark:'⚔',tone:'indigo',art:()=>politicsSub==='war'?'war':'politics'},
  ascendancy:{mark:'✶',tone:'amber',folder:'faith',art:()=> 'flame-patron'},
  chronicle:{mark:'✧',tone:'plum',art:()=> 'chronicle',count:()=>chronicleData&&[(chronicleData.entries||[]).length,'recorded discoveries']},
  admin:{mark:'✥',tone:'slate',art:()=> 'admin',count:()=>adminData&&[(adminData.kingdoms||[]).length,'NPC kingdoms']}
};

function renderLedgerChapter(tab){
  const chapter=tab==='ascendancy'&&vampireAtlasOpen?null:ledgerChapters[tab];
  const paper=byId('paper');
  const header=paper.querySelector('.paper-header');
  const seal=header.querySelector('.seal');
  let image=header.querySelector('.ledger-chapter-art');
  header.querySelector('.ledger-chapter-count')?.remove();
  paper.classList.toggle('ledger-chapter',Boolean(chapter));
  if(!chapter){
    image?.remove();
    delete document.body.dataset.ledgerTheme;
    document.body.style.removeProperty('--chapter-image');
    seal.textContent='✥';
    return;
  }
  document.body.dataset.ledgerTheme=chapter.tone;
  seal.textContent=chapter.mark;
  const name=chapter.art()+'.jpg';
  const folder=chapter.folder||'ledger';
  if(image?.dataset.art!==name){
    image?.remove();
    image=E('img','ledger-chapter-art');
    image.dataset.art=name;
    image.src=window.__RF_PREVIEW_IMAGES?.[folder]?.[name]||'./'+folder+'-art/'+name;
    image.alt='';
    image.decoding='async';
    header.prepend(image);
    document.body.style.setProperty('--chapter-image','url("'+image.src+'")');
  }
  const count=world&&chapter.count?.();
  if(count)pageDescription.after(E('span','ledger-chapter-count',safeNumber(count[0])+' '+count[1]));
}

function recordSearch(caption,searchables){
  const filter=E('input','search');
  filter.type='search';
  filter.placeholder=caption;
  filter.setAttribute('aria-label',caption);
  const feedback=E('span','ledger-search-feedback');
  feedback.setAttribute('role','status');
  const toolbar=E('div','ledger-record-search');
  add(toolbar,filter,feedback);
  filter.addEventListener('input',()=>{
    const query=filter.value.trim().toLowerCase();
    let shown=0;
    for(const [element,text] of searchables){
      element.hidden=!text.toLowerCase().includes(query);
      if(!element.hidden)shown++;
    }
    feedback.textContent=query?shown+' of '+searchables.length:'';
  });
  return toolbar;
}

function bindPreviewBanner(nameInput,colorSelect,fallback){
  const preview=E('div','ledger-banner-preview');
  const crest=E('span','ledger-banner-crest','⚜');
  crest.setAttribute('aria-hidden','true');
  const copy=E('div');
  const name=E('strong');
  const color=E('small');
  add(copy,name,color);
  add(preview,crest,copy);
  const colors={white:'#e2ded2',gray:'#aaa7a0',dark_gray:'#79777b',black:'#605863',red:'#f58080',dark_red:'#d76a72',
    gold:'#efb650',yellow:'#f3de7a',green:'#9fda7d',dark_green:'#70bd8c',aqua:'#85e4df',dark_aqua:'#68c2c3',
    blue:'#9cb9ff',dark_blue:'#839dec',light_purple:'#eda7e8',dark_purple:'#c39bef'};
  const draw=()=>{
    name.textContent=nameInput.value.trim()||fallback;
    color.textContent=pretty(colorSelect.value)+' · Identity preview';
    preview.style.setProperty('--banner-color',colors[colorSelect.value]||colors.white);
  };
  nameInput.addEventListener('input',draw);
  colorSelect.addEventListener('change',draw);
  draw();
  return preview;
}

function ledgerArchive(entries){
  const root=E('div','ledger-archive');
  const tools=E('div','ledger-archive-tools');
  const search=E('input','search');
  search.type='search';
  search.placeholder='Search discoveries';
  search.setAttribute('aria-label','Search discoveries');
  const categories=[...new Set(entries.map(entry=>entry.category||'Other'))].sort();
  const category=selectField('Record category',['',...categories],'',value=>value||'All categories');
  const list=E('div','ledger-archive-list');
  const reader=E('article','ledger-archive-reader');
  reader.setAttribute('aria-live','polite');
  const count=E('span','count');
  const controls=E('div','button-group');
  const prev=btn('Previous records',()=>{page--;draw();prev.focus();},'secondary compact');
  const next=btn('Next records',()=>{page++;draw();next.focus();},'secondary compact');
  const ordered=[...entries].reverse();
  let page=0, selected=null;
  const size=8;

  function draw(){
    const query=search.value.trim().toLowerCase();
    const matching=ordered.filter(entry=>(!category.select.value||(entry.category||'Other')===category.select.value)
      &&[entry.title,entry.detail,entry.source,entry.heardIn].join(' ').toLowerCase().includes(query));
    const pages=Math.max(1,Math.ceil(matching.length/size));
    page=Math.min(pages-1,Math.max(0,page));
    const slice=matching.slice(page*size,(page+1)*size);
    if(!slice.includes(selected))selected=slice[0]||null;
    list.replaceChildren();
    for(const entry of slice){
      const row=btn('',()=>{selected=entry;draw();list.querySelector('[aria-pressed="true"]')?.focus();},'ledger-record');
      row.setAttribute('aria-pressed',String(entry===selected));
      add(row,E('small','',entry.category+' · Day '+entry.day),E('strong','',entry.title));
      list.append(row);
    }
    reader.replaceChildren();
    if(selected){
      add(reader,E('span','label',selected.category+' · Day '+selected.day),E('h4','',selected.title),
        E('p','ledger-entry-text',selected.detail),E('small','',[selected.source,selected.heardIn].filter(Boolean).join(' · ')));
    }else reader.append(E('p','muted',entries.length?'No records match these filters.':'You have not recorded any discoveries yet.'));
    count.textContent=matching.length+' records · '+(page+1)+' / '+pages;
    prev.disabled=page===0;
    next.disabled=page>=pages-1;
  }

  search.addEventListener('input',()=>{page=0;draw();});
  category.select.addEventListener('change',()=>{page=0;draw();});
  add(tools,search,category.root);
  add(controls,prev,count,next);
  add(root,tools,list,controls,reader);
  draw();
  return root;
}
