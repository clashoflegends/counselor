import {DEFAULT_APPEARANCE,validateAppearance} from './appearance.js';

export const TERRAIN = Object.freeze({
  '?': { name: 'Unexplored', color: '#56616a', height: 0.18 },
  E: { name: 'Sea', color: '#709da7', height: 0.24, water: true },
  C: { name: 'Coast', color: '#8cbbc0', height: 0.26, water: true },
  K: { name: 'Lake', color: '#7da9b1', height: 0.26, water: true },
  L: { name: 'Shore', color: '#c6c38d', height: 0.65 },
  P: { name: 'Plains', color: '#a8b57a', height: 0.74 },
  F: { name: 'Forest', color: '#819965', height: 0.77 },
  H: { name: 'Hills', color: '#b4b080', height: 1.22 },
  M: { name: 'Mountains', color: '#a5aaa2', height: 1.72 },
  S: { name: 'Swamp', color: '#81978a', height: 0.54 },
  D: { name: 'Desert', color: '#cfba86', height: 0.78 },
  W: { name: 'Wasteland', color: '#aaa38c', height: 0.79 },
});

function exactKeys(object, keys) {
  return object && typeof object === 'object' && !Array.isArray(object)
    && Object.keys(object).length === keys.length && keys.every(key => Object.hasOwn(object, key));
}

