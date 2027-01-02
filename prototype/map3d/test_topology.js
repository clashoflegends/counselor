async () => {
  const {validateScene,centerOf,heightOf}=await import('./scene.js');
  const {edgeOf,neighborOf,buildNetworks,decorationAllowed}=await import('./topology.js');
  const THREE=await import('three');
  const {addArtwork,addInstances}=await import('./artwork.js');
  let checks=0;
  const assert=(condition,message)=>{checks++;if(!condition)throw Error(message);};
  const same=(a,b)=>JSON.stringify(a)===JSON.stringify(b);
  function tile(col,row,fields={}) {
    return {id:String(col+1).padStart(2,'0')+String(row+1).padStart(2,'0'),col,row,
      terrain:'P',visible:true,settlement:0,fort:0,roads:'',rivers:'',streams:'',bridges:'',crossings:'',...fields};
  }
  const scene=tiles=>validateScene({schema:2,layout:'counselor-odd-r',tiles});
  // Recorded from the existing ConverterFactory contract; Java regression checks the same IDs.
  for(const [id,expected] of Object.entries({
    '1552':['1551','1651','1652','1653','1553','1452'],
    '1553':['1452','1552','1653','1554','1454','1453'],
  }))for(let direction=1;direction<=6;direction++) {
    const current=tile(Number(id.slice(0,2))-1,Number(id.slice(2))-1),next=neighborOf(current,direction);
    assert(tile(next.col,next.row).id===expected[direction-1],'Neighbor direction matches existing Java converter');
  }
  for(const row of [14,15])for(let direction=1;direction<=6;direction++) {
    const a=tile(14,row),n=neighborOf(a,direction),b=tile(n.col,n.row),opposite=(direction+2)%6+1;
    const edge=edgeOf(a,direction),other=edgeOf(b,opposite);
    assert(same(edge,other),'Shared legacy edge must be identical on both row parities');
    const c=centerOf(a),d=centerOf(b);
    assert(edge.start.x+edge.end.x===c.x+d.x&&edge.start.z+edge.end.z===c.z+d.z,'Edge midpoint is halfway between centers');
    Object.assign(a,{roads:String(direction),rivers:String(direction),streams:String(direction),
      bridges:String(direction),crossings:String(direction)});
    Object.assign(b,{terrain:'M',roads:String(opposite),rivers:String(opposite),streams:String(opposite),
      bridges:String(opposite),crossings:String(opposite)});
    const normal=buildNetworks(scene([a,b])),reverse=buildNetworks(scene([b,a]));
    assert(same(normal,reverse),'Features must not depend on tile paint order');
    assert(normal.roads.length===2,'Only two explicit road halves');
    for(const kind of ['rivers','streams','bridges','crossings'])assert(normal[kind].length===1,`${kind} shared-edge deduplication`);
    assert(same(normal.roads[0].to,normal.roads[1].to),'Road approaches meet the same bridge deck height');
    assert(normal.roads[0].points.at(-2).y===normal.roads[0].to.y,'Road enters bridge at deck height');
    assert(normal.bridges[0].mid.y>=Math.min(heightOf(a),heightOf(b)),'Boundary height uses reported terrain');
    b.roads=b.rivers=b.streams=b.bridges=b.crossings='';
    const one=buildNetworks(scene([a,b]));
    assert(one.roads.length===1,'Never invent the missing neighbor road half');
    for(const kind of ['rivers','streams','bridges','crossings'])assert(one[kind].length===1,`${kind} one-sided report retained`);
    a.bridges=a.crossings='';
    const noBridge=buildNetworks(scene([a,b]));
    assert(noBridge.bridges.length===0&&noBridge.crossings.length===0,'Road plus river must not invent a crossing');
    b.terrain='?';b.visible=false;
    assert(same(buildNetworks(scene([a,b])),buildNetworks(scene([a]))),'Unknown neighbor must not affect network geometry');
  }
  const all=tile(14,14,{roads:'123456',rivers:'123456'});
  const network=buildNetworks(scene([all]));
  assert(network.roads.length===6&&network.rivers.length===6,'Every direction retained');
  const vertices=new Map();
  for(const edge of network.rivers)for(const point of [edge.start,edge.end]) {
    const key=`${point.x},${point.z}`;
    if(vertices.has(key))assert(vertices.get(key)===point.y,'Waterway junction heights are continuous');
    vertices.set(key,point.y);
  }
  assert(!decorationAllowed(all,0,0),'Road junction stays clear');
  assert(!decorationAllowed(tile(14,14,{settlement:1}),0,0),'Settlement stays clear');
  assert(!decorationAllowed(tile(14,14,{fort:3}),0,0),'Fortified ruin stays clear');
  for(const bad of ['0','7','21','11','3x','1\n',['1'],null,123456]) {
    let rejected=false;
    try {scene([tile(14,14,{roads:bad})]);}catch{rejected=true;}
    assert(rejected,'Noncanonical direction flags rejected');
  }
  let rejected=false;
  try {scene([tile(14,14,{terrain:'?',visible:false,rivers:'1'})]);}catch{rejected=true;}
  assert(rejected,'Unknown terrain cannot contain networks');
  rejected=false;
  try {scene([tile(14,14,{id:'1515\n'})]);}catch{rejected=true;}
  assert(rejected,'Coordinate ID must be exactly four digits');
  const old=tile(14,14);
  for(const key of ['roads','rivers','streams','bridges','crossings'])delete old[key];
  const legacy=validateScene({schema:1,layout:'counselor-odd-r',tiles:[old]});
  assert(legacy.schema===5&&legacy.tiles[0].roads===''&&legacy.tiles[0].markers.length===0,'Stage1 snapshots remain readable without inventing marker facts');
  // Reported cities/forts remain valid even on coast/sea/lake hexes.
  for(const terrain of ['E','C','K'])for(const settlement of [0,3]) {
    const group=new THREE.Group();
    addArtwork(group,scene([tile(14,14,{terrain,settlement,fort:3})]));
    assert((group.getObjectByName('artwork:towers')?.count||0)>0,'Water terrain must not hide reported forts or fortified ruins');
    assert(((group.getObjectByName('artwork:houses')?.count||0)>0)===(settlement>0),'Reported city survives on water without inventing a settlement on a ruin');
    group.traverse(object=>{object.geometry?.dispose();object.material?.dispose();if(object.isInstancedMesh)object.dispose();});
  }
  // Large artwork batches retain every world matrix/color and full scaled bounds.
  const geometry=new THREE.BoxGeometry(1,1,1),group=new THREE.Group(),entries=[];
  for(let i=0;i<3000;i++)entries.push({position:[(i%100)*2-32,.4,Math.floor(i/100)*1.5-24],scale:[2,3,4],rotation:i%6,
    ...(i%5===0?{color:'#38a5e9'}:{})});
  addInstances(geometry,'#aabbcc',entries,group,'test');
  assert(group.children.length>1,'Large batches must expose separate frustum bounds');
  const matrix=new THREE.Matrix4(),color=new THREE.Color(),found=new Set();let total=0;
  for(const mesh of group.children){
    assert(mesh.geometry===geometry,'Chunks share source geometry');
    assert(mesh.material===group.children[0].material,'Chunks share material');
    for(let i=0;i<mesh.count;i++){
      mesh.getMatrixAt(i,matrix);const x=matrix.elements[12],z=matrix.elements[14];
      const index=(Math.round((z+24)/1.5)*100)+Math.round((x+32)/2),source=entries[index];
      assert(source&&!found.has(index),'Each source instance occurs once');found.add(index);total++;
      const expected=new THREE.Object3D();expected.position.set(...source.position);expected.scale.set(...source.scale);expected.rotation.y=source.rotation;expected.updateMatrix();
      assert(matrix.elements.every((v,k)=>Math.abs(v-expected.matrix.elements[k])<1e-5),'Chunking preserves full world transform');
      const bounds=geometry.boundingBox.clone().applyMatrix4(matrix);
      assert(mesh.boundingBox.clone().expandByScalar(1e-5).containsBox(bounds),'Bounds include scaled rotated extents');
      if(mesh.instanceColor){mesh.getColorAt(i,color);const expectedColor=new THREE.Color(source.color||'#ffffff');
        assert(Math.abs(color.r-expectedColor.r)<1e-5&&Math.abs(color.g-expectedColor.g)<1e-5&&Math.abs(color.b-expectedColor.b)<1e-5,'Chunking retains custom and default colors');}
      else assert(!source.color,'A color buffer is present whenever a custom color exists');
    }
  }
  assert(total===entries.length,'No large-batch object omitted');
  let disposed=0;group.traverse(mesh=>{if(mesh.isInstancedMesh){mesh.addEventListener('dispose',()=>disposed++);mesh.dispose();}});
  assert(disposed===group.children.length,'Every chunk releases its instance buffers');geometry.dispose();group.children[0].material.dispose();
  return {passed:true,checks};
}
