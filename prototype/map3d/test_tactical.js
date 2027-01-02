async () => {
  const {validateScene}=await import('./scene.js');
  const {forceMarkerInfo}=await import('./tactical.js');
  const original=mapPreview.snapshot();let checks=0;
  const assert=(condition,message)=>{checks++;if(!condition)throw Error(message);};
  const city=(name,extra={})=>({name,nation:'Known nation',fill:'#bc4466',border:'#562233',capital:false,docks:0,hidden:false,...extra});
  const tile=(id,extra={})=>({id,col:Number(id.slice(0,2))-1,row:Number(id.slice(2))-1,terrain:'P',visible:true,
    settlement:0,fort:0,roads:'',rivers:'',streams:'',bridges:'',crossings:'',city:null,forces:[],...extra});
  const scene=tiles=>({schema:3,layout:'counselor-odd-r',tiles});
  const forces=Array.from({length:10},(_,i)=>({nation:`Nation ${i}`,fill:'#ae5566',border:'#522233',kind:i%2?'navy':'army',count:i+1}));
  const name='<img src=x onerror="window.mapXss=true">';
  const tiles=[tile('1552',{terrain:'H',settlement:3,fort:2,city:city(name,{capital:true,docks:2}),forces}),
    tile('1652',{visible:false,settlement:2,fort:1,city:city('Historical city')}),
    tile('1452',{settlement:1,city:city('Known hidden city',{hidden:true})}),
    tile('1553',{terrain:'?',visible:false})];
  const info=forceMarkerInfo(tiles[0]);assert(info.shown.length===8&&info.moreGroups===2,'Force groups must overflow without truncating data');
  assert(info.reportedObjects===55,'Reported force objects are counted, not strengths');
  for(const mutate of [s=>s.tiles[0].city.name='x'.repeat(97),s=>s.tiles[0].city.name='bad\nname',
    s=>s.tiles[0].city.name='\ud800',s=>s.tiles[0].city.fill='url(x)',s=>s.tiles[0].city.ownerLogin='secret',
    s=>s.tiles[0].forces[0].count=0,s=>s.tiles[0].forces[0].troops=123,
    s=>{s.tiles[0].visible=false;},s=>{s.tiles[3].city=city('CANARY');}]) {
    const input=structuredClone(scene(tiles));mutate(input);let rejected=false;
    try{validateScene(input);}catch{rejected=true;}assert(rejected,'Invalid or unreported tactical data rejected');
  }
  const wait=()=>new Promise(resolve=>requestAnimationFrame(()=>requestAnimationFrame(resolve)));
  try {
    mapPreview.load(scene(tiles));mapPreview.focus('1552',2);mapPreview.select('1552');await wait();
    assert(!window.mapXss,'City labels do not execute markup');
    assert(!document.querySelector('.map-annotations img,.map-annotations script'),'No markup interpreted in annotations');
    assert(document.querySelector('#city-info').textContent.includes(name),'Selected city name is literal text');
    assert(document.querySelector('#force-summary').textContent.includes('55 reported armies/navies'),'Sidebar keeps every reported object');
    assert(document.querySelectorAll('[data-hex="1552"] .force-markers svg').length===8,'At most eight force icons');
    assert(document.querySelector('[data-hex="1552"] .more-forces').textContent==='+2','Overflow identifies extra nation/type groups');
    assert(document.querySelector('[data-hex="1652"] .city-name').classList.contains('historical'),'Reported historical city is visually marked');
    assert(document.querySelector('[data-hex="1452"] .city-name').classList.contains('hidden-city'),'Known hidden city has a distinct label');
    assert(getComputedStyle(document.querySelector('.map-annotations')).pointerEvents==='none','Overlay does not consume map input');
    const marker=document.querySelector('[data-hex="1552"] .force-markers').getBoundingClientRect();
    const target=document.elementFromPoint(marker.left+marker.width/2,marker.top+marker.height/2);
    assert(target?.tagName==='CANVAS','Forces remain click-through to the map');
    for(const key of ['coordinates','names','ownership','forces']) {
      const input=document.querySelector(`#layer-${key}`);input.click();await wait();
      assert(mapPreview.state().layers[key]===false,`${key} switch updates view state`);
      if(key==='coordinates')assert(mapPreview.state().annotations.coordinates===0,'Coordinate labels hide');
      if(key==='names')assert(mapPreview.state().annotations.names===0,'City labels hide');
      if(key==='forces')assert(![...document.querySelectorAll('.force-markers')].some(e=>!e.hidden),'Forces hide');
      input.click();await wait();
    }
    mapPreview.overview();await wait();assert(mapPreview.state().annotations.nodes<=2048,'Annotations remain bounded');
    const count=mapPreview.state().renderCount;await wait();assert(mapPreview.state().renderCount===count,'Annotations do not add an idle render loop');
    mapPreview.load(scene([tile('0101',{terrain:'?',visible:false})]));await wait();
    assert(!document.querySelector('.map-annotations').textContent.includes(name),'Reload clears old city labels');
    assert(!document.querySelector('#force-summary').textContent,'Reload clears old forces');
  } finally {
    for(const key of ['coordinates','names','ownership','forces']) {
      const input=document.querySelector(`#layer-${key}`);if(!input.checked)input.click();
    }
    mapPreview.load(original);await wait();
  }
  return {passed:true,checks};
}
