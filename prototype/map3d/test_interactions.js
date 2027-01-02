async()=>{
  const {validateOverlay,LiveInteractions}=await import('./interactions.js');
  const original=mapPreview.snapshot(),controls=['return-2d','live-orders-label'].map(id=>[document.getElementById(id),document.getElementById(id).hidden]);
  let checks=0,ui;const sent=[];const assert=(ok,message)=>{checks++;if(!ok)throw Error(message);};
  const wait=()=>new Promise(r=>requestAnimationFrame(()=>requestAnimationFrame(r)));
  try{
    const data={costs:[[2,2,5,12,true]],range:[[[0,0],[1,0],[1,1]]],rings:[],routes:[[original.tiles[0].id,original.tiles[1].id]],
      menu:[{id:'RANGE_PLOT',label:'<img src=x onerror=alert(1)>'}],projected:null};
    assert(validateOverlay(data,original).costs[0][3]===12,'Only Java-provided budget is used');
    for(const mutate of [s=>s.costs[0][3]='12',s=>s.costs[0][0]=Infinity,s=>s.menu[0].id='WORLD_BUILD',
      s=>s.routes[0][0]='0000',s=>s.range[0]=[[0,0]],s=>s.projected={},s=>s.rings=[{distance:8,color:['#ffffff'],loops:[],corners:[]}]]){
      const value=structuredClone(data);mutate(value);let bad=false;try{validateOverlay(value,original);}catch{bad=true;}assert(bad,'Reject invalid live geometry');
    }
    let errors=0;ui=new LiveInteractions(mapPreview,(action,id)=>sent.push({action,id}),()=>errors++);ui.set(data);await wait();
    assert(ui.svg.textContent.includes('5/12'),'Active cost and allowance are drawn');
    ui.context({id:original.tiles[0].id,x:500,y:400});assert(!ui.menu.querySelector('img'),'Radial labels use text, never HTML');
    ui.menu.querySelector('button').click();assert(sent[0].action==='RADIAL_RANGE_PLOT','Radial button sends a fixed semantic action');
    window.dispatchEvent(new CustomEvent('map-input',{detail:{id:original.tiles[1].id}}));assert(sent[1].action==='SELECT','Ordinary clicks use the shared map input');
    ui.set({...data,errors:1});assert(errors===1,'Deferred validation errors produce generic feedback without exporting toast text');
    if(original.planning){
      const synthetic=structuredClone(original);synthetic.planning.profiles.push({label:'Planning nation example',entries:[]});mapPreview.load(synthetic);
      const profile=document.querySelector('#development-profile');profile.value=String(synthetic.planning.profiles.length-1);profile.dispatchEvent(new Event('change'));
      ui.set({...data,projected:synthetic.planning});const state=document.querySelector('#development-state');state.value='entered';state.dispatchEvent(new Event('change'));await wait();
      assert(mapPreview.state().planning.profile===synthetic.planning.profiles.length-1,'City preview preserves planning-nation selection');
      ui.set(data);assert(state.value==='current','Removing a pending preview restores current city state');
    }
    await wait();const before=mapPreview.state().renderCount;await new Promise(r=>setTimeout(r,250));assert(mapPreview.state().renderCount===before,'Live overlays have no idle rendering loop');
  }finally{ui?.dispose();for(const[node,hidden]of controls)node.hidden=hidden;document.querySelector('#development-state').value='current';document.querySelector('#development-state').disabled=true;mapPreview.load(original);await wait();}
  return {passed:true,checks};
}
