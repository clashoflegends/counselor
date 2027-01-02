import * as THREE from 'three';
import { TERRAIN, centerOf, heightOf, randomFor } from './scene.js';
import { CORNERS, buildNetworks, decorationAllowed, edgeOf, neighborOf } from './topology.js';

export function addInstances(geometry, color, entries, parent, kind) {
  const material = new THREE.MeshStandardMaterial({color,roughness:.92,flatShading:true});
  if (!entries.length) { geometry.dispose(); material.dispose(); return; }
  const batches=new Map();
  for(const entry of entries){
    const key=entries.length>2048?`${Math.floor(entry.position[0]/32)},${Math.floor(entry.position[2]/24)}`:'all';
    if(!batches.has(key))batches.set(key,[]);batches.get(key).push(entry);
  }
  const dummy=new THREE.Object3D();
  for(const batch of batches.values()){
    const mesh=new THREE.InstancedMesh(geometry,material,batch.length);mesh.name=`artwork:${kind}`;parent.add(mesh);
    batch.forEach((entry,index)=>{
      dummy.position.set(...entry.position);dummy.scale.set(...entry.scale);
      dummy.rotation.set(0,entry.rotation||0,0);dummy.updateMatrix();mesh.setMatrixAt(index,dummy.matrix);
      if(entry.color)mesh.setColorAt(index,new THREE.Color(entry.color));
    });
    mesh.instanceMatrix.needsUpdate=true;if(mesh.instanceColor)mesh.instanceColor.needsUpdate=true;
    mesh.castShadow=true;mesh.receiveShadow=true;mesh.computeBoundingBox();mesh.computeBoundingSphere();
  }
}

function ribbon(points,width,color,vertices,colors) {
  const rgb = new THREE.Color(color);
  for(let i=1;i<points.length;i++) {
    const a=points[i-1],b=points[i],length=Math.hypot(b.x-a.x,b.z-a.z);
    if (!length) continue;
    const dx=-(b.z-a.z)/length*width/2,dz=(b.x-a.x)/length*width/2;
    const corners=[[a.x+dx,a.y,a.z+dz],[a.x-dx,a.y,a.z-dz],[b.x+dx,b.y,b.z+dz],[b.x-dx,b.y,b.z-dz]];
    for(const index of [0,2,1,1,2,3]) { vertices.push(...corners[index]); colors.push(rgb.r,rgb.g,rgb.b); }
  }
}

function ribbons(vertices,colors,parent) {
  if(!vertices.length)return;
  const geometry=new THREE.BufferGeometry(); geometry.setAttribute('position',new THREE.Float32BufferAttribute(vertices,3));
  geometry.setAttribute('color',new THREE.Float32BufferAttribute(colors,3)); geometry.computeVertexNormals();
  const mesh=new THREE.Mesh(geometry,new THREE.MeshStandardMaterial({vertexColors:true,roughness:.85,side:THREE.DoubleSide}));
  mesh.receiveShadow=true; parent.add(mesh);
}

