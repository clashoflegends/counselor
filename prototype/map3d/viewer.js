import * as THREE from 'three';
import { OrbitControls } from './vendor/OrbitControls.js';
import { TERRAIN, validateScene, centerOf, heightOf, randomFor } from './scene.js';
import { CORNERS } from './topology.js';
import { addArtwork } from './artwork.js';
import { TacticalOverlay, ownershipGeometry, forceMarkerInfo } from './tactical.js';
import { PlanningOverlay } from './planning.js';
import { startLive } from './live.js';
import {addLandmarkModels,markerLabel} from './markers.js';
import {applyAppearance,DEFAULT_APPEARANCE} from './appearance.js';

const viewport = document.querySelector('#viewport');
const status = document.querySelector('#status');
const errorBox = document.querySelector('#error');
const corners = CORNERS;
const error = message => { errorBox.textContent = message; errorBox.hidden = false; };

function disposeGroup(group) {
  if (!group) return;
  const geometries = new Set(), materials = new Set();
  group.traverse(object => {
    if (object.geometry) geometries.add(object.geometry);
    for (const material of Array.isArray(object.material) ? object.material : [object.material]) {
      if (material) materials.add(material);
    }
    if (object.isInstancedMesh) object.dispose();
  });
  geometries.forEach(geometry => geometry.dispose()); materials.forEach(material => material.dispose());
}

function buildMap(data) {
  const group = new THREE.Group();
  try {
    const geometry = new THREE.CylinderGeometry(1, 1, 1, 6, 1);
    geometry.scale(2 / Math.sqrt(3), 1, 1); // Legacy hex width=height=2, with 2/1.5 center pitch.
    const materials = [0xaaaaaa, 0xffffff, 0x999999].map(color => new THREE.MeshStandardMaterial({ color, roughness: 0.94, flatShading: true }));
    const tiles = new THREE.InstancedMesh(geometry, materials, data.tiles.length);
    const dummy = new THREE.Object3D(), edgePositions = [], waves = [];
    data.tiles.forEach((tile, index) => {
      const {x, z} = centerOf(tile), height = heightOf(tile), terrain = TERRAIN[tile.terrain];
      dummy.position.set(x, height / 2, z); dummy.scale.set(0.987, height, 0.987); dummy.updateMatrix();
      tiles.setMatrixAt(index, dummy.matrix);
      const color = new THREE.Color(terrain.color);
      if (data.appearance.fog&&!tile.visible && tile.terrain !== '?') color.lerp(new THREE.Color('#5f7180'), 0.43).multiplyScalar(0.83);
      tiles.setColorAt(index, color);
      for (let edge = 0; edge < 6; edge++) {
        for (const point of [corners[edge], corners[(edge + 1) % 6]]) {
          edgePositions.push(x + point[0] * 0.987, height + 0.008, z + point[1] * 0.987);
        }
      }
      if (terrain.water && randomFor(tile.id, 98) > 0.55) {
        for (let step = 0; step < 5; step++) {
          for (const t of [step / 5, (step + 1) / 5]) waves.push(x - 0.48 + t * 0.64, height + 0.015, z + Math.sin(t * 2.1) * 0.07);
        }
      }
    });
    tiles.instanceMatrix.needsUpdate = true; tiles.instanceColor.needsUpdate = true;
    tiles.castShadow = true; tiles.receiveShadow = true; tiles.computeBoundingBox(); tiles.computeBoundingSphere();
    group.add(tiles);
    const edges = new THREE.BufferGeometry(); edges.setAttribute('position', new THREE.Float32BufferAttribute(edgePositions, 3));
    group.add(new THREE.LineSegments(edges, new THREE.LineBasicMaterial({color: '#405848', transparent: true, opacity: 0.19})));
    const waterLines = new THREE.BufferGeometry(); waterLines.setAttribute('position', new THREE.Float32BufferAttribute(waves, 3));
    group.add(new THREE.LineSegments(waterLines, new THREE.LineBasicMaterial({color: '#e5f0df', transparent: true, opacity: 0.28})));
    const networks = addArtwork(group,data);
    const ownership=ownershipGeometry(data);group.add(ownership);
    const landmarks=addLandmarkModels(group,data);
    return {group, mesh:tiles, data, networks, ownership,landmarks, byId:new Map(data.tiles.map((tile,index)=>[tile.id,index]))};
  } catch (failure) { disposeGroup(group); throw failure; }
}

