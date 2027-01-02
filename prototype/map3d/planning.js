import * as THREE from 'three';
import {centerOf,heightOf} from './scene.js';
import {CORNERS,edgeOf} from './topology.js';

const NS='http://www.w3.org/2000/svg';
const svg=(tag,attributes={})=>{const node=document.createElementNS(NS,tag);for(const [key,value]of Object.entries(attributes))node.setAttribute(key,String(value));return node;};
const freeze=Object.freeze;

export function validateRanges(value,data,origin) {
  const exact=(o,keys)=>o&&typeof o==='object'&&!Array.isArray(o)&&Object.keys(o).length===keys.length&&keys.every(k=>Object.hasOwn(o,k));
  if(!exact(value,['origin','rings'])||value.origin!==origin||!Array.isArray(value.rings)||value.rings.length!==5)throw Error('Invalid range response.');
  const byId=new Map(data.tiles.map(t=>[t.id,t])),seen=new Set();let total=0;
  const rings=value.rings.map(ring=>{
    if(!exact(ring,['distance','color','loops','corners'])||![8,12,16,20,24].includes(ring.distance)||seen.has(ring.distance)
        ||typeof ring.color!=='string'||ring.color.length!==7||!/^#[0-9a-f]{6}$/i.test(ring.color)
        ||!Array.isArray(ring.loops)||ring.loops.length>10000||!Array.isArray(ring.corners)||ring.corners.length>6)throw Error('Invalid range contour.');
    seen.add(ring.distance);
    const loops=ring.loops.map(loop=>{
      if(!Array.isArray(loop)||loop.length<3||loop.length>50000)throw Error('Invalid contour loop.');
      total+=loop.length;if(total>50000)throw Error('Range response too large.');
      return freeze(loop.map(point=>{
        if(!Array.isArray(point)||point.length!==2||!point.every(Number.isFinite)||point[0]<-1||point[0]>198||point[1]<-1||point[1]>148)throw Error('Invalid contour vertex.');
        return freeze([...point]);
      }));
    });
    const cornerIds=new Set(),corners=ring.corners.map(corner=>{
      if(!exact(corner,['id','x','z'])||!byId.has(corner.id)||cornerIds.has(corner.id))throw Error('Invalid range corner.');
      const p=centerOf(byId.get(corner.id));if(corner.x!==p.x||corner.z!==p.z)throw Error('Wrong corner projection.');
      cornerIds.add(corner.id);return freeze({...corner});
    });
    return freeze({...ring,loops:freeze(loops),corners:freeze(corners)});
  });
  return freeze({origin,rings:freeze(rings)});
}

