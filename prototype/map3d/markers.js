import * as THREE from 'three';
import {centerOf,heightOf,LANDMARK_KINDS,MARKER_NAMES} from './scene.js';
import {addInstances} from './artwork.js';
import {decorationAllowed} from './topology.js';

export const MAX_MAP_MARKERS=4;
const SHAPES=Object.freeze({
  cave:'M2 12L3 7L7 2L11 7L12 12H9V9Q7 5 5 9V12Z',
  henge:'M2 4H12V6H2ZM3 6H5V12H3ZM9 6H11V12H9Z',
  igloo:'M1 11A6 6 0 0 1 13 11H9V8H6V11Z',lake:'M1 8Q4 3 7 6T13 7L11 11H3Z',
  lith:'M5 2L9 1L10 12H4Z',temple:'M1 5L7 1L13 5ZM2 12H12M3 6V11M7 6V11M11 6V11',
  ruins:'M2 12V7H5V3H8V8H11V12M4 5L6 4M9 4L11 2',tower:'M3 1V4H5V1H9V4H11V1V12H3ZM6 8H8V12H6Z',
  weirwood:'M7 12V6M7 8L3 5M7 7L11 4M2 5L1 3L4 1L7 2L10 1L13 4L11 6L8 5L6 6Z',
  landmark:'M7 1L13 7L7 13L1 7ZM7 4V8M7 10V11',
  'item-ground':'M7 1L12 6L7 13L2 6ZM2 6H12M5 2L4 6L7 13L10 6L9 2',
  'item-carried':'M7 1L12 6L7 13L2 6ZM4 6H10M4 4L10 10',
  'character-own':'M7 1A2 2 0 1 0 7 5A2 2 0 1 0 7 1M3 12V9Q7 4 11 9V12Z',
  'character-ally':'M5 2A2 2 0 1 0 5 6A2 2 0 1 0 5 2M1 12V10Q5 6 9 10V12M10 3V7M8 5H12',
  'character-other':'M7 1A2 2 0 1 0 7 5A2 2 0 1 0 7 1M3 12V9Q7 4 11 9V12M1 1L3 3',
  npc:'M3 3L5 1L7 3L9 1L11 3L10 7H4ZM5 8V12M9 8V12M4 10H10',
  combat:'M2 1L12 12M12 1L2 12M1 9L5 13M9 13L13 9',
  'combat-army':'M2 1L12 12M12 1L2 12M1 9L5 13M9 13L13 9M5 2H9',
  'combat-navy':'M2 2L12 10M12 2L2 10M1 11Q4 14 7 11Q10 14 13 11',
  overrun:'M7 1L8 5L12 2L10 6L14 7L10 8L12 12L8 10L7 14L6 10L2 12L4 8L0 7L4 6L2 2L6 5Z',
  ships:'M2 9H12L10 12H4ZM7 1V8M6 2L2 7H6ZM8 3L11 7H8Z',
  camping:'M1 12L7 2L13 12ZM7 5V12M5 12L7 8L9 12',
  goldmine:'M2 12L4 5L7 2L10 5L12 12ZM5 12V9Q7 6 9 9V12M2 3L6 1M4 1L9 6',
});
export function markerLabel(marker){return `${MARKER_NAMES[marker.kind]}${marker.spent?' (spent)':''}`;}
export function mapMarkerInfo(tile,modeled=new Set()){
  const priority=kind=>kind==='goldmine'||kind.startsWith('item-')?0:LANDMARK_KINDS.includes(kind)?1:kind.startsWith('combat')||kind==='overrun'?2:3;
  const markers=tile.markers.filter(m=>m.kind!=='nation-label'&&!modeled.has(`${tile.id}:${m.kind}`)).sort((a,b)=>priority(a.kind)-priority(b.kind)||a.kind.localeCompare(b.kind));
  return {shown:markers.slice(0,MAX_MAP_MARKERS),more:Math.max(0,markers.length-MAX_MAP_MARKERS),total:markers.length};
}
export function markerIcon(marker){
  const ns='http://www.w3.org/2000/svg',svg=document.createElementNS(ns,'svg');
  svg.setAttribute('viewBox','-2 -2 18 18');svg.setAttribute('width','19');svg.setAttribute('height','19');
  svg.classList.add('map-marker');svg.dataset.kind=marker.kind;svg.classList.toggle('spent',marker.spent);
  const title=document.createElementNS(ns,'title');title.textContent=markerLabel(marker);
  const back=document.createElementNS(ns,'rect');for(const[k,v]of Object.entries({x:-1,y:-1,width:16,height:16,rx:3}))back.setAttribute(k,v);
  const path=document.createElementNS(ns,'path');path.setAttribute('d',SHAPES[marker.kind]||SHAPES.landmark);
  path.setAttribute('fill','none');path.setAttribute('stroke-width','1.4');path.setAttribute('stroke-linejoin','round');path.setAttribute('stroke-linecap','round');
  svg.append(title,back,path);return svg;
}

