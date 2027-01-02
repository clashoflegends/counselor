const color=v=>typeof v==='string'&&/^#[0-9a-f]{6}$/i.test(v);
export const DEFAULT_APPEARANCE=Object.freeze({dark:false,background:'#dce0d4',panel:'#f8f8ef',foreground:'#253f40',muted:'#586c60',accent:'#235f99',fog:true,pastTravel:true,range:'#ffffff',coordinate:'#efefef'});
export function validateAppearance(value){
  const keys=Object.keys(DEFAULT_APPEARANCE);
  if(!value||typeof value!=='object'||Array.isArray(value)||Object.keys(value).length!==keys.length
      ||!keys.every(key=>Object.hasOwn(value,key))||typeof value.dark!=='boolean'||typeof value.fog!=='boolean'||typeof value.pastTravel!=='boolean'
      ||!['background','panel','foreground','muted','accent','range','coordinate'].every(key=>color(value[key])))throw Error('Invalid map appearance.');
  return Object.freeze({...value});
}
export function applyAppearance(value){
  const style=validateAppearance(value),root=document.documentElement;
  root.dataset.theme=style.dark?'dark':'light';
  for(const key of ['background','panel','foreground','muted','accent','range','coordinate'])root.style.setProperty('--map-'+key,style[key]);
  return style;
}
