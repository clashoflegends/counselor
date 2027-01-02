import * as THREE from 'three';
import { centerOf, heightOf } from './scene.js';
import { CORNERS } from './topology.js';
import {mapMarkerInfo,markerIcon,markerLabel} from './markers.js';

export const MAX_FORCE_MARKERS=8;
export function forceMarkerInfo(tile) {
  return {shown:tile.forces.slice(0,MAX_FORCE_MARKERS),moreGroups:Math.max(0,tile.forces.length-MAX_FORCE_MARKERS),
    reportedObjects:tile.forces.reduce((sum,force)=>sum+force.count,0)};
}

export function ownershipGeometry(data) {
  const group=new THREE.Group(),vertices=[],colors=[];
  for(const tile of data.tiles) {
    if(!tile.city?.nation)continue;
    const center=centerOf(tile),height=heightOf(tile)+.035;
    for(const [radius,width,color] of [[.88,.05,tile.city.border],[.88,.026,tile.city.fill]]) {
      const rgb=new THREE.Color(color);
      for(let i=0;i<6;i++) {
        const a=CORNERS[i],b=CORNERS[(i+1)%6];
        const points=[[a[0]*(radius-width),a[1]*(radius-width)],[a[0]*(radius+width),a[1]*(radius+width)],
          [b[0]*(radius-width),b[1]*(radius-width)],[b[0]*(radius+width),b[1]*(radius+width)]];
        for(const index of [0,1,2,1,3,2]) {
          vertices.push(center.x+points[index][0],height+(width<.04?.003:0),center.z+points[index][1]);
          colors.push(rgb.r,rgb.g,rgb.b);
        }
      }
    }
  }
  if(vertices.length) {
    const geometry=new THREE.BufferGeometry(); geometry.setAttribute('position',new THREE.Float32BufferAttribute(vertices,3));
    geometry.setAttribute('color',new THREE.Float32BufferAttribute(colors,3));
    group.add(new THREE.Mesh(geometry,new THREE.MeshBasicMaterial({vertexColors:true,side:THREE.DoubleSide})));
  }
  return group;
}

function forceIcon(force) {
  const svg=document.createElementNS('http://www.w3.org/2000/svg','svg');
  svg.setAttribute('viewBox','0 0 14 14');svg.setAttribute('width','14');svg.setAttribute('height','14');
  const outline=document.createElementNS(svg.namespaceURI,'path');
  const path=force.kind==='navy'?'M7 1L13 12H1Z':force.kind==='army'?'M7 1a6 6 0 1 0 0 12a6 6 0 1 0 0-12':'M7 1L13 7L7 13L1 7Z';
  outline.setAttribute('d',path);outline.setAttribute('fill',force.fill);outline.setAttribute('stroke','#fff');outline.setAttribute('stroke-width','3');
  const inner=outline.cloneNode();inner.setAttribute('stroke',force.border);inner.setAttribute('stroke-width','1.2');
  const title=document.createElementNS(svg.namespaceURI,'title');title.textContent=force.count>1?`${force.nation}: ${force.count} reported forces (${force.kind==='navy'?'navy present':force.kind})`:`${force.nation}: reported ${force.kind}`;
  svg.append(title,outline,inner); return svg;
}