/** Original batched low-poly landmark miniatures. Gameplay is still determined by hex IDs. */
export function addLandmarkModels(parent,data){
  const group=new THREE.Group();group.name='landmark-models';parent.add(group);
  const boxes=[],stone=[],domes=[],water=[],boughs=[],leaves=[];
  const put=(to,x,y,z,scale,color,rotation=0)=>to.push({position:[x,y,z],scale,color,rotation});
  let count=0;const modeled=new Set();
  for(const tile of data.tiles){
    const marks=tile.markers.filter(m=>LANDMARK_KINDS.includes(m.kind));if(!marks.length)continue;
    const center=centerOf(tile),base=heightOf(tile);
    marks.forEach((marker,index)=>{
      const small=(marks.length>1||tile.settlement||tile.fort||(tile.roads||'').length) ? .55 : 1,angle=index*2.4;
      const candidates=marks.length>1?[[Math.cos(angle)*.40,Math.sin(angle)*.35]]:[[0,0],[.45,.15],[-.45,.15],[0,-.5],[.4,-.35],[-.4,-.35],[0,.5]];
      const position=candidates.find(([x,z])=>decorationAllowed({...tile,markers:[]},x,z,.45*small));
      if(!position)return; // In a crowded hex retain the readable symbol rather than cover a reported road.
      count++;modeled.add(`${tile.id}:${marker.kind}`);const x=center.x+position[0],z=center.z+position[1],y=base;
      const color=marker.spent?'#96978d':'#b6b8a5';
      const box=(dx,dy,dz,sx,sy,sz,c=color)=>put(boxes,x+dx*small,y+dy*small,z+dz*small,[sx*small,sy*small,sz*small],c);
      const rock=(dx,dy,dz,sx,sy,sz)=>put(stone,x+dx*small,y+dy*small,z+dz*small,[sx*small,sy*small,sz*small],color);
      switch(marker.kind){
        case 'cave':rock(-.25,.22,0,.25,.46,.32);rock(.25,.22,0,.25,.46,.32);rock(0,.43,0,.6,.25,.37);
          box(0,.16,.10,.30,.31,.04,'#283331');break;
        case 'henge':for(let i=0;i<6;i++){const a=i*Math.PI/3;box(Math.cos(a)*.36,.22,Math.sin(a)*.31,.11,.44,.13);}
          box(0,.47,-.26,.55,.11,.15);break;
        case 'igloo':put(domes,x,y,z,[.44*small,.40*small,.40*small],marker.spent?'#a8b3b3':'#e0ece7');box(0,.10,.36,.19,.21,.20,'#506d77');break;
        case 'lake':put(water,x,y+.018,z,[.65*small,.025,.47*small],'#529fb8');rock(.29,.045,-.20,.18,.10,.13);break;
        case 'lith':rock(-.08,.35,0,.26,.75,.23);rock(.22,.15,.08,.13,.32,.13);break;
        case 'temple':box(0,.04,0,.79,.08,.60);for(const dx of [-.27,0,.27])for(const dz of [-.18,.18])box(dx,.27,dz,.08,.43,.08);
          box(0,.51,0,.79,.10,.60);box(0,.59,0,.55,.09,.42);break;
        case 'ruins':for(let i=0;i<5;i++)box((i%3-1)*.22,.08+(i%2)*.08,(Math.floor(i/3)-.5)*.25,.14,.16+(i%2)*.16,.17);
          box(-.23,.33,-.18,.11,.65,.13);break;
        case 'tower':box(0,.35,0,.39,.70,.36);box(0,.69,0,.46,.12,.44);
          for(const dx of [-.17,.17])for(const dz of [-.16,.16])box(dx,.80,dz,.09,.15,.09);box(0,.18,.19,.12,.30,.025,'#33413c');break;
        case 'weirwood':put(boughs,x,y+.30,z,[.09*small,.60*small,.09*small],'#d9d8c5');
          for(let i=0;i<4;i++){const a=i*1.7;put(leaves,x+Math.cos(a)*.18*small,y+.65*small,z+Math.sin(a)*.18*small,[.37*small,.28*small,.32*small],marker.spent?'#86766c':'#a94a46');}break;
        default:rock(0,.20,0,.35,.43,.30);box(0,.44,0,.12,.10,.12,'#e7d9a4');
      }
    });
  }
  addInstances(new THREE.BoxGeometry(1,1,1),'#b6b8a5',boxes,group,'landmark-stone');
  addInstances(new THREE.DodecahedronGeometry(.5,0),'#b6b8a5',stone,group,'landmark-rock');
  addInstances(new THREE.SphereGeometry(1,8,4,0,Math.PI*2,0,Math.PI/2),'#e0ece7',domes,group,'landmark-igloo');
  addInstances(new THREE.CylinderGeometry(.5,.5,1,10),'#529fb8',water,group,'landmark-lake');
  addInstances(new THREE.CylinderGeometry(.5,.6,1,5),'#d9d8c5',boughs,group,'landmark-tree');
  addInstances(new THREE.DodecahedronGeometry(.5,0),'#a94a46',leaves,group,'landmark-leaves');
  return {group,count,modeled};
}
