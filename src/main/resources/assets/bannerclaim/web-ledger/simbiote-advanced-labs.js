'use strict';
/* The final three Living Laboratory experiences read server snapshots only.
 * Every gameplay action delegates to the authenticated server-side Simbiote handler.
 * The visible organism is not a remote camera, copied player, or fake reward. */
function renderSimbioteAdvancedLabs(active,mimic,invasion,recon){
  const root=E('section','sim-advanced-labs');
  add(root,E('span','sim-overline','THREE MORE INTERACTIVE BIOLOGICAL DISCIPLINES'),
    E('h4','','Master the Other Flesh'),
    E('p','sim-muted','Mimicry is completed through real-world motion. Invasion tests fictional host defenses without controlling or infecting players. Reconstruction balances three competing tissue demands while your original body remains vulnerable. All progress comes from the server.'));

  const mimicCard=E('section','sim-panel sim-experiment sim-mimicry');
  add(mimicCard,E('span','sim-overline','FIELD EXERCISE / MOTOR MEMORY'),
    E('h4','','Mimicry Calibration'),
    E('p','sim-muted','Learn the movement signatures of a researched organism. Four consecutive physical exercises must be performed by your Minecraft character—not solved by clicking a pretend animation.'),
    E('div','sim-lab-archive','Calibrated organisms: '+(mimic.completed||[]).length+' / 5'));
  if(mimic.sample){
    add(mimicCard,E('h5','','Active specimen: '+mimic.sample),
      E('div','sim-progression','Exercise '+(Number(mimic.stage)+1)+' / 4'),
      E('p','sim-movement-cue',mimic.instruction||'Perform the active biological movement.'),
      E('p','sim-caption','Current hold: '+(mimic.hold||0)+' / '+(mimic.requiredHold||8)+' ticks. Close the Ledger and perform the movement in the world; your progress is captured on the server.'));
    const cancel=btn('Abort gait test',()=>action('simbiote',{operation:'mimic_cancel'}),'sim-button');
    mimicCard.append(cancel);
  }else{
    const start=btn('Begin Mimicry Calibration',()=>action('simbiote',{operation:'mimic_begin'}),'sim-button sim-commit');
    start.disabled=!active||!mimic.available;
    mimicCard.append(start,E('p','sim-caption',mimic.available?
      'Begin the recording, return to your body and match the four live movement prompts.':
      'Archive a new Morphogenesis body plan before starting another gait trial.'));
  }
  root.append(mimicCard);

  const invasionCard=E('section','sim-panel sim-experiment sim-invasion');
  add(invasionCard,E('span','sim-overline','SYNTHETIC PARASITE / RESISTANCE STUDY'),
    E('h4','','Parasitic Invasion'),
    E('p','sim-muted','Culture a fictional parasite and negotiate four layers of a studied host’s immune response. A failed tool damages the probe. Three failures destroy it, without harming any real-world creature.'),
    E('div','sim-lab-archive','Successfully mapped cultures: '+(invasion.completed||[]).length+' / 5'));
  if(invasion.activeSample){
    const defense=E('div','sim-invasion-defense');
    add(defense,E('span','sim-overline','HOST DEFENSE '+(Number(invasion.stage)+1)+' / 4'),
      E('h5','',invasion.defense||'Unidentified tissue'),
      E('p','',invasion.clue||'Observe and select a compatible probe.'),
      E('strong','',String(invasion.integrity||0)+' / 3 probe integrity'));
    invasionCard.append(defense);
    const choices=E('div','sim-probe-grid');
    for(const [i,tool] of (invasion.tools||[]).entries()){
      const select=btn(tool,()=>action('simbiote',{operation:'invasion_choose',value:String(i)}),'sim-button');
      choices.append(select);
    }
    invasionCard.append(choices,
      btn('Retract living probe',()=>action('simbiote',{operation:'invasion_cancel'}),'sim-button'));
  }else{
    const start=btn('Grow parasitic laboratory probe',()=>action('simbiote',{operation:'invasion_begin'}),'sim-button sim-commit');
    start.disabled=!active||!invasion.available;
    invasionCard.append(start,E('p','sim-caption',invasion.available?
      'Costs 12 biomass. Complete a four-layer immune challenge for a new tissue imprint.':
      'Complete a new Mutation Stabilization stress test first.'));
  }
  root.append(invasionCard);

  const reconstruction=E('section','sim-panel sim-experiment sim-reconstruction');
  add(reconstruction,E('span','sim-overline','ORIGINAL HOST / TISSUE REFORMATION'),
    E('h4','','Host Reconstruction'),
    E('p','sim-muted','Your body must be genuinely wounded and standing on solid ground. Six tissue interventions trade structural integrity, mobility and neural coherence against each other. A balanced restored body heals real wounds.'),
    E('div','sim-lab-archive','Reconstructed organisms: '+(recon.completed||[]).length+' / 5'));
  if(recon.activeSample){
    add(reconstruction,E('h5','','Reconstruction specimen: '+recon.activeSample),
      E('div','sim-progression',String(recon.interventionsLeft??0)+' / 6 interventions remaining'));
    const metrics=E('div','sim-recon-metrics');
    for(const [name,value] of [['TISSUE INTEGRITY',recon.integrity],['MUSCLE MOBILITY',recon.mobility],['NEURAL COHERENCE',recon.coherence]]){
      const box=E('div','sim-recon-stat');
      const val=Number(value)||0;
      box.classList.add(val>=3?'sim-valid':'sim-invalid');
      add(box,E('span','sim-overline',name),E('strong','',String(val)),E('small','','Target: 3'));
      metrics.append(box);
    }
    reconstruction.append(metrics);
    const procedures=E('div','sim-probe-grid');
    const descriptions=[
      'Strengthen tissue by two, but reduce mobility by one.',
      'Increase mobility by two, but reduce neural coherence by one.',
      'Increase neural coherence by two, but reduce tissue integrity by one.'
    ];
    for(const [i,procedure] of (recon.procedures||[]).entries()){
      const tile=E('article','sim-procedure');
      add(tile,E('strong','',procedure),E('p','',descriptions[i]||'Trade one organ system for another.'));
      const select=btn('Apply intervention',()=>action('simbiote',{operation:'recon_intervene',value:String(i)}),'sim-button');
      select.disabled=Number(recon.interventionsLeft)<=0;tile.append(select);procedures.append(tile);
    }
    reconstruction.append(procedures);
    const controls=E('div','sim-research-actions');
    const seal=btn('Reconstitute the host',()=>action('simbiote',{operation:'recon_seal'}),'sim-button sim-commit');
    seal.disabled=!recon.viable;
    const abort=btn('Abandon unstable anatomy',()=>action('simbiote',{operation:'recon_cancel'}),'sim-button');
    controls.append(seal,abort);reconstruction.append(controls);
    reconstruction.append(E('p','sim-caption','The original player stays vulnerable throughout the experiment. No duplicate player body or inventory is created.'));
  }else{
    const begin=btn('Begin Host Reconstruction',()=>action('simbiote',{operation:'recon_begin'}),'sim-button sim-commit');
    begin.disabled=!active||!recon.available;
    reconstruction.append(begin,E('p','sim-caption',recon.available?
      'Requires a real injury (two health or more), grounded posture and 18 biomass.':
      'Complete Mimicry Calibration and Parasitic Invasion for the same specimen first.'));
  }
  root.append(reconstruction);
  return root;
}