async function start() {
  const metadata=document.querySelector('meta[name="map-appearance"]');
  const initialAppearance=applyAppearance(metadata?JSON.parse(metadata.content):DEFAULT_APPEARANCE);
  let renderer;
  try {
    renderer = new THREE.WebGLRenderer({antialias:true, alpha:false});
  } catch { throw Error('3D graphics are unavailable in this browser. Counselor’s existing 2D view is unaffected.'); }
  renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, 1.5));
  renderer.shadowMap.enabled = true; renderer.shadowMap.type = THREE.PCFSoftShadowMap;
  renderer.toneMapping = THREE.ACESFilmicToneMapping; renderer.toneMappingExposure = 1.28;
  viewport.prepend(renderer.domElement);
  const scene = new THREE.Scene(); scene.background = new THREE.Color(initialAppearance.background);
  scene.add(new THREE.HemisphereLight('#f8f5dd', '#78908a', 2.0));
  const sun = new THREE.DirectionalLight('#fff0cc', 2.6); sun.castShadow = true;
  sun.shadow.mapSize.set(2048,2048); sun.shadow.bias = -0.0004; sun.shadow.normalBias = 0.06;
  sun.shadow.camera.near = 0.1; sun.shadow.camera.far = 150; scene.add(sun, sun.target);
  const camera = new THREE.OrthographicCamera(-20,20,12,-12,0.1,1000);
  const controls = new OrbitControls(camera, renderer.domElement);
  controls.enableRotate = false; controls.enableDamping = false; controls.screenSpacePanning = false;
  controls.minZoom = 0.05; controls.maxZoom = 6;
  controls.mouseButtons.LEFT = THREE.MOUSE.PAN; controls.mouseButtons.RIGHT = THREE.MOUSE.PAN;
  controls.listenToKeyEvents(window);
  let current = null, selected = null, pending = null, renderCount = 0;
  const annotations=new TacticalOverlay(viewport),layers={coordinates:true,names:true,ownership:true,forces:true,markers:true};
  const planning=new PlanningOverlay(viewport,requestRender,()=>selected);
  const layerControls=[];
  for(const key of Object.keys(layers)) {
    const control=document.querySelector(`#layer-${key}`);
    const change=()=>{layers[key]=control.checked;if(current){current.ownership.visible=layers.ownership;current.landmarks.group.visible=layers.markers;}requestRender();};
    control.addEventListener('change',change);layerControls.push([control,change]);
  }
  const raycaster = new THREE.Raycaster();
  // WebGL line widths are commonly fixed at one pixel. Project a screen-width
  // double contour instead, so selection stays readable at every zoom and DPI.
  const svgNS='http://www.w3.org/2000/svg',selectionOverlay=document.createElementNS(svgNS,'svg');
  selectionOverlay.setAttribute('class','planning-overlay selection-outline');selectionOverlay.setAttribute('aria-hidden','true');
  const selectionPaths=[['#102b3b',7,'none'],['#ffffff',3,'#ffd43b']].map(([stroke,width,fill])=>{
    const path=document.createElementNS(svgNS,'path');
    for(const[key,value]of Object.entries({stroke,'stroke-width':width,fill,'fill-opacity':.14,'stroke-linejoin':'round'}))path.setAttribute(key,String(value));
    selectionOverlay.append(path);return path;
  });
  viewport.append(selectionOverlay);
  function drawSelection(){
    const tile=current?.data.tiles[current.byId.get(selected)];
    selectionOverlay.style.display=tile?'':'none';if(!tile){delete selectionOverlay.dataset.selected;return;}
    selectionOverlay.dataset.selected=selected;
    const rect=renderer.domElement.getBoundingClientRect(),p=centerOf(tile),height=heightOf(tile)+.025;
    selectionOverlay.setAttribute('viewBox',`0 0 ${rect.width} ${rect.height}`);
    const points=corners.map(([dx,dz])=>{
      const point=new THREE.Vector3(p.x+dx*.99,height,p.z+dz*.99).project(camera);
      return [(point.x+1)*rect.width/2,(1-point.y)*rect.height/2];
    });
    const d=points.map((point,i)=>`${i?'L':'M'}${point.map(n=>n.toFixed(2)).join(',')}`).join('')+'Z';
    for(const path of selectionPaths)path.setAttribute('d',d);
  }

  function render() {
    pending = null;
    const radius = 24 / camera.zoom;
    sun.target.position.copy(controls.target); sun.position.copy(controls.target).add(new THREE.Vector3(-18,36,16));
    Object.assign(sun.shadow.camera, {left:-radius,right:radius,top:radius,bottom:-radius});
    sun.shadow.camera.updateProjectionMatrix(); sun.target.updateMatrixWorld();
    renderer.render(scene,camera);planning.update(camera);annotations.update(camera,selected,layers);drawSelection();renderCount++;
    window.dispatchEvent(new Event('map-render'));
  }
  function requestRender() { if (pending === null) pending = requestAnimationFrame(render); }
  controls.addEventListener('change', requestRender);
  function resize() {
    const width = viewport.clientWidth, height = viewport.clientHeight;
    renderer.setSize(width,height); const aspect = width / Math.max(1,height);
    camera.left = -12 * aspect; camera.right = 12 * aspect; camera.top = 12; camera.bottom = -12;
    camera.updateProjectionMatrix(); requestRender();
  }
  window.addEventListener('resize', resize);
  function moveCamera(x,z,zoom=1) {
    controls.target.set(x,0,z); camera.position.set(x,27,z+29); camera.zoom = zoom;
    camera.updateProjectionMatrix(); controls.update(); requestRender();
  }
  function overview() {
    if (!current) return;
    const bounds = new THREE.Box3().setFromObject(current.mesh), size = bounds.getSize(new THREE.Vector3());
    const center = bounds.getCenter(new THREE.Vector3());
    moveCamera(center.x,center.z,Math.max(controls.minZoom,Math.min(1,20/Math.max(size.z,size.x/(viewport.clientWidth/viewport.clientHeight)))));
  }
  function focus(id, zoom=1) {
    const tile = current?.data.tiles[current.byId.get(id)]; if (!tile) return false;
    const {x,z} = centerOf(tile); moveCamera(x,z,zoom); return true;
  }
  function select(id) {
    const tile = current?.data.tiles[current.byId.get(id)]; if (!tile) return false;
    selected = id;
    document.querySelector('#coordinate').textContent = id;
    document.querySelector('#terrain').textContent = TERRAIN[tile.terrain].name;
    document.querySelector('#city-info').textContent=tile.city ? [tile.city.name,tile.city.nation,
      tile.city.hidden?'Hidden city':'',tile.city.capital?'Capital':'',tile.city.docks===2?'Port':tile.city.docks===1?'Docks':''].filter(Boolean).join(' · ') : '';
    const forceSummary=document.querySelector('#force-summary');forceSummary.replaceChildren();forceSummary.hidden=!tile.forces.length;
    if(tile.forces.length) {
      const heading=document.createElement('div'),info=forceMarkerInfo(tile);
      heading.textContent=`${info.reportedObjects} reported armies/navies · ${tile.forces.length} nation/type groups`;forceSummary.append(heading);
      for(const force of tile.forces) {const line=document.createElement('div');
        line.textContent=force.count>1?`${force.nation || 'Unknown nation'} · ${force.count} reported forces · ${force.kind==='navy'?'navy present':force.kind}`:`${force.nation || 'Unknown nation'} · ${force.kind}`;forceSummary.append(line);}
    }
    const markerSummary=document.querySelector('#marker-summary');markerSummary.replaceChildren();markerSummary.hidden=!tile.markers.length;
    for(const marker of tile.markers.filter(m=>m.kind!=='nation-label')){const line=document.createElement('div');line.textContent=markerLabel(marker);markerSummary.append(line);}
    const sizes = ['','Camp','Village','Town','Burgh','Metropolis'];
    const building = tile.markers.some(m=>m.kind==='goldmine')?'Gold mine':tile.settlement ? sizes[tile.settlement] : tile.fort ? 'Fortified ruin' : '';
    document.querySelector('#detail').textContent = [building, tile.fort ? `Fortification ${tile.fort}` : '',
      tile.terrain === '?' ? 'No terrain reported.' : tile.visible ? 'Currently visible in this report.' : 'Known terrain · Not currently visible.',
      ...[['roads','Roads'],['rivers','Rivers'],['streams','Streams'],['bridges','Bridges'],['crossings','Crossings'],['landings','Landings']]
        .filter(([key])=>tile[key]).map(([key,label])=>`${label}: ${[...tile[key]].map(d=>['','NW','NE','E','SE','SW','W'][Number(d)]).join(', ')}`),
    ].filter(Boolean).join(' · ');
    document.querySelector('#focus').disabled = false;planning.selectionChanged();requestRender();return true;
  }
  function pick(x,y) {
    if (!current) return null;
    const rect = renderer.domElement.getBoundingClientRect();
    camera.updateMatrixWorld(); current.mesh.updateMatrixWorld();
    raycaster.setFromCamera(new THREE.Vector2((x-rect.left)/rect.width*2-1,-(y-rect.top)/rect.height*2+1),camera);
    const hit = raycaster.intersectObject(current.mesh,false)[0];
    return hit ? current.data.tiles[hit.instanceId].id : null;
  }
  let pointer = null;
  renderer.domElement.addEventListener('pointerdown', event => { pointer = {x:event.clientX,y:event.clientY}; });
  renderer.domElement.addEventListener('pointerup', event => {
    if (pointer && Math.hypot(event.clientX-pointer.x,event.clientY-pointer.y) < 5) {
      const id = pick(event.clientX,event.clientY); if (id&&event.button===0){select(id);window.dispatchEvent(new CustomEvent('map-input',{detail:{id}}));}
    }
    pointer = null;
  });
  renderer.domElement.addEventListener('pointercancel',()=>{pointer=null;});
  renderer.domElement.addEventListener('contextmenu',event=>{event.preventDefault();const id=pick(event.clientX,event.clientY);
    if(id)window.dispatchEvent(new CustomEvent('map-context',{detail:{id,x:event.clientX,y:event.clientY}}));});
  function clearSelection() {
    selected=null;selectionOverlay.style.display='none';delete selectionOverlay.dataset.selected;
    document.querySelector('#coordinate').textContent='Explore the map';
    document.querySelector('#terrain').textContent='A new perspective on familiar ground';
    document.querySelector('#detail').textContent='Select a hex to see its coordinates and reported terrain.';
    document.querySelector('#city-info').textContent='';
    document.querySelector('#force-summary').replaceChildren();document.querySelector('#force-summary').hidden=true;
    document.querySelector('#marker-summary').replaceChildren();document.querySelector('#marker-summary').hidden=true;
    document.querySelector('#planning-info').textContent='';document.querySelector('#focus').disabled=true;
    planning.selectionChanged();requestRender();
  }
  function clear(immediate=false) {
    if(current){scene.remove(current.group);disposeGroup(current.group);current=null;}
    annotations.setData({tiles:[]});planning.setData({tiles:[],planning:null});clearSelection();
    status.textContent='Waiting for Counselor';requestRender();
    if(immediate){if(pending!==null)cancelAnimationFrame(pending);render();}
  }
  function load(value) {
    const data = validateScene(value), next = buildMap(data);
    if (current) { scene.remove(current.group); disposeGroup(current.group); }
    current = next; scene.add(current.group); selected = null; selectionOverlay.style.display='none';
    const appearance=applyAppearance(data.appearance);scene.background.set(appearance.background);
    current.levels=new Map();for(const tile of data.tiles){const p=centerOf(tile),h=heightOf(tile)+.08;current.levels.set(`${p.x},${p.z}`,h);
      for(const[dx,dz]of corners){const key=`${p.x+dx},${p.z+dz}`;current.levels.set(key,Math.max(current.levels.get(key)||0,h));}}
    current.ownership.visible=layers.ownership;current.landmarks.group.visible=layers.markers;annotations.setData(data,current.landmarks.modeled);planning.setData(data);
    document.querySelector('#coordinate').textContent = 'Explore the map';
    document.querySelector('#terrain').textContent = 'A new perspective on familiar ground';
    document.querySelector('#detail').textContent = 'Select a hex to see its coordinates and reported terrain.';
    document.querySelector('#city-info').textContent='';document.querySelector('#force-summary').replaceChildren();document.querySelector('#force-summary').hidden=true;
    document.querySelector('#marker-summary').replaceChildren();document.querySelector('#marker-summary').hidden=true;
    document.querySelector('#focus').disabled = true; errorBox.hidden = true;
    status.textContent = `${data.tiles.length.toLocaleString()} hexes · Local preview`;
    const land = data.tiles.filter(tile => tile.terrain !== '?' && !TERRAIN[tile.terrain].water);
    const targets = land.filter(tile => tile.visible && tile.settlement);
    const options = targets.length ? targets : land.length ? land : data.tiles;
    const centers = options.map(centerOf), cx = centers.reduce((sum,p)=>sum+p.x,0)/centers.length;
    const cz = centers.reduce((sum,p)=>sum+p.z,0)/centers.length;
    const focal = options.reduce((best,tile)=>{
      const a=centerOf(best),b=centerOf(tile);
      return (b.x-cx)**2+(b.z-cz)**2 < (a.x-cx)**2+(a.z-cz)**2 ? tile : best;
    });
    focus(focal.id); return data.tiles.length;
  }
  document.querySelector('#overview').addEventListener('click',overview);
  document.querySelector('#focus').addEventListener('click',()=>focus(selected,Math.max(camera.zoom,1.5)));
  const file = document.querySelector('#file'); document.querySelector('#open').addEventListener('click',()=>file.click());
  file.addEventListener('change',async()=>{
    try {
      const selectedFile = file.files[0]; if (!selectedFile) return;
      if (selectedFile.size > 4_000_000) throw Error('This map snapshot is too large.');
      load(JSON.parse(await selectedFile.text()));
    } catch { error('This file is not a supported map snapshot. The current map has been retained.'); }
    finally { file.value = ''; }
  });
  window.addEventListener('keydown',event=>{if(event.key==='Home'){event.preventDefault();overview();}});
  // Development observability exposes only the already-allowlisted snapshot, never EGF models.
  window.mapPreview = Object.freeze({
    load, select, focus, pick, overview, clear, clearSelection,redraw:requestRender,
    planningState:plan=>{if(current){const label=planning.data?.planning?.profiles[planning.profile]?.label;
      planning.setData({...current.data,planning:plan||current.data.planning});
      const index=planning.data.planning?.profiles.findIndex(p=>p.label===label)??-1;if(index>=0){planning.profile=index;document.querySelector('#development-profile').value=String(index);}
      planning.selectionChanged();requestRender();}},
    screenWorld:(x,z)=>{if(!current)return null;const v=new THREE.Vector3(x,current.levels.get(`${x},${z}`)||.35,z);camera.updateMatrixWorld();v.project(camera);const r=renderer.domElement.getBoundingClientRect();
      return {x:r.left+(v.x+1)*r.width/2,y:r.top+(1-v.y)*r.height/2};},
    state:()=>({selected,tiles:current?.data.tiles.length||0,renderCount,drawCalls:renderer.info.render.calls,
      triangles:renderer.info.render.triangles,geometries:renderer.info.memory.geometries,annotations:annotations.stats(),planning:planning.stats(),layers:{...layers},
      textures:renderer.info.memory.textures,landmarkModels:current?.landmarks.count||0,appearance:current?.data.appearance||null,
      networks:current ? Object.fromEntries(Object.entries(current.networks).map(([key,items])=>[key,items.length])) : {},zoom:camera.zoom,focus:{x:controls.target.x,z:controls.target.z}}),
    snapshot:()=>current?.data,
    captureCanvas:()=>{if(pending!==null)cancelAnimationFrame(pending);render();return renderer.domElement.toDataURL('image/png');},
    screenPoint:(id,dx=0,dz=0)=>{
      const tile = current?.data.tiles[current.byId.get(id)]; if (!tile) return null;
      const p = centerOf(tile), point = new THREE.Vector3(p.x+dx,heightOf(tile)+0.01,p.z+dz);
      camera.updateMatrixWorld(); point.project(camera); const rect=renderer.domElement.getBoundingClientRect();
      return {x:rect.left+(point.x+1)*rect.width/2,y:rect.top+(1-point.y)*rect.height/2};
    },
  });
  window.addEventListener('pagehide',()=>{
    if(pending!==null)cancelAnimationFrame(pending);controls.dispose();disposeGroup(current?.group);
    annotations.dispose();planning.dispose();for(const [control,change]of layerControls)control.removeEventListener('change',change);
    selectionOverlay.remove();renderer.dispose();
    window.removeEventListener('resize',resize);
  },{once:true});
  resize();
  if(document.querySelector('meta[name="map-live"]')?.content==='1')await startLive(window.mapPreview);
  else {
    const response = await fetch('./local/scene.json',{cache:'no-store'});
    if (!response.ok) throw Error('No map snapshot is loaded. Use Open snapshot to choose an exported map.');
    load(await response.json());
  }
  document.documentElement.dataset.ready = 'true';
}

start().catch(failure=>{error(failure.message || 'The map preview could not start.');document.documentElement.dataset.ready='error';});
