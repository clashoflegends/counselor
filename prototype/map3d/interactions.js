import {validateScene} from './scene.js';
const NS='http://www.w3.org/2000/svg';
const node=(tag,attrs={})=>{const n=document.createElementNS(NS,tag);for(const[k,v]of Object.entries(attrs))n.setAttribute(k,String(v));return n;};
export function validateOverlay(value,scene){
  const exact=(v,keys)=>v&&typeof v==='object'&&!Array.isArray(v)&&Object.keys(v).length===keys.length&&keys.every(k=>Object.hasOwn(v,k));
  const point=p=>Array.isArray(p)&&p.length===2&&p.every(Number.isFinite)&&p[0]>=-2&&p[0]<=200&&p[1]>=-2&&p[1]<=150;
  let vertices=0;const loops=v=>Array.isArray(v)&&v.length<=10000&&v.every(l=>Array.isArray(l)&&l.length>=3&&l.every(p=>++vertices<=100000&&point(p)));
  const ids=new Set(scene.tiles.map(t=>t.id));
  const keys=['costs','range','rings','routes','menu','projected'];if(value&&Object.hasOwn(value,'errors'))keys.push('errors');
  for(const key of ['graphics','animated','routeDetails'])if(value&&Object.hasOwn(value,key))keys.push(key);
  if(!exact(value,keys)||value.errors!==undefined&&(!Number.isSafeInteger(value.errors)||value.errors<0)||!Array.isArray(value.costs)||value.costs.length>10000
      ||!value.costs.every(c=>Array.isArray(c)&&c.length===5&&point(c.slice(0,2))&&Number.isSafeInteger(c[2])&&Math.abs(c[2])<100000
        &&(c[3]===null||Number.isSafeInteger(c[3])&&c[3]>=0&&c[3]<100000)&&typeof c[4]==='boolean')||!loops(value.range)
      ||!Array.isArray(value.rings)||value.rings.length>5||!value.rings.every(r=>exact(r,['distance','color','loops','corners'])
        &&[8,12,16,20,24].includes(r.distance)&&typeof r.color==='string'&&/^#[a-f0-9]{6}$/i.test(r.color)&&loops(r.loops)&&Array.isArray(r.corners)&&r.corners.length<=6&&r.corners.every(point))
      ||!Array.isArray(value.routes)||value.routes.length>10000||!value.routes.every(r=>Array.isArray(r)&&r.length>1&&r.length<=100&&r.every(id=>ids.has(id)))
      ||!Array.isArray(value.menu)||value.menu.length>8||!value.menu.every(m=>exact(m,['id','label'])&&['LOCAL_INFO','RANGE_PLOT','COMBAT_SIMULATOR',
        'COMBAT_SIMULATOR_NEW','LOCAL_CASUALTIES','ARMY_MOVEMENT_SIMULATOR','NAVY_MOVEMENT_SIMULATOR'].includes(m.id)&&typeof m.label==='string'&&m.label.length<=256))throw Error('Invalid live overlay.');
  if(value.graphics!==undefined&&(!Array.isArray(value.graphics)||value.graphics.length>5||!value.graphics.every(g=>exact(g,['kind','paths'])
      &&['scout-own','scout-ally','scout-overlap','converge','threat'].includes(g.kind)&&Array.isArray(g.paths)&&g.paths.length<=10000
      &&g.paths.every(path=>Array.isArray(path)&&path.length>=(g.kind==='converge'?2:3)&&path.every(p=>++vertices<=100000&&point(p))))))throw Error('Invalid tactical overlay.');
  if(value.animated!==undefined&&typeof value.animated!=='boolean')throw Error('Invalid animation setting.');
  if(value.routeDetails!==undefined&&(!Array.isArray(value.routeDetails)||value.routeDetails.length>10000||!value.routeDetails.every(r=>exact(r,['kind','color','points'])
      &&['army-own','army-ally','character-own','character-ally','transport','scout-own','scout-ally'].includes(r.kind)&&typeof r.color==='string'&&/^#[0-9a-f]{6}$/i.test(r.color)
      &&Array.isArray(r.points)&&r.points.length>=(r.kind.startsWith('scout')?1:2)&&r.points.length<=1000&&r.points.every(p=>++vertices<=100000&&point(p)))))throw Error('Invalid route drawing.');
  if(value.projected!==null)validateScene({...scene,planning:value.projected});
  return structuredClone(value);
}
export class LiveInteractions {
  constructor(view,send,report=()=>{}){
    this.report=report;this.errors=null;this.inputUntil=0;
    this.view=view;this.send=send;this.data=null;this.viewport=document.querySelector('#viewport');this.listeners=[];
    this.svg=node('svg',{'class':'planning-overlay live-overlay','aria-hidden':'true'});this.viewport.append(this.svg);
    this.menu=document.createElement('div');this.menu.className='live-radial';this.menu.hidden=true;this.menu.setAttribute('role','menu');this.viewport.append(this.menu);
    this.listen(window,'map-input',e=>{this.hide();this.submit('SELECT',e.detail.id);});
    this.listen(window,'map-context',e=>this.context(e.detail));this.listen(window,'map-render',()=>this.draw());
    this.listen(window,'keydown',e=>{if(e.key==='Escape')this.hide();});
    this.listen(document.querySelector('#return-2d'),'click',()=>this.send('RETURN_2D','none'));
    this.listen(document.querySelector('#live-orders'),'change',()=>this.view.redraw());
    this.listen(document.querySelector('#development-state'),'change',()=>this.preview());
    document.querySelector('#return-2d').hidden=false;document.querySelector('#live-orders-label').hidden=false;
  }
  listen(n,event,fn){n.addEventListener(event,fn);this.listeners.push([n,event,fn]);}
  submit(action,id){this.inputUntil=Date.now()+5000;this.send(action,id);}
  set(value){this.data=validateOverlay(value,this.view.snapshot());const errors=this.data.errors||0;
    if(this.errors!==null&&errors>this.errors&&Date.now()<this.inputUntil)this.report();this.errors=errors;
    const choice=document.querySelector('#development-state');choice.disabled=!this.data.projected;
    const entered=choice.value==='entered',key=JSON.stringify(this.data.projected);if(!this.data.projected)choice.value='current';
    if(entered&&key!==this.previewKey)this.preview();this.previewKey=key;this.hide();this.view.redraw();}
  preview(){this.view.planningState(document.querySelector('#development-state').value==='entered'?this.data?.projected:null);}
  clear(){this.data=null;this.previewKey=null;this.errors=null;this.inputUntil=0;this.svg.replaceChildren();this.hide();document.querySelector('#development-state').disabled=true;}
  hide(){this.menu.hidden=true;this.menu.replaceChildren();}
  context({id,x,y}){
    this.hide();if(!this.data)return;this.view.select(id);const rect=this.viewport.getBoundingClientRect();
    this.menu.style.left=`${Math.max(170,Math.min(rect.width-170,x-rect.left))}px`;this.menu.style.top=`${Math.max(170,Math.min(rect.height-170,y-rect.top))}px`;
    this.data.menu.forEach((item,i)=>{const button=document.createElement('button');button.type='button';button.textContent=item.label;button.setAttribute('role','menuitem');
      const angle=-Math.PI/2+i*2*Math.PI/this.data.menu.length;button.style.left=`${Math.cos(angle)*110}px`;button.style.top=`${Math.sin(angle)*110}px`;
      button.addEventListener('click',()=>{this.hide();this.submit('RADIAL_'+item.id,id);});this.menu.append(button);});
    this.menu.hidden=false;this.menu.querySelector('button')?.focus();
  }
  draw(){
    this.svg.replaceChildren();if(!this.data||!document.querySelector('#live-orders').checked)return;
    const r=this.viewport.getBoundingClientRect();this.svg.setAttribute('viewBox',`0 0 ${r.width} ${r.height}`);
    const projected=p=>{const v=this.view.screenWorld(p[0],p[1]);return v?[v.x-r.left,v.y-r.top]:[0,0];};
    const path=points=>points.map((p,i)=>`${i?'L':'M'}${p.map(n=>n.toFixed(2)).join(',')}`).join('');
    const stroke=(d,color,dash='')=>{const rgb=[1,3,5].map(i=>parseInt(color.slice(i,i+2),16)/255),light=rgb[0]*.2126+rgb[1]*.7152+rgb[2]*.0722;
      for(const[c,w]of [[light<.45?'#f4f3e7':'#132e2c',5],[color,2.5]])this.svg.append(node('path',{d,fill:'none',stroke:c,'stroke-width':w,'stroke-dasharray':dash,'stroke-linejoin':'round'}));};
    const text=(p,value,color)=>{const n=node('text',{x:p[0],y:p[1],fill:color,'text-anchor':'middle','paint-order':'stroke',stroke:'#142e2c','stroke-width':3.5,'font-size':12,'font-weight':700});n.textContent=value;this.svg.append(n);};
    for(const loop of this.data.range)stroke(path(loop.map(projected))+'Z',this.view.snapshot().appearance.range);
    for(const ring of this.data.rings){for(const loop of ring.loops)stroke(path(loop.map(projected))+'Z',ring.color);for(const c of ring.corners)text(projected(c),ring.distance,ring.color);}
    if(this.data.routeDetails){
      for(const route of this.data.routeDetails){
        const points=route.points.map(projected),end=points.at(-1);
        if(route.kind.startsWith('scout'))this.svg.append(node('ellipse',{cx:end[0],cy:end[1],rx:12,ry:7,fill:'none',stroke:route.color,'stroke-width':2.5,'stroke-dasharray':route.kind==='scout-own'?'8 6':'3 4'}));
        else{stroke(path(points),route.color,'6 4');
          if(route.kind==='transport'){
            const g=node('g',{'class':'transport-marker',transform:`translate(${end[0]},${end[1]})`});
            g.append(node('rect',{x:-7,y:-7,width:14,height:8,rx:1,fill:'#d9bd75',stroke:'#273f39','stroke-width':1.5}));
            for(const x of [-4,4])g.append(node('circle',{cx:x,cy:3,r:2,fill:'#273f39'}));this.svg.append(g);
          }
        }
      }
    }else for(const route of this.data.routes){const points=route.map(id=>this.view.screenPoint(id)).filter(Boolean).map(p=>[p.x-r.left,p.y-r.top]);if(points.length>1)stroke(path(points),'#78d9ff','6 4');}
    for(const graphic of this.data.graphics||[]){
      for(const loop of graphic.paths){
        const points=loop.map(projected),end=points.at(-1);let element;
        if(graphic.kind==='converge'){
          element=node('path',{d:path(points)+'Z',fill:'#eb28e1',stroke:'#fff','stroke-width':1.2});
        }else if(graphic.kind==='scout-overlap')element=node('path',{d:path(points)+'Z',fill:'#eb28e1','fill-opacity':.23,stroke:'none'});
        else{element=node('path',{d:path(points)+'Z',fill:'none',stroke:graphic.kind==='threat'?'#eb3c3c':'#eb28e1','stroke-width':graphic.kind==='threat'?3:2.5,
          'stroke-dasharray':graphic.kind==='scout-own'?'9 7':graphic.kind==='scout-ally'?'3 5':''});}
        element.dataset.kind=graphic.kind;
        if(this.data.animated&&graphic.kind.startsWith('scout-')&&graphic.kind!=='scout-overlap')element.classList.add('live-animated');
        this.svg.append(element);
      }
    }
    const trail=[];for(const [x,z,cost,budget,cumulative]of this.data.costs){const p=projected([x,z]);if(cumulative)trail.push(p);
      text(p,budget===null?String(cost):`${cost}/${budget}`,budget===null?'#ebede5':cost>budget?'#ff9c86':'#8cecff');}
    if(trail.length>1)stroke(path(trail),'#a0f4ff');
  }
  dispose(){for(const[n,event,fn]of this.listeners)n.removeEventListener(event,fn);this.svg.remove();this.menu.remove();}
}