/** Original low-poly geometry only; all networks come from the validated report. */
export function addArtwork(parent,data) {
  const groups=Object.fromEntries(['trunks','foliage','peaks','snow','mounds','rocks','reeds','houses','roofs','tents',
    'walls','wood','towers','battlements','bridgeWood','stones'].map(kind=>[kind,[]]));
  const add=(kind,position,scale,rotation=0,color)=>groups[kind].push({position,scale,rotation,color});
  const networks=buildNetworks(data),byCoord=new Map(data.tiles.map(t=>[`${t.col},${t.row}`,t]));
  const roadVertices=[],roadColors=[],waterVertices=[],waterColors=[],foamVertices=[],foamColors=[];
  const visible=entry=>entry.visible||data.appearance?.fog===false;
  for(const road of networks.roads) ribbon(road.points,.12,visible(road)?'#b79564':'#858478',roadVertices,roadColors);
  for(const [kind,width,color] of [['rivers',.14,'#5897af'],['streams',.055,'#92bdc8']]) {
    for(const edge of networks[kind]) {
      const lift = kind==='streams' ? .036 : .026;
      ribbon([{...edge.start,y:edge.start.y+lift},{...edge.end,y:edge.end.y+lift}],width,
        visible(edge)?color:'#748b94',waterVertices,waterColors);
    }
  }
  for(const edge of networks.bridges) {
    const {mid,axis}=edge,rotation=Math.atan2(axis.x,axis.z),y=mid.y;
    add('bridgeWood',[mid.x,y+.08,mid.z],[.26,.07,.46],rotation);
    for(const side of [-1,1]) {
      const x=mid.x+axis.z*.145*side,z=mid.z-axis.x*.145*side;
      add('bridgeWood',[x,y+.22,z],[.035,.04,.49],rotation);
      for(const end of [-1,1])add('wood',[x+axis.x*.19*end,y+.145,z+axis.z*.19*end],[.035,.23,.035]);
    }
    for(let i=-2;i<=2;i++)add('wood',[mid.x+axis.x*i*.08,y+.122,mid.z+axis.z*i*.08],[.26,.012,.014],rotation);
  }
  for(const edge of networks.crossings) {
    for(let i=-2;i<=2;i++)add('stones',[edge.mid.x+edge.axis.x*i*.105,edge.mid.y+.035,edge.mid.z+edge.axis.z*i*.105],
      [.085,.06,.09],i*.4,'#c9bd9e');
  }
  // Explicit landing marks only. Coast foam never creates an inferred landing.
  for(const edge of networks.landings){
    for(let i=-1;i<=1;i++){
      const tangent={x:-edge.axis.z,z:edge.axis.x},x=edge.mid.x+tangent.x*i*.15,z=edge.mid.z+tangent.z*i*.15;
      add('bridgeWood',[x,edge.mid.y+.05,z],[.055,.05,.20],Math.atan2(edge.axis.x,edge.axis.z),'#d9d0a0');
    }
  }
  for(const tile of data.tiles) {
    if(tile.terrain==='?')continue;
    const {x,z}=centerOf(tile),y=heightOf(tile),fog=!tile.visible&&data.appearance?.fog!==false;
    const clear=(dx,dz,radius)=>decorationAllowed(tile,dx,dz,radius);
    if(TERRAIN[tile.terrain].water) {
      // Foam follows only a reported land/water boundary, never an unknown neighbor.
      for(let direction=1;direction<=6;direction++) {
        const n=neighborOf(tile,direction),other=byCoord.get(`${n.col},${n.row}`);
        if(!other||other.terrain==='?'||TERRAIN[other.terrain].water)continue;
        const edge=edgeOf(tile,direction),mid={x:(edge.start.x+edge.end.x)/2,z:(edge.start.z+edge.end.z)/2};
        const dx=(x-mid.x)*.07,dz=(z-mid.z)*.07;
        ribbon([{x:edge.start.x+dx,y:y+.02,z:edge.start.z+dz},{x:edge.end.x+dx,y:y+.02,z:edge.end.z+dz}],
          .09,fog?'#a1b6b2':'#d4e5d9',foamVertices,foamColors);
      }
    }
    if(tile.terrain==='F') {
      for(let i=0;i<11;i++) {
        const angle=i*2.399+randomFor(tile.id,71)*3,radius=.25+randomFor(tile.id,81+i)*.43;
        const dx=Math.cos(angle)*radius,dz=Math.sin(angle)*radius*.84;
        if(!clear(dx,dz,.11))continue;
        const size=.7+randomFor(tile.id,241+i)*.55;
        add('trunks',[x+dx,y+.19*size,z+dz],[.065,.38*size,.065]);
        for(let tier=0;tier<2;tier++)add('foliage',[x+dx,y+(.45+tier*.2)*size,z+dz],
          [( .26-tier*.06)*size,(.62-tier*.1)*size,(.26-tier*.06)*size],angle,
          fog?'#657a70':i%3===0?'#597952':'#426b51');
      }
    }
    if(tile.terrain==='M') {
      for(let i=0;i<3;i++) {
        const dx=(i-1)*.39,dz=(i%2-.4)*.38;
        if(!clear(dx,dz,.20))continue;
        const size=.8+randomFor(tile.id,50+i)*.5;
        add('peaks',[x+dx,y+.36*size,z+dz],[.49*size,.94*size,.43*size],i*.8,fog?'#86928d':'#a3aaa0');
        add('snow',[x+dx,y+.65*size,z+dz],[.20*size,.36*size,.175*size],i*.8,fog?'#a1ada7':'#e8e9da');
      }
    }
    if(['H','D','W','S'].includes(tile.terrain)) {
      for(let i=0;i<3;i++) {
        const angle=i*2.1+randomFor(tile.id,23)*6,dx=Math.cos(angle)*.49,dz=Math.sin(angle)*.40;
        if(!clear(dx,dz,.12))continue;
        if(tile.terrain==='S') {
          for(let j=0;j<3;j++)add('reeds',[x+dx+j*.04,y+.13,z+dz],[.018,.26+ j*.04,.018],0,fog?'#788578':'#5e8060');
        } else if(tile.terrain==='W')add('rocks',[x+dx,y+.08,z+dz],[.20,.16,.16],angle,'#92978a');
        else add('mounds',[x+dx,y+.005,z+dz],[.43,tile.terrain==='D'?.13:.22,.30],angle,
          fog?'#939c83':tile.terrain==='D'?'#d6bf8e':'#a9b479');
      }
    }
    const routeClear=(dx,dz)=>decorationAllowed({...tile,settlement:0,fort:0,markers:[]},dx,dz,.035);
    if(tile.settlement&&!tile.markers?.some(m=>m.kind==='goldmine')) {
      const count=[0,2,3,5,7,9][tile.settlement],candidates=[];
      for(let i=0;i<24;i++) {
        const angle=i*Math.PI/12+.18,dx=Math.cos(angle)*.43,dz=Math.sin(angle)*.39;
        if(routeClear(dx,dz))candidates.push([dx,dz,angle]);
      }
      const used=[];
      for(const [dx,dz,angle] of candidates) {
        if(used.length>=count)break;
        if(used.some(([a,b])=>Math.hypot(dx-a,dz-b)<.21))continue;
        used.push([dx,dz]);
        if(tile.settlement===1) {
          add('tents',[x+dx,y+.14,z+dz],[.20,.28,.25],angle,'#b89670');
        } else {
          const tall=tile.settlement>=3&&used.length===1;
          const height=tall?.33:.20;
          add('houses',[x+dx,y+height/2,z+dz],[tall?.23:.17,height,.20],angle);
          add('roofs',[x+dx,y+height+.075,z+dz],[tall?.26:.20,.16,.23],angle+Math.PI/4,
            tile.settlement>=4&&tall?'#5e7880':'#a47858');
        }
      }
      if(tile.settlement>=4) {
        const angle=candidates[0]?.[2]||0,dx=Math.cos(angle)*.28,dz=Math.sin(angle)*.24;
        add('towers',[x+dx,y+.24,z+dz],[.13,.48,.13]);
        add('roofs',[x+dx,y+.55,z+dz],[.16,.22,.16],Math.PI/4,'#5e7880');
      }
    }
    if(tile.fort) {
      const ruin=!tile.settlement,wooden=tile.fort===1,wallKind=wooden?'wood':'walls';
      const wallHeight=(wooden?.16:.15+tile.fort*.045)*(ruin?.72:1);
      for(let direction=1;direction<=6;direction++) {
        const a=CORNERS[(direction+4)%6],b=CORNERS[(direction+5)%6];
        const pieces=tile.roads.includes(String(direction))?[[0,.34],[.66,1]]:[[0,1]];
        for(const [start,end] of pieces) {
          const from={x:x+a[0]*.65,z:z+a[1]*.65},to={x:x+b[0]*.65,z:z+b[1]*.65};
          const t=(start+end)/2,dx=to.x-from.x,dz=to.z-from.z;
          add(wallKind,[from.x+dx*t,y+wallHeight/2,from.z+dz*t],[.065,wallHeight,Math.hypot(dx,dz)*(end-start)],Math.atan2(dx,dz));
          if(!wooden)for(let k=0;k<4;k++) {
            const q=start+(end-start)*(k+.5)/4;
            if(ruin&&k===2)continue;
            add('battlements',[from.x+dx*q,y+wallHeight+.035,from.z+dz*q],[.08,.07,.08]);
          }
        }
      }
      if(tile.fort>=2)for(let i=0;i<6;i++) {
        if(tile.fort===2&&i%2)continue;
        const [dx,dz]=CORNERS[i],height=wallHeight+.10+(tile.fort>=4?.12:0);
        add('towers',[x+dx*.65,y+height/2,z+dz*.65],[.14,height,.14]);
        add('battlements',[x+dx*.65,y+height+.025,z+dz*.65],[.17,.05,.17]);
      }
      if(ruin)add('rocks',[x,y+.012,z],[.30,.045,.26],0,'#8d948b');
    }
  }
  ribbons(roadVertices,roadColors,parent);ribbons(waterVertices,waterColors,parent);ribbons(foamVertices,foamColors,parent);
  const box=()=>new THREE.BoxGeometry(1,1,1),cone=()=>new THREE.ConeGeometry(1,1,6);
  for(const [kind,geometry,color] of [
    ['trunks',box(),'#7f7359'],['foliage',cone(),0xffffff],['peaks',new THREE.ConeGeometry(1,1,5),0xffffff],
    ['snow',new THREE.ConeGeometry(1,1,5),0xffffff],['mounds',new THREE.IcosahedronGeometry(1,1),0xffffff],
    ['rocks',new THREE.IcosahedronGeometry(1,0),0xffffff],['reeds',box(),0xffffff],['houses',box(),'#e5dbbe'],
    ['roofs',new THREE.ConeGeometry(Math.SQRT1_2,1,4),0xffffff],['tents',new THREE.ConeGeometry(Math.SQRT1_2,1,4),0xffffff],
    ['walls',box(),'#b7baa5'],['wood',box(),'#8e7858'],['towers',box(),'#c1c5b0'],
    ['battlements',box(),'#c9ccb8'],['bridgeWood',box(),'#ad8d63'],['stones',box(),0xffffff],
  ])addInstances(geometry,color,groups[kind],parent,kind);
  return networks;
}