function label(value) {
  return typeof value === 'string' && [...value].length <= 96 && !/[\p{Cc}\p{Cf}\p{Cs}\u2028\u2029]/u.test(value);
}
function color(value) { return typeof value === 'string' && value.length === 7 && /^#[a-f0-9]{6}$/i.test(value); }

function cityData(value) {
  if (value === null) return null;
  if (!exactKeys(value,['name','nation','fill','border','capital','docks','hidden'])
      || !label(value.name) || !label(value.nation) || !color(value.fill) || !color(value.border)
      || typeof value.capital !== 'boolean' || typeof value.hidden !== 'boolean'
      || !Number.isInteger(value.docks) || value.docks < 0 || value.docks > 2) throw Error('Invalid city display data.');
  return Object.freeze({...value});
}

function forceData(values) {
  if (!Array.isArray(values) || values.length > 256) throw Error('Invalid reported forces.');
  return Object.freeze(values.map(value=>{
    if (!exactKeys(value,['nation','fill','border','kind','count']) || !label(value.nation)
        || !color(value.fill) || !color(value.border) || !['army','navy','unknown'].includes(value.kind)
        || !Number.isInteger(value.count) || value.count < 1 || value.count > 9999) throw Error('Invalid reported force.');
    return Object.freeze({...value});
  }));
}

function planningData(value,tiles) {
  if(value===null)return null;
  const byId=new Map(tiles.map(t=>[t.id,t])),known=id=>byId.has(id)&&byId.get(id).terrain!=='?';
  if(!exactKeys(value,['proximity','colors','profiles','travel','trails'])||typeof value.proximity!=='boolean'
      ||!exactKeys(value.colors,['town','burgh','metropolis'])||!Object.values(value.colors).every(color)
      ||!Array.isArray(value.profiles)||value.profiles.length<1||value.profiles.length>128
      ||!Array.isArray(value.travel)||value.travel.length>10000||!Array.isArray(value.trails)||value.trails.length>9801)throw Error('Invalid planning snapshot.');
  const statuses=['ALREADY','NO_KNOWN_BLOCKER','BLOCKED'],relations=['OWN','ALLY','ENEMY','NEUTRAL','UNKNOWN','EMPTY'];
  const profiles=value.profiles.map(profile=>{
    if(!exactKeys(profile,['label','entries'])||!label(profile.label)||!Array.isArray(profile.entries)||profile.entries.length>9801)throw Error('Invalid city planning profile.');
    const seen=new Set();
    const entries=profile.entries.map(entry=>{
      if(!exactKeys(entry,['id','size','potential','relation','burgh','burghBlocker','metropolis','metropolisBlocker'])
          ||!known(entry.id)||seen.has(entry.id)||!Number.isInteger(entry.size)||entry.size<0||entry.size>5
          ||![0,3,4,5].includes(entry.potential)||!relations.includes(entry.relation)
          ||!statuses.includes(entry.burgh)||!statuses.includes(entry.metropolis))throw Error('Invalid city development result.');
      for(const key of ['burghBlocker','metropolisBlocker'])if(typeof entry[key]!=='string'
          ||entry[key]!==''&&!byId.get(entry[key])?.city)throw Error('Unreported development blocker.');
      for(const key of ['burgh','metropolis'])if((entry[key]==='BLOCKED')!==(entry[`${key}Blocker`]!==''))throw Error('Inconsistent development blocker.');
      seen.add(entry.id);return Object.freeze({...entry});
    });
    return Object.freeze({label:profile.label,entries:Object.freeze(entries)});
  });
  const travel=value.travel.map(path=>{
    if(!exactKeys(path,['from','to','count'])||!known(path.from)||!known(path.to)||path.from===path.to
        ||!Number.isInteger(path.count)||path.count<1||path.count>9999)throw Error('Invalid reported travel.');
    return Object.freeze({...path});
  });
  const trailIds=new Set(),trails=value.trails.map(trail=>{
    if(!exactKeys(trail,['id','directions'])||!known(trail.id)||!byId.get(trail.id).visible||trailIds.has(trail.id)
        ||typeof trail.directions!=='string'||!trail.directions||trail.directions!==[...'123456'].filter(d=>trail.directions.includes(d)).join(''))throw Error('Invalid reported trail.');
    trailIds.add(trail.id);return Object.freeze({...trail});
  });
  return Object.freeze({proximity:value.proximity,colors:Object.freeze({...value.colors}),profiles:Object.freeze(profiles),travel:Object.freeze(travel),trails:Object.freeze(trails)});
}

export function validateScene(value) {
  if (!value || !exactKeys(value, value.schema===5?['schema','layout','tiles','planning','appearance']:value.schema===4?['schema','layout','tiles','planning']:['schema', 'layout', 'tiles']) || ![1,2,3,4,5].includes(value.schema)
      || value.layout !== 'counselor-odd-r' || !Array.isArray(value.tiles)
      || value.tiles.length < 1 || value.tiles.length > 9801) throw Error('Unsupported map snapshot.');
  const seen = new Set();
  const networkKeys = ['roads', 'rivers', 'streams', 'bridges', 'crossings'];
  const keys = ['id', 'col', 'row', 'terrain', 'visible', 'settlement', 'fort'];
  if (value.schema >= 2) keys.push(...networkKeys);
  if (value.schema >= 3) keys.push('city','forces');
  if (value.schema >= 5) keys.push('landings','markers');
  const tiles = value.tiles.map(tile => {
    if (!exactKeys(tile, keys)
        || typeof tile.id !== 'string' || tile.id.length !== 4 || !/^[0-9]{4}$/.test(tile.id)
        || !Number.isInteger(tile.col) || !Number.isInteger(tile.row)
        || tile.col < 0 || tile.col > 98 || tile.row < 0 || tile.row > 98
        || tile.col !== Number(tile.id.slice(0, 2)) - 1 || tile.row !== Number(tile.id.slice(2)) - 1
        || typeof tile.terrain !== 'string' || !Object.hasOwn(TERRAIN, tile.terrain) || typeof tile.visible !== 'boolean'
        || !Number.isInteger(tile.settlement) || tile.settlement < 0 || tile.settlement > 5
        || !Number.isInteger(tile.fort) || tile.fort < 0 || tile.fort > 5
        || (tile.terrain === '?' && (tile.visible || tile.settlement || tile.fort))
        || (value.schema < 3 && !tile.visible && (tile.settlement || tile.fort)) || seen.has(tile.id)) {
      throw Error('Invalid or duplicate map hex.');
    }
    const networks = Object.fromEntries(networkKeys.map(key => [key, value.schema === 1 ? '' : tile[key]]));
    networks.landings=value.schema>=5?tile.landings:'';
    for (const flags of Object.values(networks)) {
      if (typeof flags !== 'string' || flags !== [...'123456'].filter(d=>flags.includes(d)).join('')
          || (tile.terrain === '?' && flags !== '')) throw Error('Invalid map network directions.');
    }
    const city=cityData(value.schema >= 3 ? tile.city : null);
    const forces=forceData(value.schema >= 3 ? tile.forces : []);
    if ((tile.terrain === '?' && city !== null) || (!tile.visible && forces.length)) throw Error('Unreported tactical data.');
    seen.add(tile.id);
    const markers=markerData(value.schema>=5?tile.markers:[],tile.visible,city);
    if(tile.terrain==='?'&&markers.length)throw Error('Unknown terrain cannot expose markers.');
    return Object.freeze({ ...tile, ...networks, city, forces,markers });
  });
  return Object.freeze({ schema: 5, layout: 'counselor-odd-r', tiles: Object.freeze(tiles),appearance:value.schema>=5?validateAppearance(value.appearance):DEFAULT_APPEARANCE,planning:planningData(value.schema>=4?value.planning:null,tiles) });
}

export function centerOf(tile) { return { x: tile.col * 2 + tile.row % 2, z: tile.row * 1.5 }; }

export function randomFor(id, salt = 0) {
  let hash = 2166136261 ^ salt;
  for (let i = 0; i < id.length; i++) hash = Math.imul(hash ^ id.charCodeAt(i), 16777619);
  return (hash >>> 0) / 4294967296;
}

export function heightOf(tile) {
  const base = TERRAIN[tile.terrain].height;
  return tile.terrain === '?' || TERRAIN[tile.terrain].water ? base : base + randomFor(tile.id) * 0.08;
}
export const LANDMARK_KINDS=Object.freeze(['cave','henge','igloo','lake','lith','temple','ruins','tower','weirwood','landmark']);
export const MARKER_NAMES=Object.freeze({cave:'Cave',henge:'Standing stones',igloo:'Igloo',lake:'Lake',lith:'Monolith',temple:'Temple',ruins:'Ruins',tower:'Tower',weirwood:'Weirwood',landmark:'Landmark',
  'item-ground':'Reported item location','item-carried':'Item with a reported holder','character-own':'Your characters','character-ally':'Allied characters',
  'character-other':'Other characters',npc:'NPCs',combat:'Recent combat','combat-army':'Major army battle','combat-navy':'Major naval battle',overrun:'Overrun',ships:'Ships present',camping:'Camping allowed',goldmine:'Gold mine','nation-label':'Nation label'});
export function markerData(value,visible,city){
  if(!Array.isArray(value)||value.length>32)throw Error('Invalid map markers.');
  const seen=new Set();
  return Object.freeze(value.map(marker=>{
    if(!exactKeys(marker,['kind','spent'])||!Object.hasOwn(MARKER_NAMES,marker.kind)||typeof marker.spent!=='boolean'||seen.has(marker.kind)
        ||marker.spent&&!LANDMARK_KINDS.includes(marker.kind)||!visible
        ||['goldmine','nation-label'].includes(marker.kind)&&!city)throw Error('Invalid or unreported map marker.');
    seen.add(marker.kind);return Object.freeze({...marker});
  }));
}
