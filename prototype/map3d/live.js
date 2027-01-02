import {LiveInteractions} from './interactions.js';
/** Live view protocol. Commands are version-bound semantic map input, never raw order/model updates. */
export function validateLiveStatus(value) {
  const keys=['session','mapVersion','selectionVersion','selected','phase'];
  if(value&&Object.hasOwn(value,'gesture'))keys.push('gesture','overlayVersion');
  if(!value||typeof value!=='object'||Array.isArray(value)||Object.keys(value).length!==keys.length
      ||!keys.every(key=>Object.hasOwn(value,key))||typeof value.session!=='string'
      ||!/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/.test(value.session)
      ||!Number.isSafeInteger(value.mapVersion)||value.mapVersion<0
      ||!Number.isSafeInteger(value.selectionVersion)||value.selectionVersion<0
      ||!['waiting','loading','ready','unavailable'].includes(value.phase)
      ||Object.hasOwn(value,'gesture')&&(!Number.isSafeInteger(value.gesture)||value.gesture<0||!Number.isSafeInteger(value.overlayVersion)||value.overlayVersion<0)
      ||value.selected!==null&&(typeof value.selected!=='string'||!/^\d{4}$/.test(value.selected)
        ||value.selected.startsWith('00')||value.selected.endsWith('00')))throw Error('Invalid live status.');
  return Object.freeze({...value});
}

