/** Exports the in-game Moon Ledger renderer with an interactive, unsaved sample character. */
import fs from 'node:fs/promises';
import path from 'node:path';
import {fileURLToPath} from 'node:url';

const project = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const web = path.join(project, 'src/main/resources/assets/bannerclaim/web-ledger');
const output = path.resolve(process.argv[2] || 'Realmforge_Lycanthrope_Preview.html');
const read = name => fs.readFile(path.join(web, name), 'utf8');
const [base, css, script, design, art, ritesArt, constellationArt] = await Promise.all([
    read('ledger.css'), read('moon-ledger.css'), read('moon-ledger.js'),
    read('../lycanthrope/design.json'), fs.readFile(path.join(web, 'calling-art/moonrange.png')),
    fs.readFile(path.join(web, 'calling-art/moon-rites.png')),
    fs.readFile(path.join(web, 'calling-art/moon-constellations-outline.png'))
]);
const moon = 'data:image/png;base64,' + art.toString('base64');
const sample = {
    primary:'lycanthrope', ascendancy:'', lineage:'wolf', coat:'pine', phaseIndex:6, night:true,
    stamina:76, form:0, marks:12, rites:7,
    owned:['lycan_read_sign','lycan_transform','lycan_clawwork','lycan_mark_territory','lycan_howl'],
    modulations:{read_sign:1,clawwork:2}, ranks:{read_sign:[2,0,0,0,0,0]},
    range:[
        {x:318,y:69,z:-205,dimension:'minecraft:overworld',passages:7,latest:'Deer passed NE'},
        {x:367,y:61,z:-189,dimension:'minecraft:overworld',passages:3,latest:'Fox passed W'}
    ],
    signs:[{creature:'Fox',direction:'W',age:14,faint:false},{creature:'Skeleton',direction:'N',age:22,faint:true}],
    journal:[{kind:'Moon rite',text:'Read Sign carved under the Waxing Moon.',day:6},{kind:'Range',text:'Marked a crossing near 318, -205.',day:6}],
    fieldNote:'A fox crossed the eastern boundary. Stone hides the trail beyond the stream.'
};
const preview = `
window.__RF_MOON_PREVIEW = true;
window.__RF_PREVIEW_IMAGES = {moon:${JSON.stringify(moon)},moonRites:${JSON.stringify('data:image/png;base64,'+ritesArt.toString('base64'))},moonConstellations:${JSON.stringify('data:image/png;base64,'+constellationArt.toString('base64'))}};
const world = {lycanthrope:${JSON.stringify(sample)},lycanDesign:${design}};
const content = document.getElementById('page-content');
let activeTab = 'ascendancy', openCalling = 'lycanthrope', pactCategory = 'callings';
const E = (tag, cls='', text) => {
    const el = document.createElement(tag);
    el.className = cls;
    if (text !== undefined) el.textContent = String(text);
    return el;
};
function add(parent, ...children) {
    parent.append(...children.filter(child => child != null));
    return parent;
}
function btn(label, click, cls='') {
    const button = E('button', 'button '+cls, label);
    button.type = 'button';
    button.addEventListener('click', click);
    return button;
}
function ledgerConfirm(message) {return Promise.resolve(window.confirm(message));}
function render() {content.replaceChildren(renderMoonLedger());}
function refresh() {moonRedraw();}
async function request(endpoint, data) {
    if (endpoint === '/api/state') return world;
    const state = world.lycanthrope;
    const {operation,value,choice} = data;
    const skill = world.lycanDesign.skills.find(entry => entry.id === value);
    if (operation === 'lineage') state.lineage = value;
    else if (operation === 'coat') state.coat = value;
    else if (operation === 'rank') {
        const ranks = state.ranks[value] ||= [0,0,0,0,0,0];
        state.marks -= ++ranks[choice];
    } else if (operation === 'path') state.ascendancy = value;
    else if (operation === 'cancel') delete state.trial;
    else if (operation === 'trial') {
        state.trial={skill:skill.id,modulation:choice,step:0,total:4,instruction:'Reach the first silver stone.'};
        return {message:'Sample rite opened. Complete real rites in Minecraft.'};
    } else throw Error('This control requires a connected world.');
    return {message:'Sample updated for this session.'};
}
`;
const safe = source => source.replaceAll('</script', '<\\/script');
const styles = base.replace(/url\([^)]*\)/g, 'none') + css;
const page = `<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1">
<title>Realmforge · Moon Ledger Preview</title>
<style>${styles}
#demo {max-width:1220px;margin:0 auto;padding:16px}
#demo-banner {padding:8px 5px 13px;color:#d4e4df;font:13px system-ui,sans-serif}
</style>
</head>
<body class="moon-ledger-active">
<main id="demo">
<div id="demo-banner">Moon Ledger preview · Changes affect this sample character</div>
<article id="paper" class="paper ledger-chapter"><div id="page-content"></div></article>
</main>
<script>${safe(preview)}</script>
<script>${safe(script)}</script>
<script>moonLedger.skill="transform";moonLedger.reveal=true;render();</script>
</body>
</html>`;
await fs.mkdir(path.dirname(output), {recursive:true});
await fs.writeFile(output, page);
console.log(output);
