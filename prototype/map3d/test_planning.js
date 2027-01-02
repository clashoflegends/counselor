async () => {
  const {validateScene}=await import('./scene.js');
  const {validateRanges}=await import('./planning.js');
  const original=mapPreview.snapshot(),realFetch=window.fetch;
  let checks=0;
  const assert=(condition,message)=>{checks++;if(!condition)throw Error(message);};
  const frame=()=>new Promise(resolve=>requestAnimationFrame(()=>requestAnimationFrame(resolve)));
  const until=async predicate=>{const end=performance.now()+16000;while(!predicate()){
    if(performance.now()>end)throw Error('Planning test timed out: '+document.querySelector('#range-note').textContent);
    await new Promise(resolve=>setTimeout(resolve,30));}await frame();};
  const toggle=(key,on)=>{const node=document.querySelector(`#layer-${key}`);if(node.checked!==on)node.click();};
  const mode=value=>{const node=document.querySelector('#development-mode');node.value=value;node.dispatchEvent(new Event('change'));};
  const rejected=mutate=>{const data=structuredClone(original);mutate(data);try{validateScene(data);return false;}catch{return true;}};
  try {
    assert(mapPreview.state().planning.mode==='off'&&!mapPreview.state().planning.travel&&!mapPreview.state().planning.trails,'Planning overlays default off');
    assert(original.schema===5&&original.planning,'Report has current planning facts');
    for(const mutate of [s=>s.planning.extra=true,s=>s.planning.colors.town='red',s=>s.planning.profiles[0].label='\n',
      s=>s.planning.profiles[0].entries[0].potential=6,s=>s.planning.profiles[0].entries[0].burghBlocker='9999',
      s=>s.planning.travel.push({from:'0000',to:'9999',count:1}),s=>s.planning.trails.push({id:s.tiles[0].id,directions:'66'})])
      assert(rejected(mutate),'Reject malformed planning fields');
    mode('all');toggle('travel',true);toggle('trails',true);await frame();
    assert(mapPreview.state().planning.paths>0,'Current report overlays draw');
    assert(getComputedStyle(document.querySelector('.planning-overlay')).pointerEvents==='none','Planning overlays remain click-through');
    assert(document.querySelector('#planning-key').textContent.includes('Town-only'),'Development key is visible beside map');
    const ids=original.tiles.filter(t=>t.visible&&t.terrain!=='?').slice(0,2).map(t=>t.id);
    toggle('ranges',true);mapPreview.select(ids[0]);
    await until(()=>mapPreview.state().planning.rings===5);
    assert(mapPreview.state().planning.rangeCenter===ids[0],'Java contours match selection');
    const key=[...new Uint8Array(await crypto.subtle.digest('SHA-256',new TextEncoder().encode(original.tiles.map(t=>t.id).sort().join(','))))]
      .map(n=>n.toString(16).padStart(2,'0')).join('');
    const payloads=[];for(const id of ids){
      const response=await realFetch(`./ranges/${key}/${id}`);assert(response.ok,'Read-only helper responds');payloads.push(await response.json());
    }
    const parsed=validateRanges(payloads[0],original,ids[0]);
    assert(parsed.rings.length===5&&Object.isFrozen(parsed.rings),'Validated contours immutable');
    for(const mutate of [r=>r.origin='0000',r=>r.rings[0].color='red',r=>r.rings[0].loops[0][0][0]=NaN,
      r=>r.rings[0].corners.push({id:ids[0],x:999,z:999}),r=>r.rings[1].distance=8]){
      const copy=structuredClone(payloads[0]);mutate(copy);let failed=false;try{validateRanges(copy,original,ids[0]);}catch{failed=true;}
      assert(failed,'Reject malformed helper response');
    }
    const count=mapPreview.state().renderCount;await new Promise(r=>setTimeout(r,250));
    assert(mapPreview.state().renderCount===count,'Active planning overlays do not create idle loop');
    // Deliberately ignore AbortSignal: generation/data guards must still reject late replies.
    const pending=[];window.fetch=(url,options)=>String(url).includes('/ranges/')?
      new Promise(resolve=>pending.push({url:String(url),resolve})):realFetch(url,options);
    mapPreview.load(original);mapPreview.select(ids[0]);await until(()=>pending.length===1);
    mapPreview.select(ids[1]);await until(()=>pending.length===2);
    pending[1].resolve(new Response(JSON.stringify(payloads[1])));await until(()=>mapPreview.state().planning.rangeCenter===ids[1]);
    pending[0].resolve(new Response(JSON.stringify(payloads[0])));await frame();
    assert(mapPreview.state().planning.rangeCenter===ids[1],'Late previous selection cannot overwrite new center');
    mapPreview.load(original);mapPreview.select(ids[0]);await until(()=>pending.length===3);toggle('ranges',false);
    pending[2].resolve(new Response(JSON.stringify(payloads[0])));await frame();
    assert(mapPreview.state().planning.rings===0&&!document.querySelector('#range-note').textContent,'Layer off discards in-flight contours');
    toggle('ranges',true);await until(()=>pending.length===4);
    mapPreview.load({schema:1,layout:'counselor-odd-r',tiles:[{id:'0101',col:0,row:0,terrain:'P',visible:true,settlement:0,fort:0}]});
    pending[3].resolve(new Response(JSON.stringify(payloads[0])));await frame();
    assert(mapPreview.state().planning.rings===0,'Snapshot replacement discards old-grid contours');
    assert(document.querySelector('#development-mode').disabled,'Legacy snapshots do not invent planning facts');
  } finally {
    window.fetch=realFetch;toggle('ranges',false);toggle('travel',false);toggle('trails',false);mode('off');mapPreview.load(original);await frame();
  }
  return {passed:true,checks};
}
