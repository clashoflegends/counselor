async () => {
  const {startLive,validateLiveStatus}=await import('./live.js');
  const base={session:'12345678-abcd-abcd-abcd-123456789abc',mapVersion:1,selectionVersion:1,selected:null,phase:'waiting'};
  let checks=0;const assert=(ok,message)=>{checks++;if(!ok)throw Error(message);};
  const original=window.fetch,descriptor=Object.getOwnPropertyDescriptor(document,'hidden');
  const open=document.querySelector('#open'),disabled=open.disabled,title=open.title,note=document.querySelector('#live-status').textContent;
  const wait=ms=>new Promise(r=>setTimeout(r,ms));
  const until=async predicate=>{let n=0;while(!predicate()){if(++n>150)throw Error('Live client test timeout');await wait(20);}};
  const pending=[];let requests=0,hidden=false,dispose;
  const calls=[];const view=Object.fromEntries(['clear','clearSelection','select','load','focus'].map(key=>[key,()=>{calls.push(key);return true;}]));
  view.state=()=>({zoom:1});
  try {
    assert(validateLiveStatus(base).phase==='waiting','Accept bounded status');
    for(const mutate of [s=>s.extra=true,s=>s.mapVersion=NaN,s=>s.session='not-a-session',s=>s.selected='0001',
      s=>s.phase='order',s=>s.selectionVersion=-1,s=>s.selected='<x>']){
      const copy={...base};mutate(copy);let failed=false;try{validateLiveStatus(copy);}catch{failed=true;}
      assert(failed,'Reject malformed live status');
    }
    Object.defineProperty(document,'hidden',{configurable:true,get:()=>hidden});
    window.fetch=()=>{requests++;return requests===1?Promise.resolve(new Response(JSON.stringify(base))):new Promise(resolve=>pending.push(resolve));};
    dispose=await startLive(view);await until(()=>pending.length===1);
    hidden=true;document.dispatchEvent(new Event('visibilitychange'));const before=calls.length,count=requests;
    pending[0](new Response(JSON.stringify({...base,phase:'ready',selected:'1552'})));await wait(800);
    assert(calls.length===before,'Late ignored-abort status cannot mutate hidden view');
    assert(requests===count,'Hidden companion stops polling');
    hidden=false;document.dispatchEvent(new Event('visibilitychange'));await until(()=>pending.length===2);
    const mode=(epoch,active)=>window.dispatchEvent(new CustomEvent('counselor-view-mode',{detail:{epoch,active}}));
    mode(2,false);const pausedCalls=calls.length,pausedRequests=requests;
    pending[1](new Response(JSON.stringify({...base,phase:'ready',selected:'1552'})));await wait(700);
    assert(calls.length===pausedCalls,'Late ignored-abort response cannot refill suspended renderer');
    assert(requests===pausedRequests,'Suspended renderer stops polling');
    mode(1,true);await wait(600);assert(requests===pausedRequests,'Stale activation cannot resume a newer suspension');
    mode(3,true);await until(()=>pending.length===3);
    mode(2,false);pending[2](new Response(JSON.stringify(base)));await until(()=>pending.length===4);
    assert(requests>pausedRequests,'New activation resumes polling and stale close cannot pause it');
    dispose();const closed=calls.length;
    pending[3](new Response(JSON.stringify({...base,phase:'ready',selected:'1552'})));await wait(700);
    assert(calls.length===closed,'Late ignored-abort status cannot touch disposed renderer');
    const stopped=requests;await wait(600);assert(requests===stopped,'Disposed companion stops polling');
  } finally {
    dispose?.();window.fetch=original;if(descriptor)Object.defineProperty(document,'hidden',descriptor);else delete document.hidden;
    open.disabled=disabled;open.title=title;document.querySelector('#live-status').textContent=note;
  }
  return {passed:true,checks};
}