export async function startLive(view) {
  const note=document.querySelector('#live-status'),open=document.querySelector('#open');
  open.disabled=true;open.title='Load a turn in Counselor to update this companion.';
  let stopped=false,timer=null,controller=null,session=null,version=-1,selectionVersion=-1,delay=500,cleared=false,generation=0;
  let overlays=null,overlayVersion=-1,latestStatus=null,sending=false,commandController=null,message='',messageUntil=0;
  let suspended=false,viewEpoch=0,inputEpoch=0;
  const capability=document.querySelector('meta[name="map-capability"]')?.content;
  const clear=(immediate=false)=>{inputEpoch++;overlays?.clear();overlayVersion=-1;if(!cleared||immediate){view.clear(immediate);cleared=true;}version=-1;selectionVersion=-1;latestStatus=null;};
  const state=async signal=>{
    const response=await fetch('./live/status',{cache:'no-store',signal});
    if(!response.ok)throw Error('Live connection unavailable.');
    const text=await response.text();if(text.length>2048)throw Error('Invalid live status.');
    return validateLiveStatus(JSON.parse(text));
  };
  const send=async(action,id)=>{
    if(stopped||suspended||document.hidden||sending||!latestStatus)return;
    sending=true;const stamp=inputEpoch,expected=latestStatus,request=new AbortController();commandController=request;
    const timeout=setTimeout(()=>request.abort(),6000);
    try{
      const fresh=await state(request.signal);
      if(stopped||stamp!==inputEpoch||fresh.session!==session||fresh.mapVersion!==(action==='RETURN_2D'?expected.mapVersion:version)
          ||action!=='RETURN_2D'&&fresh.gesture!==expected.gesture)throw Error('The turn or picker changed. Wait for the map to update, then click again.');
      const response=await fetch('./live/command',{method:'POST',signal:request.signal,headers:{'Content-Type':'text/plain','X-Map-Capability':capability},
        body:[fresh.session,fresh.mapVersion,fresh.gesture,crypto.randomUUID(),action,id].join('|')});
      if(!response.ok)throw Error(response.status===409?'The turn or picker changed. Click again after the map updates.':response.status===422?
        'Counselor rejected the target. Check the order and re-enable map picking if needed.':'Map input was not acknowledged. Check Counselor before trying again.');
      if(!stopped&&stamp===inputEpoch){message='';selectionVersion=-1;}
    }catch(failure){if(!stopped&&stamp===inputEpoch){message=failure.message||'Map input unavailable.';messageUntil=Date.now()+5000;note.textContent=message;note.dataset.error='true';selectionVersion=-1;}}
    finally{clearTimeout(timeout);if(commandController===request)commandController=null;sending=false;}
  };
  if(typeof capability==='string'&&/^[a-f0-9-]{36}$/.test(capability))overlays=new LiveInteractions(view,send,()=>{
    message='Counselor reported an error. Check the active order.';messageUntil=Date.now()+5000;
  });
  if(overlays){document.querySelector('.mode span').textContent='Live orders · same pickers as 2D';
    document.querySelector('.status small').textContent='Heights are decorative. Active order pickers apply; auto-confirm may save the order.';}
  const tick=async()=>{
    if(stopped||suspended||document.hidden)return;
    const stamp=++generation,request=new AbortController();controller=request;
    const valid=()=>!stopped&&!suspended&&!document.hidden&&stamp===generation;
    const active=()=>valid()&&!request.signal.aborted;
    const timeout=setTimeout(()=>request.abort(),6000);
    try {
      let status=await state(request.signal);if(!active())return;
      latestStatus=status;
      if(session!==status.session){clear();session=status.session;}
      if(status.phase!=='ready'){
        clear();note.textContent=status.phase==='waiting'?'Live Counselor · Open a turn in Counselor.'
          :status.phase==='loading'?'Live Counselor · Updating the map…':'Live Counselor · Map unavailable; the 2D map remains usable.';
      }else{
        if(version!==status.mapVersion){
          clear();const expected=status;
          const response=await fetch(`./live/scene/${expected.mapVersion}`,{cache:'no-store',signal:request.signal});
          if(!active())return;
          if(!response.ok)throw Error('Report changed; refreshing…');
          const text=await response.text();if(!active())return;if(text.length>4_000_000)throw Error('Live snapshot too large.');
          const scene=JSON.parse(text);status=await state(request.signal);if(!active())return;
          if(status.session!==expected.session||status.mapVersion!==expected.mapVersion||status.phase!=='ready')throw Error('Report changed; refreshing…');
          view.load(scene);version=status.mapVersion;cleared=false;selectionVersion=-1;
        }
        if(overlays&&status.overlayVersion>0&&overlayVersion!==status.overlayVersion){
          const expected=status,response=await fetch(`./live/overlay/${version}/${status.overlayVersion}`,{cache:'no-store',signal:request.signal});
          if(!active())return;if(!response.ok)throw Error('Overlay changed.');
          const text=await response.text();if(!active())return;if(text.length>4_000_000)throw Error('Overlay too large.');
          const data=JSON.parse(text);status=await state(request.signal);if(!active())return;
          if(status.session!==expected.session||status.mapVersion!==expected.mapVersion||status.overlayVersion!==expected.overlayVersion)throw Error('Overlay changed.');
          overlays.set(data);overlayVersion=status.overlayVersion;
        }
        if(status.selectionVersion!==selectionVersion){
          if(status.selected===null)view.clearSelection();
          else {
            if(!view.select(status.selected))throw Error('Report selection unavailable.');
            view.focus(status.selected,view.state().zoom);
          }
          selectionVersion=status.selectionVersion;
        }
        latestStatus=status;
        note.dataset.error=String(Boolean(message&&Date.now()<messageUntil));
        note.textContent=message&&Date.now()<messageUntil?message:overlays?'Live Counselor · Click to target the active order; right-click for actions.':'Live Counselor · Follows Counselor selection. 3D clicks stay local.';
      }
      delay=500;
    }catch(failure){
      if(valid()){clear();note.textContent='Live Counselor · Disconnected or updating. Reconnecting…';}
      delay=Math.min(5000,delay*2);
    }finally{
      clearTimeout(timeout);if(controller===request)controller=null;if(valid())timer=setTimeout(tick,delay);
    }
  };
  const visibility=()=>{
    generation++;inputEpoch++;clearTimeout(timer);controller?.abort();commandController?.abort();
    if(!document.hidden&&!stopped&&!suspended){clear();tick();}
  };
  const mode=event=>{
    const value=event.detail;if(!value||!Number.isSafeInteger(value.epoch)||value.epoch<viewEpoch||typeof value.active!=='boolean')return;
    viewEpoch=value.epoch;suspended=!value.active;generation++;clearTimeout(timer);controller?.abort();commandController?.abort();clear(true);
    if(!suspended&&!stopped&&!document.hidden)tick();
  };
  const dispose=()=>{stopped=true;generation++;inputEpoch++;clearTimeout(timer);controller?.abort();commandController?.abort();overlays?.dispose();document.removeEventListener('visibilitychange',visibility);window.removeEventListener('pagehide',dispose);window.removeEventListener('counselor-view-mode',mode);};
  document.addEventListener('visibilitychange',visibility);
  window.addEventListener('counselor-view-mode',mode);
  window.addEventListener('pagehide',dispose,{once:true});
  await tick();return dispose;
}
