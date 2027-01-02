import { centerOf, heightOf,LANDMARK_KINDS } from './scene.js';

// Clockwise legacy corners. Direction 1 (NW) spans corner 5 -> 0.
export const CORNERS = Object.freeze([[0,-1],[1,-.5],[1,.5],[0,1],[-1,.5],[-1,-.5]].map(Object.freeze));
const vertexKey = point => `${Math.round(point.x*2)},${Math.round(point.z*2)}`;

export function neighborOf(tile, direction) {
  const odd = tile.row % 2;
  const offsets = [[odd-1,-1],[odd,-1],[1,0],[odd,1],[odd-1,1],[-1,0]];
  const [dx,dz] = offsets[direction-1];
  return {col:tile.col+dx,row:tile.row+dz};
}

export function edgeOf(tile, direction) {
  const center = centerOf(tile);
  const points = [(direction+4)%6,(direction+5)%6].map(index=>({
    x:center.x+CORNERS[index][0],z:center.z+CORNERS[index][1],
  }));
  // Sort endpoints too, so tile paint order never changes geometry or deduplication.
  points.sort((a,b)=>a.x-b.x||a.z-b.z);
  return {key:points.map(vertexKey).join('/'),start:points[0],end:points[1]};
}

export function buildNetworks(data) {
  const vertexHeights = new Map(), layers = Object.fromEntries(['rivers','streams','bridges','crossings','landings'].map(key=>[key,new Map()]));
  const known = data.tiles.filter(tile=>tile.terrain !== '?').sort((a,b)=>a.id.localeCompare(b.id));
  for (const tile of known) {
    const center = centerOf(tile), y = heightOf(tile);
    for (const [dx,dz] of CORNERS) {
      const key = vertexKey({x:center.x+dx,z:center.z+dz});
      vertexHeights.set(key,Math.max(y,vertexHeights.get(key)||0));
    }
  }
  function surface(tile, direction) {
    const edge = edgeOf(tile,direction);
    for (const point of [edge.start,edge.end]) point.y = vertexHeights.get(vertexKey(point));
    const center = centerOf(tile), mid = {x:(edge.start.x+edge.end.x)/2,y:(edge.start.y+edge.end.y)/2,z:(edge.start.z+edge.end.z)/2};
    const length = Math.hypot(mid.x-center.x,mid.z-center.z);
    return {...edge,mid,axis:{x:(mid.x-center.x)/length,z:(mid.z-center.z)/length}};
  }
  for (const tile of known) {
    for (const [kind, edges] of Object.entries(layers)) {
      for (const flag of tile[kind]||'') {
        const edge = surface(tile,Number(flag)), existing = edges.get(edge.key);
        if (existing) existing.visible ||= tile.visible;
        else edges.set(edge.key,{...edge,visible:tile.visible,tileId:tile.id,direction:Number(flag)});
      }
    }
  }
  const roads = [];
  for (const tile of known) {
    const center = centerOf(tile);
    for (const flag of tile.roads) {
      const edge = surface(tile,Number(flag));
      const raised = layers.bridges.has(edge.key) ? .115 : layers.crossings.has(edge.key) ? .065 : .028;
      const from={...center,y:heightOf(tile)+.028},to={...edge.mid,y:edge.mid.y+raised};
      const approach = layers.bridges.has(edge.key) ? {
        x:to.x-edge.axis.x*.23,y:to.y,z:to.z-edge.axis.z*.23,
      } : null;
      roads.push({tileId:tile.id,direction:Number(flag),visible:tile.visible,from,to,
        points:approach ? [from,approach,to] : [from,to]});
    }
  }
  return {roads,...Object.fromEntries(Object.entries(layers).map(([kind,edges])=>[kind,[...edges.values()]]))};
}

// Keep generated decorations clear of explicit routes and a visible settlement/ruin.
export function decorationAllowed(tile, dx, dz, radius=.16) {
  if ((tile.settlement || tile.fort) && Math.hypot(dx,dz) < .68+radius) return false;
  if(tile.markers?.some(marker=>LANDMARK_KINDS.includes(marker.kind))&&Math.hypot(dx,dz)<.68+radius)return false;
  for (const flag of tile.roads) {
    const direction = Number(flag), a = CORNERS[(direction+4)%6], b = CORNERS[(direction+5)%6];
    const x=(a[0]+b[0])/2,z=(a[1]+b[1])/2;
    const t=Math.max(0,Math.min(1,(dx*x+dz*z)/(x*x+z*z)));
    if (Math.hypot(dx-t*x,dz-t*z) < .10+radius) return false;
  }
  return true;
}