export class PlanningOverlay {
  constructor(viewport,redraw,selected) {
    this.viewport=viewport;this.redraw=redraw;this.selected=selected;this.data=null;this.ranges=null;this.generation=0;
    this.enabled={ranges:false,travel:false,trails:false};this.mode='off';this.profile=0;this.controller=null;this.cache=new Map();
    this.root=svg('svg',{'class':'planning-overlay','aria-hidden':'true'});viewport.prepend(this.root);this.vector=new THREE.Vector3();
    this.controls=[];
    for(const key of Object.keys(this.enabled))this.listen(document.querySelector(`#layer-${key}`),'change',event=>{
      this.enabled[key]=event.target.checked;if(key==='ranges')this.requestRanges();this.redraw();this.describe();
    });
    this.listen(document.querySelector('#development-mode'),'change',event=>{this.mode=event.target.value;this.redraw();this.describe();});
    this.listen(document.querySelector('#development-profile'),'change',event=>{this.profile=Number(event.target.value);this.redraw();this.describe();});
  }
  listen(node,type,listener){node.addEventListener(type,listener);this.controls.push([node,type,listener]);}
  clearRequest(){this.generation++;this.controller?.abort();this.controller=null;this.ranges=null;}
  setData(data){
    this.clearRequest();this.data=data;this.cache.clear();this.root.replaceChildren();
    this.byId=new Map(data.tiles.map(t=>[t.id,t]));this.heights=new Map();
    for(const tile of data.tiles){const p=centerOf(tile);for(const [dx,dz]of CORNERS){const key=`${p.x+dx},${p.z+dz}`;
      this.heights.set(key,Math.max(this.heights.get(key)||0,heightOf(tile)));}}
    this.profile=0;const options=document.querySelector('#development-profile');options.replaceChildren();
    for(const [index,profile]of (data.planning?.profiles||[]).entries()){
      const option=document.createElement('option');option.value=String(index);option.textContent=profile.label;options.append(option);
    }
    if(!options.options.length){const option=document.createElement('option');option.textContent='Report data unavailable';options.append(option);}
    options.disabled=!data.planning;document.querySelector('#development-mode').disabled=!data.planning;
    this.profiles=(data.planning?.profiles||[]).map(p=>new Map(p.entries.map(e=>[e.id,e])));
    this.gridPromise=crypto.subtle.digest('SHA-256',new TextEncoder().encode(data.tiles.map(t=>t.id).sort().join(',')))
      .then(bytes=>[...new Uint8Array(bytes)].map(n=>n.toString(16).padStart(2,'0')).join(''));
    document.querySelector('#range-note').textContent=this.enabled.ranges?'Select a hex for distance rings.':'';this.describe();
  }
  selectionChanged(){this.requestRanges();this.describe();}
  async requestRanges(){
    this.clearRequest();const generation=this.generation,id=this.selected(),data=this.data;
    const note=document.querySelector('#range-note');
    if(!this.enabled.ranges||!data){note.textContent='';this.redraw();return;}
    if(!id){note.textContent='Select a hex for distance rings.';this.redraw();return;}
    note.textContent=`Distance center ${id} · calculating…`;const controller=new AbortController();this.controller=controller;
    try {
      const key=await this.gridPromise;if(controller.signal.aborted)return;
      let ranges=this.cache.get(id);
      if(!ranges){
        let response;
        for(let attempt=0;attempt<6;attempt++){
          response=await fetch(`./ranges/${key}/${id}`,{signal:controller.signal,cache:'no-store'});
          if(response.status!==503||attempt===5)break;
          await new Promise(resolve=>setTimeout(resolve,Math.min(1200,150*2**attempt)));if(controller.signal.aborted)return;
        }
        if(!response.ok)throw Error(response.status===409?'Ranges belong to the currently served map; relaunch this report.':'Range helper unavailable. Rebuild and relaunch the preview.');
        const text=await response.text();if(text.length>1_000_000)throw Error('Range response too large.');
        ranges=validateRanges(JSON.parse(text),data,id);
      }
      if(controller.signal.aborted||generation!==this.generation||data!==this.data)return;
      this.cache.set(id,ranges);if(this.cache.size>16)this.cache.delete(this.cache.keys().next().value);
      this.ranges=ranges;note.textContent=`Distance center ${id} · 8 / 12 / 16 / 20 / 24 hexes`;
    }catch(failure){if(!controller.signal.aborted&&generation===this.generation)note.textContent=failure.message||'Range unavailable.';}
    finally {if(generation===this.generation)this.redraw();}
  }
  dispose(){this.clearRequest();this.root.remove();for(const [node,type,listener]of this.controls)node.removeEventListener(type,listener);}
  stats(){return {rangeCenter:this.ranges?.origin||null,rings:this.ranges?.rings.length||0,mode:this.mode,profile:this.profile,
    travel:this.enabled.travel,trails:this.enabled.trails,paths:this.root.querySelectorAll('path').length,labels:this.root.querySelectorAll('text').length};}
  describe(){
    const node=document.querySelector('#planning-info'),id=this.selected(),plan=this.data?.planning;
    document.querySelector('#planning-key').textContent=plan&&this.mode!=='off'?'City potential: white = Metropolis · green = Burgh · amber = Town-only. Current report.':'';
    if(!plan||this.mode==='off'){node.textContent='';return;}
    const entry=this.profiles[this.profile]?.get(id),parts=[plan.proximity?'Known proximity limits apply.':'This game has no city proximity limit.'];
    if(entry){
      parts.push(`City relation: ${entry.relation.toLowerCase()}.`);
      for(const [key,label]of [['burgh','Burgh'],['metropolis','Metropolis']]){
        const blocker=entry[`${key}Blocker`],city=blocker?this.byId.get(blocker)?.city:null;
        parts.push(`${label}: ${entry[key]==='ALREADY'?'already this size or larger':entry[key]==='BLOCKED'?`blocked by ${city?.name||'reported city'} (${blocker})`:'no known proximity blocker'}.`);
      }
    }
    parts.push('Proximity only; founding, resources and order checks still apply. Hidden cities may block growth.');node.textContent=parts.join(' ');
  }
  update(camera){
    this.root.replaceChildren();if(!this.data)return;
    const width=this.viewport.clientWidth,height=this.viewport.clientHeight;this.root.setAttribute('viewBox',`0 0 ${width} ${height}`);
    const point=(x,y,z)=>{this.vector.set(x,y,z).project(camera);return [(this.vector.x+1)*width/2,(1-this.vector.y)*height/2];};
    const atVertex=(x,z)=>point(x,(this.heights.get(`${x},${z}`)||.2)+.045,z);
    const atCenter=(id)=>{const tile=this.byId.get(id),p=centerOf(tile);return point(p.x,heightOf(tile)+.10,p.z);};
    const path=(points,close=false)=>points.map((p,i)=>`${i?'L':'M'}${p[0].toFixed(2)},${p[1].toFixed(2)}`).join('')+(close?'Z':'');
    const stroke=(d,color,width=2.3,dash='')=>{
      if(!d)return;
      for(const [paint,size]of [['#172c2bcc',width+2.4],[color,width]])this.root.append(svg('path',{d,fill:'none',stroke:paint,'stroke-width':size,
        'stroke-linejoin':'round','stroke-linecap':'round',...(dash?{'stroke-dasharray':dash}:{})}));
    };
    const text=(value,p,color)=>{const node=svg('text',{x:p[0],y:p[1],fill:color,'text-anchor':'middle','paint-order':'stroke',stroke:'#172c2b','stroke-width':3.5,'stroke-linejoin':'round','font-size':12,'font-weight':700});node.textContent=value;this.root.append(node);};
    const plan=this.data.planning;
    if(plan&&this.mode!=='off'){
      const colors={3:plan.colors.town,4:plan.colors.burgh,5:plan.colors.metropolis},boundaries=new Map();
      for(const entry of plan.profiles[this.profile].entries){
        if(entry.potential<=entry.size||entry.potential<(this.mode==='all'?3:4))continue;
        const tile=this.byId.get(entry.id),p=centerOf(tile),color=colors[entry.potential];
        if(entry.relation==='EMPTY'){
          if(!plan.proximity)continue;
          const fill=path(CORNERS.map(([x,z])=>point(p.x+x,heightOf(tile)+.045,p.z+z)),true);
          this.root.append(svg('path',{d:fill,fill:color,'fill-opacity':.065,stroke:'none'}));
          let edges=boundaries.get(entry.potential);if(!edges){edges=new Map();boundaries.set(entry.potential,edges);}
          for(let direction=1;direction<=6;direction++){const edge=edgeOf(tile,direction);if(edges.has(edge.key))edges.delete(edge.key);else edges.set(edge.key,edge);}
        }else stroke(path(CORNERS.map(([x,z])=>point(p.x+x*.76,heightOf(tile)+.06,p.z+z*.76)),true),color,2.8);
      }
      for(const [potential,edges]of boundaries){const d=[...edges.values()].map(edge=>path([atVertex(edge.start.x,edge.start.z),atVertex(edge.end.x,edge.end.z)])).join('');stroke(d,colors[potential],1);}
    }
    if(plan&&this.enabled.trails){
      for(const trail of plan.trails){const tile=this.byId.get(trail.id),p=centerOf(tile),origin=atCenter(trail.id);
        for(const flag of trail.directions){const edge=edgeOf(tile,Number(flag));stroke(path([origin,point(p.x+((edge.start.x+edge.end.x)/2-p.x)*.6,heightOf(tile)+.1,p.z+((edge.start.z+edge.end.z)/2-p.z)*.6)]),'#ccb998',1.5,'2 4');}}
    }
    if(plan&&this.enabled.travel&&this.data.appearance?.pastTravel!==false)for(const route of plan.travel){
      const a=atCenter(route.from),b=atCenter(route.to);stroke(path([a,b]),'#89cdf8',2,'6 4');
      const angle=Math.atan2(b[1]-a[1],b[0]-a[0]),ends=[b,[b[0]-10*Math.cos(angle-.4),b[1]-10*Math.sin(angle-.4)],
        [b[0]-10*Math.cos(angle+.4),b[1]-10*Math.sin(angle+.4)]];
      this.root.append(svg('path',{d:path(ends,true),fill:'#89cdf8',stroke:'#172c2b','stroke-width':1}));
      if(route.count>1)text(`×${route.count}`,[(a[0]+b[0])/2,(a[1]+b[1])/2],'#d6efff');
    }
    if(this.enabled.ranges&&this.ranges)for(const ring of this.ranges.rings){
      stroke(ring.loops.map(loop=>path(loop.map(([x,z])=>atVertex(x,z)),true)).join(''),ring.color,2.6);
      for(const corner of ring.corners)text(String(ring.distance),atCenter(corner.id),ring.color);
    }
  }
}