/** Screen-space annotations: no textures, no separate animation loop, no clickable map obstruction. */
export class TacticalOverlay {
  constructor(viewport) {
    this.viewport=viewport;this.root=document.createElement('div');this.root.className='map-annotations';
    this.root.setAttribute('aria-hidden','true');viewport.append(this.root);this.nodes=new Map();this.tiles=[];
    this.vector=new THREE.Vector3();
  }
  setData(data,modeled=new Set()) {this.root.replaceChildren();this.nodes.clear();this.tiles=data.tiles;this.modeled=modeled;}
  dispose() {this.root.remove();this.nodes.clear();this.tiles=[];}
  stats() {return {nodes:this.nodes.size,coordinates:this.root.querySelectorAll('.hex-coordinate:not([hidden])').length,
    names:this.root.querySelectorAll('.city-name:not([hidden])').length};}
  entry(tile) {
    let entry=this.nodes.get(tile.id);
    if(entry)return entry;
    const root=document.createElement('div'),coordinate=document.createElement('span'),name=document.createElement('span'),forces=document.createElement('span'),markers=document.createElement('span');
    root.dataset.hex=tile.id;coordinate.className='hex-coordinate';name.className='city-name';forces.className='force-markers';
    markers.className='map-markers';
    coordinate.textContent=tile.id;
    const goldmine=tile.markers?.some(m=>m.kind==='goldmine'),nationLabel=tile.markers?.some(m=>m.kind==='nation-label');
    name.textContent=tile.city ? `${tile.city.capital&&!goldmine?'★ ':''}${tile.city.docks&&!goldmine?'⚓ ':''}${nationLabel?tile.city.nation:tile.city.name}` :
      (tile.markers||[]).filter(m=>['cave','henge','igloo','lake','lith','temple','ruins','tower','weirwood','landmark'].includes(m.kind)).map(markerLabel).join(' · ');
    name.classList.toggle('historical',!tile.visible);name.classList.toggle('hidden-city',!!tile.city?.hidden);
    const info=forceMarkerInfo(tile);
    for(const force of info.shown)forces.append(forceIcon(force));
    if(info.moreGroups) {const more=document.createElement('span');more.className='more-forces';more.textContent=`+${info.moreGroups}`;forces.append(more);}
    const other=mapMarkerInfo(tile,this.modeled);for(const marker of other.shown)markers.append(markerIcon(marker));
    if(other.more){const more=document.createElement('span');more.className='more-markers';more.textContent=`+${other.more}`;markers.append(more);}
    root.append(coordinate,name,forces,markers);this.root.append(root);entry={root,coordinate,name,forces,markers};this.nodes.set(tile.id,entry);return entry;
  }
  update(camera,selected,layers) {
    const width=this.viewport.clientWidth,height=this.viewport.clientHeight;
    const pitch=width*2*camera.zoom/(camera.right-camera.left),active=new Set(),nameBoxes=[];
    camera.updateMatrixWorld();
    const project=(tile,dy,dz)=>{
      const p=centerOf(tile);this.vector.set(p.x,heightOf(tile)+dy,p.z+dz).project(camera);
      return {x:(this.vector.x+1)*width/2,y:(1-this.vector.y)*height/2,z:this.vector.z};
    };
    const place=(node,p)=>{node.style.transform=`translate(${p.x}px,${p.y}px) translate(-50%,-50%)`;};
    const ordered=selected ? [...this.tiles.filter(t=>t.id===selected),...this.tiles.filter(t=>t.id!==selected)] : this.tiles;
    for(const tile of ordered) {
      const point=project(tile,.1,0);
      if(point.z < -1 || point.z > 1 || point.x < -90 || point.x > width+90 || point.y < -70 || point.y > height+70)continue;
      const coordinates=layers.coordinates&&(pitch>=48||tile.id===selected);
      const names=layers.names&&(tile.city||layers.markers&&tile.markers?.length)&&(pitch>=46||tile.id===selected);
      const forces=layers.forces&&tile.forces.length&&(pitch>=34||tile.id===selected);
      const markers=layers.markers&&tile.markers?.length&&(pitch>=50||tile.id===selected);
      if(!coordinates&&!names&&!forces&&!markers)continue;
      if(active.size>=2048)break;
      active.add(tile.id);const entry=this.entry(tile);
      entry.coordinate.hidden=!coordinates;entry.name.hidden=!names||!entry.name.textContent;entry.forces.hidden=!forces;entry.markers.hidden=!markers;
      entry.coordinate.classList.toggle('selected',tile.id===selected);
      if(coordinates)place(entry.coordinate,project(tile,.05,-.66));
      if(names) {
        const landmark=!tile.city&&tile.markers?.some(m=>this.modeled.has(`${tile.id}:${m.kind}`));
        const p=landmark?project(tile,.04,entry.markers.childElementCount?1.20:.70):project(tile,.65,.1),w=Math.min(138,Math.max(36,[...entry.name.textContent].length*5.8));
        const box={left:p.x-w/2,right:p.x+w/2,top:p.y-8,bottom:p.y+8};
        if(tile.id!==selected&&nameBoxes.some(b=>box.left<b.right+3&&box.right>b.left-3&&box.top<b.bottom&&box.bottom>b.top))entry.name.hidden=true;
        else {nameBoxes.push(box);place(entry.name,p);}
      }
      if(forces)place(entry.forces,project(tile,.12,.68));
      if(markers)place(entry.markers,project(tile,.14,tile.markers?.some(m=>this.modeled.has(`${tile.id}:${m.kind}`)) ? .60 : -.24));
    }
    for(const [id,entry]of this.nodes)if(!active.has(id)){entry.root.remove();this.nodes.delete(id);}
  }
}
