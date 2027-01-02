async()=>{
  const {validateScene,LANDMARK_KINDS,MARKER_NAMES}=await import('./scene.js');
  const {DEFAULT_APPEARANCE}=await import('./appearance.js');
  const {validateOverlay,LiveInteractions}=await import('./interactions.js');
  const THREE=await import('three');const {addArtwork}=await import('./artwork.js');
  const {addLandmarkModels,mapMarkerInfo}=await import('./markers.js');
  const original=mapPreview.snapshot();let checks=0,ui;
  const assert=(v,m)=>{checks++;if(!v)throw Error(m);};
  const wait=()=>new Promise(r=>requestAnimationFrame(()=>requestAnimationFrame(r)));
  const tile=(id,extra={})=>({id,col:+id.slice(0,2)-1,row:+id.slice(2)-1,terrain:'P',visible:true,settlement:0,fort:0,
    roads:'',rivers:'',streams:'',bridges:'',crossings:'',landings:'',city:null,forces:[],markers:[],...extra});
  const scene={schema:5,layout:'counselor-odd-r',planning:null,appearance:{...DEFAULT_APPEARANCE},tiles:[]};
  LANDMARK_KINDS.forEach((kind,i)=>scene.tiles.push(tile(`${31+i%5*2}${31+Math.floor(i/5)*3}`,{markers:[{kind,spent:i%2===0}]})));
  const many=Object.keys(MARKER_NAMES).filter(k=>k!=='nation-label'&&k!=='goldmine').map(kind=>({kind,spent:false}));
  scene.tiles.push(tile('3537',{markers:many}),tile('3737',{visible:false}),tile('3937',{terrain:'?',visible:false}),tile('3337',{landings:'123456'}));
  const rejected=fn=>{const copy=structuredClone(scene);fn(copy);try{validateScene(copy);return false;}catch{return true;}};
  try{
    for(let size=1;size<=5;size++)for(const fort of [0,3]){
      const base=tile('4040',{settlement:size,fort}),withFeature={...base,markers:[{kind:'tower',spent:false}]};
      const plain=new THREE.Group(),marked=new THREE.Group();addArtwork(plain,{tiles:[base]});addArtwork(marked,{tiles:[withFeature]});
      for(const kind of ['houses','tents','walls','towers'])assert((plain.getObjectByName('artwork:'+kind)?.count||0)===(marked.getObjectByName('artwork:'+kind)?.count||0),'A landmark cannot remove settlement or fort geometry');
      const miniature=addLandmarkModels(marked,{tiles:[withFeature]});
      assert(miniature.modeled.has('4040:tower')||mapMarkerInfo(withFeature,miniature.modeled).shown.some(m=>m.kind==='tower'),'Crowded landmark retains a model or a readable symbol');
      assert(miniature.count===0,'Occupied city/fort center is reserved before miniature placement');
      for(const group of [plain,marked])group.traverse(m=>{m.geometry?.dispose();m.material?.dispose();if(m.isInstancedMesh)m.dispose();});
    }
    assert(validateScene(scene).tiles.length===14,'All finite marker kinds accepted');
    for(const mutate of [s=>s.tiles[11].markers=[{kind:'item-ground',spent:false}],s=>s.tiles[12].markers=[{kind:'tower',spent:false}],
      s=>s.tiles[0].markers[0].kind='<script>',s=>s.tiles[0].markers[0].owner='private',s=>s.tiles[0].markers.push({...s.tiles[0].markers[0]}),
      s=>s.tiles[0].markers=[{kind:'item-ground',spent:true}],s=>s.appearance.background='url(x)',s=>s.tiles[0].landings='66'])assert(rejected(mutate),'Reject hidden, raw, duplicate or malformed marker data');
    mapPreview.load(scene);mapPreview.focus('3537',2);mapPreview.select('3537');await wait();
    assert(mapPreview.state().landmarkModels>=10,'Original low-poly landmark models built');
    assert(document.querySelectorAll('[data-hex="3537"] .map-marker').length===4,'Map badges capped at four');
    assert(/^\+\d+$/.test(document.querySelector('[data-hex="3537"] .more-markers').textContent),'Overflow identifies remaining symbols; modeled landmarks retain selection details');
    for(const marker of many)assert(document.querySelector('#marker-summary').textContent.includes(MARKER_NAMES[marker.kind]),'Selection lists every category');
    assert(!document.querySelector('[data-hex="3737"] .map-marker'),'Historical hex has no markers');
    const marker=document.querySelector('[data-hex="3537"] .map-markers').getBoundingClientRect();
    assert(document.elementFromPoint(marker.x+10,marker.y+10)?.tagName==='CANVAS','Badges remain click-through');
    document.querySelector('#layer-markers').click();await wait();assert(!mapPreview.state().layers.markers,'Marker/model layer can be hidden');
    document.querySelector('#layer-markers').click();await wait();
    const dark={...scene,appearance:{...scene.appearance,dark:true,background:'#25282b',panel:'#303438',foreground:'#f4f4f4',muted:'#d0d0d0',accent:'#8fd8ff',coordinate:'#bada55',range:'#ffaa00'}};
    mapPreview.load(dark);mapPreview.focus('3337',2);mapPreview.select('3337');await wait();
    assert(document.documentElement.dataset.theme==='dark','Effective dark interface applied');
    assert(getComputedStyle(document.querySelector('.card')).backgroundColor==='rgb(48, 52, 56)','Cards inherit Swing panel color');
    assert(getComputedStyle(document.querySelector('[data-hex="3337"] .hex-coordinate')).color==='rgb(186, 218, 85)','Coordinate preference retained');
    const pixel=()=>{mapPreview.captureCanvas();const c=document.querySelector('canvas'),gl=c.getContext('webgl2'),out=new Uint8Array(4);
      const p=mapPreview.screenPoint('3337',.3,.15),r=c.getBoundingClientRect();gl.readPixels(Math.round(p.x-r.left),c.height-Math.round(p.y-r.top),1,1,gl.RGBA,gl.UNSIGNED_BYTE,out);return [...out];};
    const darkPixel=await pixel();mapPreview.load(scene);mapPreview.focus('3337',2);mapPreview.select('3337');await wait();
    assert(JSON.stringify(await pixel())===JSON.stringify(darkPixel),'Dark UI leaves daylight terrain pixels unchanged');
    const overlay={costs:[],range:[[[0,0],[1,0],[1,1]]],rings:[],routes:[],menu:[],projected:null,animated:true,
      graphics:[{kind:'scout-own',paths:[[[40,40],[41,40],[41,41]]]},{kind:'converge',paths:[[[40,41],[40.2,41.2],[39.8,41.2]]]},{kind:'threat',paths:[[[39,40],[40,40],[40,41]]]}],
      routeDetails:[{kind:'transport',color:'#ffd700',points:[[40,40],[41,41]]}]};
    assert(validateOverlay(overlay,mapPreview.snapshot()).graphics.length===3,'Authoritative tactical geometry accepted');
    for(const mutate of [o=>o.graphics[0].kind='threat-later',o=>o.graphics[0].paths[0][0][0]=Infinity,o=>o.routeDetails[0].kind='raw-order',o=>o.routeDetails[0].color='red']){
      const bad=structuredClone(overlay);mutate(bad);let rejected=false;try{validateOverlay(bad,mapPreview.snapshot());}catch{rejected=true;}assert(rejected,'Malformed source geometry rejected');}
    ui=new LiveInteractions(mapPreview,()=>{});ui.set(overlay);await wait();
    assert(ui.svg.querySelector('[data-kind="threat"]'),'One-turn source threat border drawn');
    assert(ui.svg.querySelector('.transport-marker'),'Transport caravan drawn');
    assert(!ui.svg.querySelector('[data-kind="converge"]').classList.contains('live-animated'),'Stable Java convergence pose does not claim dash animation');
    ui.dispose();ui=null;
    mapPreview.load({schema:1,layout:'counselor-odd-r',tiles:[{id:'0101',col:0,row:0,terrain:'?',visible:false,settlement:0,fort:0}]});await wait();
    assert(mapPreview.state().landmarkModels===0&&!document.querySelector('#marker-summary').textContent,'Replacement clears models and selected facts');
  }finally{ui?.dispose();if(!document.querySelector('#layer-markers').checked)document.querySelector('#layer-markers').click();mapPreview.load(original);await wait();}
  return{passed:true,checks};
}
