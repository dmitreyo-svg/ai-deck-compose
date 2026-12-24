(function(){
  const defs=[
    ['#st','[01 // SYS-CTRL]','МОДЕЛЬ И ОЗУ'],
['#prof','[02 // CHAT-CODE]','ЧАТ, КОД И TTS'],
    ['#bc','[03 // 3D-BOB]','3D МОДЕЛИ .PIPE -> STL'],
    ['#sdm','[04 // IMG-SD]','ГЕНЕРАЦИЯ КАРТИНОК'],
['#fl','[05 // OUT-FILES]','ФАЙЛЫ AI-OUT']
  ];
  let saved={};
  try{saved=JSON.parse(localStorage.getItem('deckFold')||'{}');}catch(e){}
  defs.forEach(([sel,code,desc],i)=>{
    const el=document.querySelector(sel);
    const box=el&&el.closest('.box');
    if(!box||box.querySelector('.mod-h'))return;
    const body=document.createElement('div');body.className='mod-b';
    while(box.firstChild)body.appendChild(box.firstChild);
    const hdr=document.createElement('div');hdr.className='mod-h';
    const left=document.createElement('span');left.textContent=code+' · '+desc;
    const right=document.createElement('span');right.className='mod-s';
    const key='m'+i;
    const apply=f=>{box.classList.toggle('folded',f);right.textContent=f?'[ + ]':'[ - ]';};
    apply(!!saved[key]);
    hdr.onclick=()=>{const nf=!box.classList.contains('folded');apply(nf);saved[key]=nf;try{localStorage.setItem('deckFold',JSON.stringify(saved));}catch(e){}};
    hdr.append(left,right);box.append(hdr,body);
  });
})();
(function(){
  const cv=$('stl3d');if(!cv)return;
  cv.onpointerdown=e=>{stlDrag=[e.clientX,e.clientY,stlYaw,stlPitch];cv.setPointerCapture(e.pointerId);};
  cv.onpointermove=e=>{if(!stlDrag)return;stlYaw=stlDrag[2]+(e.clientX-stlDrag[0])*0.012;stlPitch=stlDrag[3]+(e.clientY-stlDrag[1])*0.012;drawStl();};
  cv.onpointerup=()=>{stlDrag=null;};
  cv.onpointercancel=()=>{stlDrag=null;};
})();
(function(){
  function mountLlm(){
    const stEl=$('st');
    if(!stEl||$('llmSwitch'))return;
    const bar=document.createElement('div');
    bar.id='llmSwitch';
    bar.className='row';
    bar.style.cssText='gap:6px;margin:6px 0;align-items:center';
    [['1.7b','1.7B'],['coder','CODER'],['4b','4B'],['online','ONLINE'],['online-code','ON-CODE']].forEach(([m,lbl])=>{
      const b=document.createElement('button');
      b.type='button';
      b.textContent=lbl;
      b.onclick=async()=>{
        badge.textContent='LLM: ...';
        await fetch('/api/llm/switch?mode='+encodeURIComponent(m),{method:'POST'});
        setTimeout(syncLlm,2200);
        setTimeout(syncLlm,5000);
      };
      bar.appendChild(b);
    });
    const badge=document.createElement('span');
    badge.id='llmActive';
    badge.style.cssText='margin-left:auto;padding:4px 8px;font-size:11px;color:var(--text);border:1px solid var(--muted)';
    badge.textContent='LLM: ...';
    bar.appendChild(badge);
    stEl.parentNode.insertBefore(bar,stEl);
    async function syncLlm(){
      try{
        const r=await fetch('/api/llm/status');
        const j=await r.json();
        const cur=j.active||'OFF';
        badge.textContent='LLM: '+cur;
        if(j.model){
          document.querySelectorAll('select').forEach(s=>{
            if(Array.from(s.options).some(o=>o.value===j.model||o.text===j.model))s.value=j.model;
          });
        }
        if(typeof st==='function')st();
        bar.querySelectorAll('button').forEach(btn=>{
          btn.style.outline=(btn.textContent===cur)?'1px solid var(--text)':'none';
        });
      }catch(e){badge.textContent='LLM: ?';}
    }
    syncLlm();
    setInterval(syncLlm,15000);
  }
  if(document.readyState==='loading')document.addEventListener('DOMContentLoaded',mountLlm);
  else mountLlm();
})();
(function(){
  function mountSd(){
    const sdm=$('sdm');
    if(!sdm||$('sdSwitch'))return;
    const bar=document.createElement('div');
    bar.id='sdSwitch';
    bar.className='row';
    bar.style.cssText='gap:6px;margin:6px 0;align-items:center;flex-wrap:wrap';
    [['turbo','TURBO'],['epic','EPIC'],['dream','DREAM'],['anime','ANIME'],['book','BOOK'],['ghost','GHOST'],['online','ONLINE']].forEach(([m,lbl])=>{
      const b=document.createElement('button');
      b.type='button';
      b.textContent=lbl;
      b.onclick=async()=>{
        await fetch('/api/sd/switch?mode='+encodeURIComponent(m),{method:'POST'});
        if(['epic','dream','anime','book','ghost'].includes(m)){if($('stp'))$('stp').value='4';if($('cfg'))$('cfg').value='1.0';}
        else{if($('stp'))$('stp').value='2';if($('cfg'))$('cfg').value='1.0';}
        syncSd();
      };
      bar.appendChild(b);
    });
    const info=document.createElement('div');
    info.id='sdLive';
    info.style.cssText='width:100%;font-size:11px;color:var(--cyan);padding:4px 6px;border:1px solid var(--muted);background:var(--well)';
    info.textContent='SD: ожидание';
    bar.appendChild(info);
    const track=document.createElement('div');
    track.id='sdTrack';
    track.style.cssText='width:100%;height:6px;background:#090b0c;border:1px solid #5c4316;overflow:hidden';
    const fill=document.createElement('div');
    fill.id='sdBar';
    fill.style.cssText='height:100%;width:0%;background:#d99a26;transition:width .35s';
    track.appendChild(fill);
    bar.appendChild(track);
    const lbox=document.createElement('div');
    lbox.id='loraBox';
    lbox.style.cssText='width:100%;margin-top:4px;padding:6px;border:1px solid var(--muted);background:var(--well);font-size:10px';
    const lhead=document.createElement('div');
    lhead.style.cssText='display:flex;gap:6px;align-items:center;margin-bottom:4px';
    const ltitle=document.createElement('span');
    ltitle.style.cssText='color:var(--amber);font-weight:700';
    ltitle.textContent='LORA / ПАТЧИ (SD 1.5)';
    const lup=document.createElement('label');
    lup.style.cssText='margin-left:auto;padding:3px 6px;border:1px solid var(--cyan);color:var(--cyan);cursor:pointer';
    lup.textContent='+ .SAFETENSORS';
    const linp=document.createElement('input');
    linp.type='file';
    linp.accept='.safetensors';
    linp.style.display='none';
    linp.onchange=async()=>{
      const f=linp.files&&linp.files[0];
      if(!f)return;
      ltitle.textContent='ЗАГРУЗКА '+f.name+'...';
      await fetch('/api/sd/loras/upload?name='+encodeURIComponent(f.name),{method:'POST'});
      linp.value='';
      ltitle.textContent='LORA / ПАТЧИ (SD 1.5)';
      loadLoras();
    };
    lup.appendChild(linp);
    lhead.appendChild(ltitle);
    lhead.appendChild(lup);
    const llist=document.createElement('div');
    lbox.appendChild(lhead);
    lbox.appendChild(llist);
    bar.appendChild(lbox);
    let loraState=[];
    async function saveLoras(){
      const payload=loraState.filter(x=>!x.system).map(x=>({name:x.name,enabled:x.enabled,weight:x.weight}));
      await fetch('/api/sd/loras/save?cfg='+encodeURIComponent(JSON.stringify(payload)),{method:'POST'});
    }
    async function loadLoras(){
      try{
        const r=await fetch('/api/sd/loras');
        const j=await r.json();
        loraState=j.loras||[];
        llist.innerHTML='';
        if(!loraState.length){llist.textContent='Папка ~/models/lora пуста';return;}
        loraState.forEach(it=>{
          const row=document.createElement('div');
          row.style.cssText='display:flex;gap:6px;align-items:center;margin:3px 0';
          const cb=document.createElement('input');
          cb.type='checkbox';
          cb.checked=it.system?true:!!it.enabled;
          cb.disabled=!!it.system;
          const nm=document.createElement('span');
          nm.style.cssText='flex:1;min-width:90px;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;color:var(--text)';
          nm.textContent=`${it.name} (${it.mb} МБ)`+(it.system?' [LCM авто]':'');
          const rg=document.createElement('input');
          rg.type='range';
          rg.min='0.1';rg.max='1.5';rg.step='0.05';
          rg.value=it.system?'1':String(it.weight||0.7);
          rg.disabled=!!it.system;
          rg.style.width='76px';
          const wv=document.createElement('span');
          wv.style.cssText='width:30px;text-align:right;color:var(--cyan)';
          wv.textContent=rg.value;
          cb.onchange=()=>{it.enabled=cb.checked;saveLoras();};
          rg.oninput=()=>{wv.textContent=rg.value;it.weight=parseFloat(rg.value);};
          rg.onchange=()=>{saveLoras();};
          row.appendChild(cb);row.appendChild(nm);row.appendChild(rg);row.appendChild(wv);
          llist.appendChild(row);
        });
      }catch(e){}
    }
    loadLoras();
    sdm.parentNode.insertBefore(bar,sdm);
    sdm.addEventListener('change',()=>{
      if(sdm.value)fetch('/api/sd/switch?mode='+encodeURIComponent(sdm.value),{method:'POST'});
    });
    async function syncSd(){
      try{
        const r=await fetch('/api/sd/status');
        const j=await r.json();
        const sel=j.selected||j.model||'';
        if(sel&&Array.from(sdm.options).some(o=>o.value===sel||o.text===sel))sdm.value=sel;
        const sdTag=/epic/i.test(sel)?'EPIC':(/dream/i.test(sel)?'DREAM':(/meina/i.test(sel)?'ANIME':(/counterfeit/i.test(sel)?'BOOK':(/ghost/i.test(sel)?'GHOST':(sel==='online'?'ONLINE':'TURBO')))));
        bar.querySelectorAll('button').forEach(btn=>{
          btn.style.outline=(btn.textContent===sdTag)?'1px solid var(--text)':'none';
        });
        const rem=(j.total>0)?Math.max(0,j.total-j.cur):0;
        const eta=(j.eta!==null&&j.eta!==undefined)?` · осталось ~${j.eta}с`:'';
        const spd=j.speed?` · ${j.speed}`:'';
        const stepTxt=(j.total>0)?` · ${j.cur}/${j.total} (ост. ${rem})`:'';
        const el=j.elapsed?` · прошло ${j.elapsed}с`:'';
        info.textContent=`SD [${j.stage||'IDLE'}] ${sdTag}${stepTxt}${el}${eta}${spd}`;
        const pct=(j.stage==='DONE')?100:((j.total>0)?Math.min(100,Math.round((j.cur/j.total)*100)):(j.running?8:0));
        const col=(j.stage==='DONE')?'#c4e86b':((j.stage==='ERR')?'#e05252':((j.stage==='VAE')?'#38d9c0':'#d99a26'));
        fill.style.width=pct+'%';
        fill.style.background=col;
      }catch(e){}
    }
    syncSd();
    setInterval(syncSd,1500);
  }
  if(document.readyState==='loading')document.addEventListener('DOMContentLoaded',mountSd);
  else mountSd();
})();
(function(){function m(){
  const fl=$('fl');if(!fl||$('sysDisk'))return;
  const bx=document.createElement('div');bx.id='sysDisk';
  bx.style.cssText='margin:6px 0;padding:6px;border:1px solid var(--muted);background:var(--well);font-size:10px';
  const hd=document.createElement('div');hd.style.cssText='display:flex;gap:6px;align-items:center;cursor:pointer;color:var(--cyan);font-weight:700';
  const bg=document.createElement('span');bg.textContent='ПАМЯТЬ: ...';
  const rf=document.createElement('button');rf.type='button';rf.textContent='↻';rf.style.cssText='margin-left:auto;width:auto;padding:2px 8px;font-size:10px';
  const bd=document.createElement('div');bd.style.cssText='margin-top:5px;white-space:pre-wrap;color:var(--text);line-height:1.35';
  hd.appendChild(bg);hd.appendChild(rf);bx.appendChild(hd);bx.appendChild(bd);fl.before(bx);
  bg.onclick=()=>{bd.style.display=bd.style.display==='none'?'block':'none';};
  async function ld(){try{const j=await (await fetch('/api/sys/storage')).json();
    bg.textContent=`ДИСК ${j.df}/${j.dt} ГБ · ОЗУ ${j.rf} ГБ · МОДЕЛИ ${j.mg} ГБ`;
    const ls=[];for(const k of ['llm','sd','lora','tts','ai-out']){const a=(j.cats&&j.cats[k])||[];
      ls.push(`[${k.toUpperCase()}] (${a.reduce((x,y)=>x+y.mb,0).toFixed(1)} МБ)`);
      a.forEach(y=>ls.push(`  • ${y.name} — ${y.mb} МБ`));}
    bd.innerHTML='';for(const k of ['llm','sd','lora','tts','ai-out']){const a=(j.cats&&j.cats[k])||[];const h=document.createElement('div');h.style.cssText='color:var(--amber);margin-top:3px';h.textContent=`[${k.toUpperCase()}] (${a.reduce((x,y)=>x+y.mb,0).toFixed(1)} МБ)`;bd.appendChild(h);a.forEach(y=>{const rw=document.createElement('div');rw.style.cssText='display:flex;gap:6px;align-items:center';const sp=document.createElement('span');sp.style.cssText='flex:1;overflow:hidden;text-overflow:ellipsis;white-space:nowrap';sp.textContent=`• ${y.name} — ${y.mb} МБ${y.stl?' '+y.stl:''}`;let pv=null;if(k==='ai-out'&&/\.(png|jpe?g|webp|gif)$/i.test(y.name)){sp.style.cursor='pointer';sp.style.color='var(--cyan)';sp.onclick=()=>{if(pv){pv.remove();pv=null;return;}pv=document.createElement('div');pv.style.cssText='margin:4px 0';const im=document.createElement('img');im.src='/api/sys/file?name='+encodeURIComponent(y.name);im.style.cssText='display:block;max-width:100%;max-height:220px;border:1px solid var(--muted)';const sb=document.createElement('button');sb.type='button';sb.textContent='В + ФОТО';sb.style.cssText='width:auto;margin-top:4px;padding:2px 8px;font-size:9px;border:1px solid var(--cyan);color:var(--cyan)';sb.onclick=()=>{const cv=document.createElement('canvas'),k=Math.min(1,1024/Math.max(im.naturalWidth||1,im.naturalHeight||1));cv.width=Math.max(1,Math.round((im.naturalWidth||512)*k));cv.height=Math.max(1,Math.round((im.naturalHeight||512)*k));cv.getContext('2d').drawImage(im,0,0,cv.width,cv.height);window._chatImg=cv.toDataURL('image/jpeg',0.85);const lb=$('imgPickLbl');if(lb)lb.textContent='ФОТО ГОТОВО ×';const cb=Array.from(document.querySelectorAll('.box')).find(el=>{const h=el.querySelector('.mod-h');return h&&h.textContent.includes('02 //');});if(cb){cb.classList.remove('folded');cb.scrollIntoView({behavior:'smooth'});}};pv.appendChild(im);pv.appendChild(sb);rw.after(pv);};}rw.appendChild(sp);if(k==='ai-out'||k==='lora'){const dl=document.createElement('button');dl.type='button';dl.textContent='×';dl.style.cssText='width:auto;padding:0 6px;font-size:10px;border:1px solid #e05a47;color:#f87171';dl.onclick=async()=>{if(!confirm('Удалить '+y.name+'?'))return;await fetch(`/api/sys/rm?cat=${k}&name=${encodeURIComponent(y.name)}`,{method:'POST'});ld();};rw.appendChild(dl);}bd.appendChild(rw);});}}catch(e){bg.textContent='ПАМЯТЬ: ошибка';}}
  rf.onclick=e=>{e.stopPropagation();ld();};ld();
}document.readyState==='loading'?document.addEventListener('DOMContentLoaded',m):m();})();
(function(){function m(){
  const eq=$('aveq');if(!eq||$('ttsStopBtn'))return;
  eq.style.flexDirection='column';
  eq.style.height='auto';
  eq.style.marginTop='-18px';
  eq.style.gap='5px';
  const bt=document.createElement('button');
  bt.id='ttsStopBtn';bt.type='button';bt.textContent='СТОП';
  bt.style.cssText='width:100%;padding:3px 4px;font-size:9px;border:1px solid #e05a47;color:#f87171;background:var(--well);cursor:pointer';
  bt.onclick=()=>{
    try{if(typeof curAudio!=='undefined'&&curAudio){curAudio.pause();curAudio.currentTime=0;curAudio=null;}}catch(e){}
    try{if(window.speechSynthesis)window.speechSynthesis.cancel();}catch(e){}
    eq.classList.remove('active');
    if(typeof setAv==='function')setAv('','Готов');
  };
  eq.appendChild(bt);
}document.readyState==='loading'?document.addEventListener('DOMContentLoaded',m):m();})();
(function(){function m(){
  const cp=$('cp');if(!cp||$('imgPickLbl'))return;
  const lb=document.createElement('label');lb.id='imgPickLbl';lb.textContent='+ ФОТО';
  lb.style.cssText='display:inline-block;margin:4px 0;padding:4px 8px;border:1px solid var(--cyan);color:var(--cyan);font-size:10px;cursor:pointer';
  const inp=document.createElement('input');inp.type='file';inp.accept='image/*';inp.style.display='none';
  inp.onchange=()=>{const f=inp.files&&inp.files[0];if(!f)return;
    const rd=new FileReader();rd.onload=()=>{const im=new Image();im.onload=()=>{
      const k=Math.min(1,1024/Math.max(im.width,im.height));
      const c=document.createElement('canvas');c.width=Math.round(im.width*k);c.height=Math.round(im.height*k);
      c.getContext('2d').drawImage(im,0,0,c.width,c.height);
      window._chatImg=c.toDataURL('image/jpeg',0.85);lb.textContent='ФОТО ГОТОВО ×';
    };im.src=rd.result;};rd.readAsDataURL(f);inp.value='';};
  lb.appendChild(inp);cp.after(lb);const rb=document.createElement('button');rb.type='button';rb.textContent='В РЕФ-ПРОМПТ';rb.style.cssText='width:auto;margin:4px 0 4px 6px;padding:4px 8px;border:1px solid var(--amber);color:var(--amber);font-size:10px';rb.onclick=()=>{const t=($('co')&&$('co').textContent||'').trim();if(!t||!$('dp'))return;$('dp').value=t.replace(/^Поставлено[^\n]*\n/,'').trim();const bx=$('dp').closest('.box');if(bx){bx.classList.remove('folded');bx.scrollIntoView({behavior:'smooth'});}};lb.after(rb);
}document.readyState==='loading'?document.addEventListener('DOMContentLoaded',m):m();})();
(function(){function m(){
  if($('hubTabBox'))return;
  const box=document.createElement('div');box.id='hubTabBox';box.className='box';box.style.order='65';
  const mh=document.createElement('div');mh.className='mod-h';
  mh.innerHTML='<span><span class="mod-ico">//</span>07 // MODEL-HUB</span><span class="mod-s">HF SEARCH</span>';
  const mb=document.createElement('div');mb.className='mod-b';
  mh.onclick=()=>box.classList.toggle('folded');
  const row=document.createElement('div');row.style.cssText='display:flex;gap:4px;margin-bottom:6px';
  const cat=document.createElement('select');cat.style.cssText='width:72px;font-size:10px';
  ['lora','sd','llm','tts'].forEach(c=>{const o=document.createElement('option');o.value=c;o.textContent=c.toUpperCase();cat.appendChild(o);});
  const q=document.createElement('input');q.placeholder='Поиск LoRA, патчей, SD, GGUF...';q.style.cssText='flex:1;min-width:110px;font-size:10px';
  const go=document.createElement('button');go.type='button';go.textContent='НАЙТИ';go.style.cssText='width:auto;padding:3px 8px;font-size:10px';
  row.appendChild(cat);row.appendChild(q);row.appendChild(go);
  const tags=document.createElement('div');tags.style.cssText='display:flex;gap:4px;margin-bottom:6px;flex-wrap:wrap';
  const st=document.createElement('div');st.style.cssText='font-size:10px;color:var(--amber);margin-bottom:4px';
  const res=document.createElement('div');res.style.cssText='display:flex;flex-direction:column;gap:4px;font-size:10px';
  let tm=null;async function poll(){try{const j=await (await fetch('/api/sys/dl/status')).json();st.textContent=j.msg==='idle'?'':j.msg;if(!j.running&&tm){clearInterval(tm);tm=null;if(typeof loadLoras==='function')loadLoras();}}catch(e){}}
  async function startDl(id){st.textContent='Запуск: '+id;await fetch(`/api/sys/dl?cat=${cat.value}&src=${encodeURIComponent(id)}`,{method:'POST'});if(!tm)tm=setInterval(poll,2000);}
  async function runSearch(){if(!q.value.trim())return;res.textContent='Поиск...';try{const j=await (await fetch(`/api/sys/search?cat=${cat.value}&q=${encodeURIComponent(q.value.trim())}`)).json();res.innerHTML='';const arr=j.items||[];if(!arr.length){res.textContent='Ничего не найдено';return;}arr.forEach(it=>{const r=document.createElement('div');r.style.cssText='display:flex;gap:6px;align-items:center;padding:4px;border:1px solid var(--muted);background:var(--well)';const nm=document.createElement('span');nm.style.cssText='flex:1;overflow:hidden;text-overflow:ellipsis;white-space:nowrap';nm.textContent=`${it.id} (${it.dl})`;const b=document.createElement('button');b.type='button';b.textContent='СКАЧАТЬ';b.style.cssText='width:auto;padding:2px 6px;font-size:9px;border:1px solid var(--cyan);color:var(--cyan)';b.onclick=()=>startDl(it.id);r.appendChild(nm);r.appendChild(b);res.appendChild(r);});}catch(e){res.textContent='Ошибка поиска';}}
  ['detail','anime','lighting'].forEach(tg=>{const b=document.createElement('button');b.type='button';b.textContent=tg.toUpperCase();b.style.cssText='width:auto;padding:2px 6px;font-size:9px';b.onclick=()=>{cat.value='lora';q.value=tg;runSearch();};tags.appendChild(b);});
  go.onclick=runSearch;q.onkeydown=e=>{if(e.key==='Enter')runSearch();};
  mb.appendChild(row);mb.appendChild(tags);mb.appendChild(st);mb.appendChild(res);box.appendChild(mh);box.appendChild(mb);document.body.appendChild(box);poll();
}document.readyState==='loading'?document.addEventListener('DOMContentLoaded',m):m();})();
(function(){function m(){
  const old=$('webDeckBox');if(old)old.remove();
  const box=document.createElement('div');box.id='webDeckBox';box.className='box';box.style.order='70';
  const mh=document.createElement('div');mh.className='mod-h';
  mh.innerHTML='<span><span class="mod-ico">//</span>08 // WEB-DECK</span><span class="mod-s">LIVE VIEW</span>';
  const mb=document.createElement('div');mb.className='mod-b';
  mh.onclick=()=>box.classList.toggle('folded');
  const row=document.createElement('div');row.style.cssText='display:flex;gap:4px;margin-bottom:6px';
  const bk=document.createElement('button');bk.type='button';bk.textContent='←';bk.style.cssText='width:auto;padding:3px 7px;font-size:10px';
  const u=document.createElement('input');u.placeholder='https://... (сайт или ссылка на файл)';u.style.cssText='flex:1;min-width:110px;font-size:10px';
  const go=document.createElement('button');go.type='button';go.textContent='ОТКРЫТЬ';go.style.cssText='width:auto;padding:3px 8px;font-size:10px';
  let rawMode=false;const th=document.createElement('button');th.type='button';th.textContent='СТИЛЬ';th.style.cssText='width:auto;padding:3px 6px;font-size:9px;border:1px solid var(--cyan);color:var(--cyan)';row.appendChild(bk);row.appendChild(th);row.appendChild(u);row.appendChild(go);
  const st=document.createElement('div');st.style.cssText='font-size:10px;color:var(--amber);margin-bottom:4px';
  const fr=document.createElement('iframe');fr.style.cssText='width:100%;height:420px;border:1px solid var(--muted);background:#0d1014;display:none';
  const hist=[];
  function guessCat(h){const l=h.toLowerCase();if(/\.gguf(\?|$)/.test(l))return 'llm';if(/\.onnx(\?|$)/.test(l))return 'tts';if(/lora/.test(l)&&/\.safetensors/.test(l))return 'lora';if(/\.(safetensors|ckpt)(\?|$)/.test(l))return 'sd';return 'ai-out';}
  async function dl(href){const c=guessCat(href);st.textContent=`Скачиваю в ${c.toUpperCase()}...`;await fetch(`/api/sys/dl?cat=${c}&src=${encodeURIComponent(href)}`,{method:'POST'});}
  function nav(target,push){let v=(target||u.value||'').trim();if(!v)return;if(!/^https?:\/\//i.test(v))v='https://'+v;if(push!==false&&u.value&&u.value!==v)hist.push(u.value);u.value=v;st.textContent=v;fr.style.display='block';fr.src='/api/web/view?url='+encodeURIComponent(v)+(rawMode?'&raw=1':'');}
  window.addEventListener('message',e=>{const d=e.data||{};if(d.type==='deckNav'&&d.url)nav(d.url,true);if(d.type==='deckDl'&&d.url)dl(d.url);});
  bk.onclick=()=>{if(hist.length)nav(hist.pop(),false);};th.onclick=()=>{rawMode=!rawMode;th.textContent=rawMode?'ОРИГИНАЛ':'СТИЛЬ';if(u.value.trim())nav(u.value,false);};
  go.onclick=()=>nav(u.value,true);u.onkeydown=e=>{if(e.key==='Enter')nav(u.value,true);};
  const bm=document.createElement('div');bm.style.cssText='display:flex;gap:4px;margin-bottom:6px;flex-wrap:wrap';const hfHost='https://hugging'+'face.co/models?sort=downloads&search=';[['HF SD',hfHost+'sd15+fp16'],['HF LORA',hfHost+'lora+sd15'],['HF GGUF',hfHost+'gguf+q4_k_m']].forEach(([lb,hr])=>{const b=document.createElement('button');b.type='button';b.textContent=lb;b.style.cssText='width:auto;padding:2px 6px;font-size:9px';b.onclick=()=>nav(hr,true);bm.appendChild(b);});mb.appendChild(row);mb.appendChild(bm);mb.appendChild(st);mb.appendChild(fr);box.appendChild(mh);box.appendChild(mb);document.body.appendChild(box);
}document.readyState==='loading'?document.addEventListener('DOMContentLoaded',m):m();})();
(function(){function m(){
  const gal=$('gal');if(!gal||$('gifFromFrameBtn'))return;
  const rw=document.createElement('div');rw.style.cssText='display:flex;gap:6px;align-items:center;margin:5px 0';
  const bt=document.createElement('button');bt.id='gifFromFrameBtn';bt.type='button';bt.textContent='GIF ИЗ КАДРА';
  bt.style.cssText='width:auto;padding:4px 8px;font-size:10px;border:1px solid var(--cyan);color:var(--cyan)';
  const st=document.createElement('span');st.style.cssText='font-size:10px;color:var(--amber)';
  bt.onclick=async()=>{
    const pr=($('dp')&&$('dp').value||'').trim();
    st.textContent='Запуск GIF...';
    const r=await fetch('/api/sd/gif',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({prompt:pr})});
    const j=await r.json();
    st.textContent=j.ok?`Сборка: ${j.src} -> ${j.out}`:(j.error||'Ошибка');
  };
  rw.appendChild(bt);rw.appendChild(st);gal.after(rw);
}document.readyState==='loading'?document.addEventListener('DOMContentLoaded',m):m();})();
(function(){function m(){
  if($('termuxBox'))return;
  const box=document.createElement('div');box.id='termuxBox';box.className='box';box.style.order='75';
  const mh=document.createElement('div');mh.className='mod-h';
  mh.innerHTML='<span><span class="mod-ico">//</span>09 // TERMUX-SH</span><span class="mod-s">SHELL</span>';
  const mb=document.createElement('div');mb.className='mod-b';
  mh.onclick=()=>box.classList.toggle('folded');
  const row=document.createElement('div');row.style.cssText='display:flex;gap:4px;margin-bottom:6px';
  const inp=document.createElement('input');inp.placeholder='Команда bash (например: ~/bin/deck-check)';inp.style.cssText='flex:1;min-width:110px;font-size:10px';
  const go=document.createElement('button');go.type='button';go.textContent='ПУСК';go.style.cssText='width:auto;padding:3px 8px;font-size:10px;border:1px solid var(--cyan);color:var(--cyan)';
  row.appendChild(inp);row.appendChild(go);
  const bar=document.createElement('div');bar.style.cssText='display:flex;flex-wrap:wrap;gap:4px;margin-bottom:6px';
  const out=document.createElement('pre');out.style.cssText='margin:0;padding:6px;max-height:220px;overflow:auto;font-size:10px;background:var(--well);border:1px solid var(--muted);white-space:pre-wrap;color:var(--text)';
  async function run(c){const cmd=(c!==undefined?c:inp.value||'').trim();if(!cmd)return;inp.value=cmd;out.textContent='$ '+cmd+'\n...';try{const r=await fetch('/api/sys/sh',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({cmd})});const j=await r.json();out.textContent=`$ ${cmd}  [rc=${j.rc}]\n${j.out||j.error||''}`;}catch(e){out.textContent='Ошибка запроса';}}
  [['CHECK','~/bin/deck-check'],['ВОССТ.','~/bin/deck-check --fix'],['ДИСК','df -h ~ && free -h'],['МОДЕЛИ','du -sh ~/models/* ~/storage/downloads/ai-out'],['ЛОГИ','tail -n 20 ~/.llama-server.log ~/hub.log'],['ОШИБКИ','grep -iE "error|traceback|fail|killed|oom" ~/hub.log ~/.llama-server.log ~/.piper-daemon.log | tail -n 30 || echo CLEAN'],['ЧИСТКА 7Д','find ~/storage/downloads/ai-out -maxdepth 1 -type f \( -name "chat_*.png" -o -name "tts*.wav" \) -mtime +7 -print -delete && df -h ~'],['БЭКАП','cp ~/hub.py ~/hub.py.clean && tar --ignore-failed-read -czf ~/storage/downloads/ai-deck-backup.tar.gz -C "$HOME" hub.py bin/draw.sh bin/gif.sh bin/say.sh bin/bob bin/llm.sh bin/online-proxy.py bin/piper-daemon.py bin/deck-check .sd-model .sd-loras.json .shortcuts/ai-hub.sh workspace .config/opencode/opencode.json && ls -lh ~/storage/downloads/ai-deck-backup.tar.gz'],['ПРОВЕРКА ТАР','tar -tzf ~/storage/downloads/ai-deck-backup.tar.gz | wc -l && ls -lh ~/storage/downloads/ai-deck-backup.tar.gz'],['СТОП SD','pkill -f sd-cli && echo STOPPED || echo IDLE'],['ОТКАТ UI','[ -f ~/hub.py.clean ] && cp ~/hub.py.clean ~/hub.py && python -m py_compile ~/hub.py && (nohup bash -c "sleep 1; pkill -9 -f hub.py || true; sleep 1; nohup python -u ~/hub.py > ~/hub.log 2>&1 &" >/dev/null 2>&1 &) && echo ROLLBACK_OK || echo NO_CLEAN']].forEach(([lb,cm])=>{const b=document.createElement('button');b.type='button';b.textContent=lb;b.style.cssText='width:auto;padding:2px 6px;font-size:9px';b.onclick=()=>run(cm);bar.appendChild(b);});
  go.onclick=()=>run();const hk='deckTermuxHist';let hl=[];try{hl=JSON.parse(localStorage.getItem(hk)||'[]');}catch(e){}let hi=hl.length;inp.onkeydown=e=>{if(e.key==='Enter'){const v=inp.value.trim();if(v){hl=hl.filter(x=>x!==v);hl.push(v);hl=hl.slice(-15);try{localStorage.setItem(hk,JSON.stringify(hl));}catch(x){}hi=hl.length;}run();}else if(e.key==='ArrowUp'&&hl.length){e.preventDefault();hi=Math.max(0,hi-1);inp.value=hl[hi]||'';}else if(e.key==='ArrowDown'&&hl.length){e.preventDefault();hi=Math.min(hl.length,hi+1);inp.value=hl[hi]||'';}};
  mb.appendChild(row);mb.appendChild(bar);mb.appendChild(out);box.appendChild(mh);box.appendChild(mb);document.body.appendChild(box);
}document.readyState==='loading'?document.addEventListener('DOMContentLoaded',m):m();})();
(function(){function fix(){
  const el=$('llmActive');if(!el)return;
  if(el.parentElement)el.parentElement.style.flexWrap='wrap';
  el.style.cssText='width:100%;flex:1 0 100%;order:99;margin-top:4px;padding:3px 6px;font-size:10px;text-align:left;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;border:1px solid var(--muted);background:var(--well);color:var(--cyan)';
  const clean=()=>{const t=(el.textContent||'').replace(/^LLM\s*:\s*/i,'').trim();const v=t||'OFF';if(el.textContent!==v)el.textContent=v;};
  clean();
  if(!el.dataset.obs){el.dataset.obs='1';new MutationObserver(clean).observe(el,{childList:true,characterData:true,subtree:true});}
}document.readyState==='loading'?document.addEventListener('DOMContentLoaded',fix):fix();})();
(function(){function mountNav(){
  if(!$('deckNavBar')){
    const nb=document.createElement('div');nb.id='deckNavBar';
    nb.style.cssText='position:sticky;top:0;z-index:999;display:flex;gap:3px;padding:4px;background:var(--well);border-bottom:1px solid var(--muted);overflow-x:auto';
    ['01','02','03','04','05','06','07','08','09'].forEach(num=>{
      const b=document.createElement('button');b.type='button';b.textContent=num;
      b.style.cssText='flex:1;min-width:28px;padding:3px 2px;font-size:10px;border:1px solid var(--muted)';
      b.onclick=()=>{const bx=Array.from(document.querySelectorAll('.box')).find(el=>{const h=el.querySelector('.mod-h');return h&&h.textContent.includes(num+' //');});if(bx){bx.classList.remove('folded');bx.scrollIntoView({behavior:'smooth'});}};
      nb.appendChild(b);
    });
    const tg=document.createElement('button');tg.type='button';tg.textContent='−';tg.title='Свернуть / развернуть все';tg.style.cssText='flex:0 0 28px;padding:3px 2px;font-size:11px;border:1px solid var(--amber);color:var(--amber)';tg.onclick=()=>{const bxs=Array.from(document.querySelectorAll('.box'));const anyOpen=bxs.some(el=>!el.classList.contains('folded'));bxs.forEach(el=>el.classList.toggle('folded',anyOpen));tg.textContent=anyOpen?'+':'−';};nb.appendChild(tg);const rm=document.createElement('span');rm.id='navRamBadge';rm.textContent='--G';const hdrEl=Array.from(document.querySelectorAll('header,div,h1')).find(el=>el.children.length<3&&/AI-DECK\s*\/\/\s*8090/.test(el.textContent||''));if(hdrEl){hdrEl.style.position='relative';rm.style.cssText='position:absolute;top:50%;right:8px;transform:translateY(-50%);padding:2px 5px;font-size:9px;background:var(--well);border:1px solid var(--muted);color:var(--cyan);white-space:nowrap;pointer-events:none';hdrEl.appendChild(rm);}else{rm.style.cssText='position:absolute;top:16px;right:20px;z-index:1001;padding:2px 5px;font-size:9px;background:var(--well);border:1px solid var(--muted);color:var(--cyan);white-space:nowrap;pointer-events:none';document.body.appendChild(rm);}const updRam=async()=>{try{const j=await (await fetch('/api/sys/storage')).json();const rf=Number(j.rf||0);const pts=[rf.toFixed(1)+'G'];if(j.bt!=null)pts.push(Math.round(j.bt)+'°C');if(j.bp!=null)pts.push(j.bp+'%');rm.textContent=pts.join(' · ');rm.style.color=(rf<2.6||(j.bt!=null&&j.bt>=40))?'var(--amber)':'var(--cyan)';}catch(e){}};updRam();setInterval(updRam,15000);
    document.body.prepend(nb);
  }
  const wmap={EPIC:0.45,DREAM:0.65,GHOST:0.50,ANIME:0.35,BOOK:0.35};
  document.addEventListener('click',async e=>{
    const bt=e.target&&e.target.closest&&e.target.closest('button');
    const k=bt&&(bt.textContent||'').trim();
    if(k&&wmap[k]!==undefined&&typeof loraState!=='undefined'){
      let ch=false;loraState.forEach(x=>{if(/detail/i.test(x.name)){x.enabled=true;x.weight=wmap[k];ch=true;}});
      if(ch&&typeof saveLoras==='function'){await saveLoras();if(typeof loadLoras==='function')loadLoras();}
    }
  },true);
}document.readyState==='loading'?document.addEventListener('DOMContentLoaded',mountNav):mountNav();})();
(function(){function mountBobAndClean(){
  Array.from(document.querySelectorAll('button')).forEach(b=>{
    const t=(b.textContent||'').replace(/\s+/g,' ').trim().toUpperCase();
    if(t==='СВЕРНУТЬ ВСЕ'||t==='РАЗВЕРНУТЬ ВСЕ')b.style.display='none';
    if(t==='ПОВТОР TTS')b.style.flex='1 0 100%';
  });
  if($('pipeFormBox'))return;
  const bx=Array.from(document.querySelectorAll('.box')).find(el=>{const h=el.querySelector('.mod-h');return h&&h.textContent.includes('03 //');});
  const mb=bx&&(bx.querySelector('.mod-b')||bx);
  if(!mb)return;
  const w=document.createElement('div');w.id='pipeFormBox';
  w.style.cssText='margin:6px 0;padding:6px;border:1px solid var(--muted);background:var(--well);font-size:10px';
  const r1=document.createElement('div');r1.style.cssText='display:flex;gap:4px;align-items:center';
  const mk=(ph,val)=>{const i=document.createElement('input');i.type='number';i.step='0.5';i.placeholder=ph;i.value=val;i.style.cssText='width:58px;font-size:10px';return i;};
  const ro=mk('ro','20'),ri=mk('ri','10'),hh=mk('h','15');
  const nm=document.createElement('input');nm.placeholder='имя';nm.value='custom';nm.style.cssText='flex:1;min-width:60px;font-size:10px';
  const go=document.createElement('button');go.type='button';go.textContent='СОБРАТЬ STL';
  go.style.cssText='width:auto;padding:3px 7px;font-size:9px;border:1px solid var(--cyan);color:var(--cyan)';
  const inf=document.createElement('div');inf.style.cssText='margin-top:4px;color:var(--amber)';
  const calc=()=>{const a=parseFloat(ro.value)||0,b=parseFloat(ri.value)||0,c=parseFloat(hh.value)||0;if(a<=b||b<0||c<=0){inf.textContent='Нужно ro > ri >= 0 и h > 0';return false;}const cm3=Math.PI*(a*a-b*b)*c/1000;inf.textContent=`pipe(${a}, ${b}, ${c}) · ${cm3.toFixed(2)} см³ · ~${(cm3*1.24).toFixed(1)} г PLA (100%)`;return true;};
  [ro,ri,hh].forEach(x=>x.oninput=calc);calc();
  go.onclick=async()=>{if(!calc())return;const a=parseFloat(ro.value),b=parseFloat(ri.value),c=parseFloat(hh.value);const fn=(nm.value||'custom').replace(/[^a-zA-Z0-9_-]/g,'')||'custom';inf.textContent='Сборка...';const cmd=`mkdir -p ~/workspace ~/storage/downloads/ai-out && echo "pipe(${a}, ${b}, ${c})" > ~/workspace/${fn}.pipe && ~/bin/bob ~/workspace/${fn}.pipe && ( [ -f ~/workspace/${fn}.stl ] && mv -f ~/workspace/${fn}.stl ~/storage/downloads/ai-out/${fn}.stl || ( [ -f ~/workspace/out.stl ] && mv -f ~/workspace/out.stl ~/storage/downloads/ai-out/${fn}.stl ) ) && ls -lh ~/storage/downloads/ai-out/${fn}.stl`;const r=await fetch('/api/sys/sh',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({cmd})});const j=await r.json();inf.textContent=j.rc===0?`Готово: ${fn}.stl`:(j.out||'Ошибка').slice(0,120);};
  r1.appendChild(ro);r1.appendChild(ri);r1.appendChild(hh);r1.appendChild(nm);r1.appendChild(go);w.appendChild(r1);w.appendChild(inf);mb.prepend(w);
}document.readyState==='loading'?document.addEventListener('DOMContentLoaded',mountBobAndClean):mountBobAndClean();})();
(function(){
  const cv=$('stl3d');if(!cv)return;
  const pts=new Map();let lastDist=0;
  cv.addEventListener('pointerdown',e=>{pts.set(e.pointerId,[e.clientX,e.clientY]);});
  cv.addEventListener('pointermove',e=>{
    if(!pts.has(e.pointerId))return;
    pts.set(e.pointerId,[e.clientX,e.clientY]);
    if(pts.size===2){
      stlDrag=null;
      const a=Array.from(pts.values());
      const dist=Math.hypot(a[0][0]-a[1][0],a[0][1]-a[1][1]);
      if(lastDist>8&&dist>8){stlScale=Math.max(0.35,Math.min(4.5,stlScale*(dist/lastDist)));drawStl();}
      lastDist=dist;
    }
  });
  const end=e=>{pts.delete(e.pointerId);if(pts.size<2)lastDist=0;};
  cv.addEventListener('pointerup',end);
  cv.addEventListener('pointercancel',end);
})();
(function(){
  ['cp','bc'].forEach(id=>{
    const el=$(id);if(!el)return;
    const k='deckDraft_'+id;
    try{const v=localStorage.getItem(k);if(v&&!el.value)el.value=v;}catch(e){}
    el.addEventListener('input',()=>{try{localStorage.setItem(k,el.value);}catch(e){}});
  });
})();
(function(){
  if(document.querySelector('.box[data-slot="6"]'))return;
  const uibar=$('uibar'),tbar=$('tbar');
  if(!uibar&&!tbar)return;
  const box=document.createElement('div');
  box.className='box';
  box.setAttribute('data-slot','6');
  const hdr=document.createElement('div');hdr.className='mod-h';
  const left=document.createElement('span');left.textContent='[06 // SETTINGS] · НАСТРОЙКИ ТЕМ И UI';
  const right=document.createElement('span');right.className='mod-s';
  const body=document.createElement('div');body.className='mod-b';
  if(uibar)body.appendChild(uibar);
  if(tbar)body.appendChild(tbar);
  let saved={};
  try{saved=JSON.parse(localStorage.getItem('deckFold')||'{}');}catch(e){}
  const apply=f=>{box.classList.toggle('folded',f);right.textContent=f?'[ + ]':'[ - ]';};
  apply(saved.m5!==undefined?!!saved.m5:true);
  hdr.onclick=()=>{const nf=!box.classList.contains('folded');apply(nf);saved.m5=nf;try{localStorage.setItem('deckFold',JSON.stringify(saved));}catch(e){}};
  hdr.append(left,right);box.append(hdr,body);
  document.body.appendChild(box);
})();
(function(){
  const box=document.querySelector('.box[data-slot="6"] .mod-b');
  if(!box||$('cfgio'))return;
  const wrap=document.createElement('div');
  wrap.id='cfgio';wrap.style.marginTop='6px';
  const ta=document.createElement('textarea');
  ta.rows=2;ta.placeholder='JSON настроек (deckUi / deckTheme / deckFold)';
  const row=document.createElement('div');row.className='row';
  const be=document.createElement('button');be.type='button';be.textContent='ЭКСПОРТ UI';
  be.onclick=()=>{
    let fold={};
    try{fold=JSON.parse(localStorage.getItem('deckFold')||'{}');}catch(e){}
    ta.value=JSON.stringify({
      ui:localStorage.getItem('deckUi')||'deck',
      theme:localStorage.getItem('deckTheme')||'amber',
      fold
    });
    if(navigator.clipboard)navigator.clipboard.writeText(ta.value).catch(()=>{});
  };
  const bi=document.createElement('button');bi.type='button';bi.textContent='ИМПОРТ UI';
  bi.onclick=()=>{
    try{
      const o=JSON.parse(ta.value.trim());
      if(o.fold)localStorage.setItem('deckFold',JSON.stringify(o.fold));
      if(o.ui&&typeof setUiSkin==='function')setUiSkin(o.ui);
      if(o.theme&&typeof setDeckTheme==='function')setDeckTheme(o.theme);
      location.reload();
    }catch(e){bi.textContent='БИТЫЙ JSON';}
  };
  row.append(be,bi);wrap.append(ta,row);box.appendChild(wrap);
})();
(function(){
  const vs=$('voice');
  if(vs&&!vs.dataset.avBound){
    vs.dataset.avBound='1';
    vs.addEventListener('change',()=>{
      const v=(vs.value||'').toLowerCase();
      setDeckAvatar(v.includes('ruslan')?'ruslan':'irina',true);
    });
  }
  const box=document.querySelector('.box[data-slot="6"] .mod-b');
  if(box&&!$('avpick')){
    const wrap=document.createElement('div');
    wrap.id='avpick';wrap.style.marginTop='6px';
    const st=document.createElement('div');
    st.id='avpickst';st.style.cssText='font-size:10px;color:var(--cyan);margin-bottom:4px';
    st.textContent='Аватар (авто с голосом)';
    const row=document.createElement('div');row.className='row';
    const bf=document.createElement('button');bf.type='button';bf.textContent='АВАТАР: IRINA (Ж)';
    bf.onclick=()=>setDeckAvatar('irina',true);
    const bm=document.createElement('button');bm.type='button';bm.textContent='АВАТАР: RUSLAN (М)';
    bm.onclick=()=>setDeckAvatar('ruslan',true);
    row.append(bf,bm);wrap.append(st,row);box.appendChild(wrap);
  }
})();
(function(){
  const tts=$('tts');
  const chatBox=document.querySelector('.box[data-slot="2"] .mod-b')||($('cp')&&$('cp').closest('.mod-b'));
  if(!tts||!chatBox||tts.dataset.movedToChat)return;
  tts.dataset.movedToChat='1';
  const node=tts.closest('label')||tts.parentElement;
  if(!node)return;
  node.style.cssText='display:inline-flex;align-items:center;gap:6px;margin:4px 0;font-size:12px;color:var(--text)';
  const voice=$('voice');
  if(voice&&chatBox.contains(voice)){
    voice.insertAdjacentElement('afterend',node);
  }else{
    chatBox.insertBefore(node,chatBox.firstChild);
  }
})();
(function(){
  const tts=$('tts'),voice=$('voice');
  if(!tts||!voice)return;
  const lbl=tts.closest('label')||tts.parentElement;
  if(!lbl)return;
  lbl.classList.add('tts-pill');
  lbl.style.cssText='';
  let row=voice.parentElement;
  if(!row||!row.classList.contains('tts-row')){
    row=document.createElement('div');
    row.className='tts-row';
    voice.parentNode.insertBefore(row,voice);
  }
  row.append(voice,lbl);
})();
(function(){
  const av=$('av');if(!av)return;
  const btn=av.querySelector('button.tri-voice');
  if(!btn||av.querySelector('.av-side'))return;
  const stEl=Array.from(av.querySelectorAll('span,div')).find(el=>{
    if(el.children.length>0||btn.contains(el))return false;
    const t=(el.textContent||'').trim();
    return /^(готов|говорит|нет tts|нажмите)/i.test(t);
  });
  const side=document.createElement('div');
  side.className='av-side';
  if(stEl){
    stEl.classList.add('av-status');
    side.appendChild(stEl);
  }
  side.appendChild(btn);
  av.appendChild(side);
})();
(function(){
  if(!$('dlgbox')){
    const box=document.createElement('div');
    box.id='dlgbox';
    box.innerHTML=
      '<div class="dlg-rail">AT // 04_32</div>'+
      '<div class="dlg-main">'+
        '<div class="dlg-top"><span id="dlgtag">Ø4 · IDLE</span><span id="dlgpct">00%</span></div>'+
        '<div class="dlg-bar"><div class="dlg-fill" id="dlgfill"></div></div>'+
        '<div class="dlg-txt" id="dlgtxt">КАНАЛ ГОТОВ...</div>'+
        '<div class="dlg-dots"></div>'+
      '</div>'+
      '<div class="dlg-foot">K28</div>';
    const av=$('av');
    if(av&&av.parentNode){av.insertAdjacentElement('afterend',box);}
    else{document.body.prepend(box);}
  }
  const box=$('dlgbox');
  let streamTimer=null,lastOut='',lastCp='';

  function setLoad(tag,txt,pct,isStream){
    const tg=$('dlgtag'),tx=$('dlgtxt'),fl=$('dlgfill'),pc=$('dlgpct');
    const p=Math.max(4,Math.min(100,Math.round(pct||0)));
    if(tg)tg.textContent='Ø4 · '+tag;
    if(tx)tx.textContent=txt||'';
    if(fl)fl.style.width=p+'%';
    if(pc)pc.textContent=String(p).padStart(2,'0')+'%';
    box.classList.toggle('streaming',!!isStream);
    if(tx)tx.scrollTop=tx.scrollHeight;
  }
  function streamText(tag,full){
    if(streamTimer){clearInterval(streamTimer);streamTimer=null;}
    const clean=(full||'').trim();
    if(!clean)return;
    let i=0;
    const step=Math.max(1,Math.ceil(clean.length/42));
    streamTimer=setInterval(()=>{
      i=Math.min(clean.length,i+step);
      setLoad(i<clean.length?'LOADING // '+tag:tag,clean.slice(0,i),(i/clean.length)*100,true);
      if(i>=clean.length){clearInterval(streamTimer);streamTimer=null;}
    },26);
  }
  function syncInput(v,tag){
    const val=v||'';
    if(val===lastCp&&tag!=='FORCE')return;
    lastCp=val;
    const pct=Math.min(98,10+val.length*2.2);
    setLoad(val.trim()?(tag||'INPUT // STREAM'):'IDLE',val||'КАНАЛ ГОТОВ...',val.trim()?pct:8,!!val.trim());
  }

  const cp=$('cp');
  if(cp){
    cp.addEventListener('input',()=>syncInput(cp.value,'INPUT // STREAM'));
    cp.addEventListener('keyup',()=>syncInput(cp.value,'INPUT // STREAM'));
    const desc=Object.getOwnPropertyDescriptor(HTMLTextAreaElement.prototype,'value');
    if(desc&&desc.set&&!cp.dataset.dlgHook){
      cp.dataset.dlgHook='1';
      Object.defineProperty(cp,'value',{
        configurable:true,
        get(){return desc.get.call(this);},
        set(v){
          desc.set.call(this,v);
          syncInput(String(v??''),'VOICE // RX');
        }
      });
    }
  }

  const co=$('co');
  if(co){
    const obs=new MutationObserver(()=>{
      const t=(co.textContent||'').trim();
      if(t&&t!==lastOut){lastOut=t;streamText('RX // REPLY',t);}
    });
    obs.observe(co,{childList:true,characterData:true,subtree:true});
  }

  function clickSend(){
    const c=$('cp');
    if(!c||!c.value.trim())return false;
    streamText('TX // SEND',c.value.trim());
    const chat=c.closest('.box')||document;
    const sendBtn=Array.from(chat.querySelectorAll('button')).find(b=>/ОТПРАВИТЬ/i.test(b.textContent||''));
    if(sendBtn){sendBtn.click();return true;}
    return false;
  }

  const vbtn=document.querySelector('button.tri-voice');
  if(vbtn&&!vbtn.dataset.dlgVoice){
    vbtn.dataset.dlgVoice='1';
    let voiceTimer=null;
    const startWatch=()=>{
      const base=($('cp')?$('cp').value:'').trim();
      setLoad('VOICE // RX','СЛУШАЮ...',35,true);
      if(voiceTimer)clearInterval(voiceTimer);
      let ticks=0;
      voiceTimer=setInterval(()=>{
        ticks++;
        const cur=($('cp')?$('cp').value:'').trim();
        if(cur&&cur!==base){
          clearInterval(voiceTimer);voiceTimer=null;
          clickSend();
        }else if(ticks>=80){
          clearInterval(voiceTimer);voiceTimer=null;
        }
      },120);
    };
    vbtn.addEventListener('pointerup',startWatch);
    vbtn.addEventListener('click',startWatch);
  }
})();
(function(){
  const DEF_F=['АВАТАРЫ','ИЗ ЧАТА','РЕФЫ'];
  const GLYPH='<svg viewBox="0 0 40 26" aria-hidden="true">'
    +'<path d="M4 11 H12 L18 5 H34" fill="none" stroke="currentColor" stroke-width="3.6" stroke-linecap="square" stroke-linejoin="miter"/>'
    +'<path d="M4 19 H22 L30 11" fill="none" stroke="currentColor" stroke-width="3.6" stroke-linecap="square" stroke-linejoin="miter"/>'
    +'<path d="M22 17 L30 23" fill="none" stroke="currentColor" stroke-width="3.6" stroke-linecap="square"/>'
    +'</svg>';
  let curF='ALL';
  function getFolders(){
    try{
      const a=JSON.parse(localStorage.getItem('deckImgFolders')||'null');
      if(Array.isArray(a)&&a.length)return a;
    }catch(e){}
    return DEF_F.slice();
  }
  function saveFolders(a){try{localStorage.setItem('deckImgFolders',JSON.stringify(a));}catch(e){}}
  function getMap(){
    try{return JSON.parse(localStorage.getItem('deckImgMap')||'{}')||{};}catch(e){return {};}
  }
  function saveMap(m){try{localStorage.setItem('deckImgMap',JSON.stringify(m));}catch(e){}}
  function autoFolder(nm,mp){
    if(mp[nm])return mp[nm];
    const lo=nm.toLowerCase();
    if(lo.startsWith('avatar'))return 'АВАТАРЫ';
    if(lo.startsWith('chat_'))return 'ИЗ ЧАТА';
    if(lo.startsWith('ref_'))return 'РЕФЫ';
    return '';
  }
  function cardFile(el){
    const im=el.querySelector('img');
    if(!im)return '';
    const src=im.getAttribute('src')||'';
    const m=src.match(/\/files\/([^?#]+)/);
    return m?decodeURIComponent(m[1]):'';
  }
  function syncGallery(){
    const gal=$('gal');
    if(!gal)return;
    let bar=$('gfolders');
    if(!bar){
      bar=document.createElement('div');
      bar.id='gfolders';
      gal.parentNode.insertBefore(bar,gal);
    }
    const folders=getFolders();
    const mp=getMap();
    const cards=Array.from(gal.children).filter(el=>cardFile(el));
    const counts={ALL:cards.length};
    folders.forEach(f=>{counts[f]=0;});
    cards.forEach(el=>{
      const fn=cardFile(el);
      const fld=autoFolder(fn,mp);
      if(fld&&counts[fld]!==undefined)counts[fld]++;
      el.style.display=(curF==='ALL'||fld===curF)?'':'none';
      let sel=el.querySelector('select.gmov');
      if(!sel){
        sel=document.createElement('select');
        sel.className='gmov';
        sel.onchange=()=>{
          const m2=getMap();
          if(sel.value)m2[fn]=sel.value;else delete m2[fn];
          saveMap(m2);
          syncGallery();
        };
        el.appendChild(sel);
      }
      const sig=folders.join('|');
      if(sel.dataset.sig!==sig){
        sel.dataset.sig=sig;
        sel.innerHTML='<option value="">БЕЗ ПАПКИ</option>'
          +folders.map(f=>`<option value="${f}">${f}</option>`).join('');
      }
      if(sel.value!==fld)sel.value=fld;
    });
    const list=['ALL'].concat(folders);
    bar.innerHTML='';
    list.forEach((f,i)=>{
      const tile=document.createElement('div');
      tile.className='gfold'+(curF===f?' active':'');
      const title=f==='ALL'?'ВСЕ':f;
      const cnt=counts[f]||0;
      tile.innerHTML='<div class="gfold-plate">'+GLYPH+'</div>'
        +'<div class="gfold-nm"></div>'
        +'<div class="gfold-cnt">'+String(180+i)+' · '+cnt+'</div>';
      tile.querySelector('.gfold-nm').textContent=title;
      tile.onclick=()=>{curF=f;syncGallery();};
      bar.appendChild(tile);
    });
    const add=document.createElement('div');
    add.className='gfold gfold-add';
    add.innerHTML='<div>+ ПАПКА</div><div class="gfold-cnt">NEW</div>';
    add.onclick=()=>{
      const nm=(prompt('Название папки:')||'').trim().toUpperCase().slice(0,18);
      if(!nm||nm==='ВСЕ'||nm==='ALL')return;
      const arr=getFolders();
      if(!arr.includes(nm)){arr.push(nm);saveFolders(arr);}
      curF=nm;
      syncGallery();
    };
    bar.appendChild(add);
  }
  const gal=$('gal');
  if(gal){
    const obs=new MutationObserver(()=>syncGallery());
    obs.observe(gal,{childList:true});
    syncGallery();
  }
})();
(function(){
  const anchor=$('gfolders')||$('gal');
  if(!anchor||$('galToggle'))return;
  const btn=document.createElement('button');
  btn.type='button';
  btn.id='galToggle';
  const lbl=document.createElement('span');
  const ind=document.createElement('span');
  btn.append(lbl,ind);
  const apply=h=>{
    document.body.classList.toggle('gal-hidden',h);
    lbl.textContent=h?'ПОКАЗАТЬ КАРТИНКИ':'СКРЫТЬ КАРТИНКИ';
    ind.textContent=h?'[ + ]':'[ - ]';
  };
  let hidden=false;
  try{hidden=localStorage.getItem('deckGalHide')==='1';}catch(e){}
  apply(hidden);
  btn.onclick=()=>{
    hidden=!document.body.classList.contains('gal-hidden');
    apply(hidden);
    try{localStorage.setItem('deckGalHide',hidden?'1':'0');}catch(e){}
  };
  anchor.parentNode.insertBefore(btn,anchor);
})();
(function(){
  const av=$('av');
  if(!av||$('aveq'))return;
  const eq=document.createElement('div');
  eq.id='aveq';
  eq.setAttribute('aria-hidden','true');
  eq.innerHTML=
    '<svg viewBox="0 0 88 58">'+
      '<polygon class="eq-top" data-c="0" points="4,9 26,9 20,22 10,22" stroke="currentColor" stroke-width="2" stroke-linejoin="round"/>'+
      '<polygon class="eq-top" data-c="1" points="29,12 39,12 45,25 23,25" stroke="currentColor" stroke-width="2" stroke-linejoin="round"/>'+
      '<polygon class="eq-top" data-c="2" points="43,9 65,9 59,22 49,22" stroke="currentColor" stroke-width="2" stroke-linejoin="round"/>'+
      '<polygon class="eq-top" data-c="3" points="68,12 78,12 84,25 62,25" stroke="currentColor" stroke-width="2" stroke-linejoin="round"/>'+
      '<polygon class="eq-bot" data-c="0" points="4,34 26,34 20,47 10,47" stroke-linejoin="round"/>'+
      '<polygon class="eq-bot" data-c="1" points="29,37 39,37 45,50 23,50" stroke-linejoin="round"/>'+
      '<polygon class="eq-bot" data-c="2" points="43,34 65,34 59,47 49,47" stroke-linejoin="round"/>'+
      '<polygon class="eq-bot" data-c="3" points="68,37 78,37 84,50 62,50" stroke-linejoin="round"/>'+
    '</svg>';
  const side=av.querySelector('.av-side')||av.querySelector('button.tri-voice');
  if(side)av.insertBefore(eq,side);
  else av.appendChild(eq);

  const tops=Array.from(eq.querySelectorAll('.eq-top'));
  const bots=Array.from(eq.querySelectorAll('.eq-bot'));
  let activeUntil=0,phase=0;

  const co=$('co');
  if(co){
    new MutationObserver(()=>{activeUntil=Date.now()+2600;}).observe(co,{childList:true,characterData:true,subtree:true});
  }
  const dlg=$('dlgbox');
  if(dlg){
    new MutationObserver(()=>{
      if(dlg.classList.contains('streaming'))activeUntil=Date.now()+1800;
    }).observe(dlg,{attributes:true,attributeFilter:['class']});
  }

  setInterval(()=>{
    const dlgEl=$('dlgbox');
    const speaking=av.classList.contains('speak')
      ||!!(dlgEl&&dlgEl.classList.contains('streaming'))
      ||Date.now()<activeUntil;
    eq.classList.toggle('active',speaking);
    if(!speaking){
      tops.forEach(el=>{el.style.opacity='0.32';el.style.transform='scaleY(1)';});
      bots.forEach(el=>{el.style.opacity='0.28';el.style.transform='scaleY(1)';});
      return;
    }
    phase+=0.75;
    for(let c=0;c<4;c++){
      const w1=0.5+0.5*Math.sin(phase+c*1.35);
      const w2=0.5+0.5*Math.cos(phase*1.15+c*1.1);
      if(tops[c]){
        tops[c].style.opacity=(0.35+w1*0.65).toFixed(2);
        tops[c].style.transform=`scaleY(${(0.76+w1*0.34).toFixed(2)})`;
      }
      if(bots[c]){
        bots[c].style.opacity=(0.28+w2*0.72).toFixed(2);
        bots[c].style.transform=`scaleY(${(0.76+w2*0.34).toFixed(2)})`;
      }
    }
  },95);
})();

(function(){function mountBatch(){
  if($('batchSdBtn'))return;
  const dp=$('dp');if(!dp)return;
  const bt=document.createElement('button');bt.id='batchSdBtn';bt.type='button';bt.textContent='БАТЧ ПО СТРОКАМ';
  bt.style.cssText='width:auto;margin:4px 0 4px 6px;padding:3px 7px;font-size:9px;border:1px solid var(--amber);color:var(--amber)';
  const st=document.createElement('span');st.style.cssText='margin-left:6px;font-size:9px;color:var(--cyan)';
  bt.onclick=async()=>{
    const ls=(dp.value||'').split(/\r?\n/).map(x=>x.trim()).filter(Boolean);
    if(!ls.length)return;
    bt.disabled=true;
    for(let i=0;i<ls.length;i++){
      st.textContent=`${i+1}/${ls.length}`;
      await fetch('/api/chat',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({prompt:'/draw '+ls[i],profile:'general'})});
    }
    st.textContent=`В очереди: ${ls.length}`;bt.disabled=false;
  };
  const anchor=$('taesdToggleLbl')||dp;
  anchor.after(st);anchor.after(bt);
}document.readyState==='loading'?document.addEventListener('DOMContentLoaded',mountBatch):mountBatch();})();

(function(){function mountCoBtns(){
  if($('coCopyBtn'))return;
  const co=$('co');if(!co)return;
  const rw=document.createElement('div');rw.style.cssText='display:flex;gap:6px;margin:4px 0';
  const cp=document.createElement('button');cp.id='coCopyBtn';cp.type='button';cp.textContent='КОПИРОВАТЬ';
  cp.style.cssText='width:auto;padding:3px 8px;font-size:9px;border:1px solid var(--cyan);color:var(--cyan)';
  cp.onclick=async()=>{const t=(co.textContent||'').trim();if(!t)return;try{await navigator.clipboard.writeText(t);}catch(e){const ta=document.createElement('textarea');ta.value=t;document.body.appendChild(ta);ta.select();document.execCommand('copy');ta.remove();}cp.textContent='СКОПИРОВАНО';setTimeout(()=>cp.textContent='КОПИРОВАТЬ',1200);};
  const sp=document.createElement('button');sp.id='coSpeakBtn';sp.type='button';sp.textContent='ОЗВУЧИТЬ';
  sp.style.cssText='width:auto;padding:3px 8px;font-size:9px;border:1px solid var(--amber);color:var(--amber)';
  sp.onclick=()=>{const t=(co.textContent||'').trim();if(t&&typeof speak==='function')speak(t);};
  rw.appendChild(cp);rw.appendChild(sp);co.after(rw);
}document.readyState==='loading'?document.addEventListener('DOMContentLoaded',mountCoBtns):mountCoBtns();})();
(function(){
  function fixExact(){
    const hdr=document.querySelector('body>h1, body>.hdr, body>header')||Array.from(document.body.children).find(el=>!el.id&&!el.classList.contains('box')&&/AI-DECK/i.test(el.textContent||''));
    const nb=document.getElementById('deckNavBar');
    const qb=document.getElementById('qbar');
    const av=document.getElementById('av');
    const dl=document.getElementById('dlgbox');
    if(hdr)hdr.style.setProperty('order','-20','important');
    if(nb)nb.style.setProperty('order','-10','important');
    if(qb)qb.style.setProperty('order','1','important');
    if(av)av.style.setProperty('order','2','important');
    if(dl)dl.style.setProperty('order','4','important');
    const rm=document.getElementById('navRamBadge');
    if(hdr&&rm){
      hdr.style.position='relative';
      rm.style.cssText='position:absolute;top:50%;right:10px;transform:translateY(-50%);padding:2px 5px;font-size:9px;background:var(--well);border:1px solid var(--muted);color:var(--cyan);white-space:nowrap;pointer-events:none;z-index:20';
      hdr.appendChild(rm);
    }
  }
  fixExact();setTimeout(fixExact,150);setTimeout(fixExact,600);
})();
/* STEP2_TOP */
(function(){
  let st = document.getElementById("step2TopCss");
  if (!st) {
    st = document.createElement("style");
    st.id = "step2TopCss";
    document.head.appendChild(st);
  }
  st.textContent = "body{display:flex!important;flex-direction:column!important}body::before{order:-100!important}body>#deckNavBar{order:-90!important}body>#qbar{order:-80!important}body>#av{order:-70!important}body>#dlgbox{order:-60!important}body>.box[data-slot='1']{order:10!important}body>.box[data-slot='2']{order:20!important}body>.box[data-slot='3']{order:30!important}body>.box[data-slot='4']{order:40!important}body>.box[data-slot='5']{order:50!important}body>.box[data-slot='6']{order:60!important}body>#hubTabBox{order:65!important}body>#webDeckBox{order:70!important}body>#termuxBox{order:75!important}";
  function hoist(){
    const orderMap = [
      ["deckNavBar", "-90"],
      ["qbar", "-80"],
      ["av", "-70"],
      ["dlgbox", "-60"],
    ];
    for (const [id, ord] of orderMap) {
      const el = document.getElementById(id);
      if (!el) continue;
      if (el.parentElement !== document.body) document.body.appendChild(el);
      el.style.setProperty("order", ord, "important");
    }
  }
  hoist();
  setTimeout(hoist, 150);
  setTimeout(hoist, 600);
})();
/* /STEP2_TOP */
/* STEP3_STOP */
(function(){
  function mountStop(){
    const eq = document.getElementById("aveq");
    if (!eq) return;
    eq.style.flexDirection = "column";
    eq.style.alignItems = "center";
    eq.style.height = "auto";
    eq.style.marginTop = "-28px";
    eq.style.gap = "3px";
    let bt = document.getElementById("ttsStopBtn");
    if (!bt) {
      bt = document.createElement("button");
      bt.id = "ttsStopBtn";
      bt.type = "button";
      bt.textContent = "СТОП";
      bt.onclick = () => {
        try { if (typeof curAudio !== "undefined" && curAudio) { curAudio.pause(); curAudio.currentTime = 0; curAudio = null; } } catch (e) {}
        try { if (window.speechSynthesis) window.speechSynthesis.cancel(); } catch (e) {}
        eq.classList.remove("active");
        if (typeof setAv === "function") setAv("", "Готов");
      };
      eq.appendChild(bt);
    }
    bt.style.cssText = "box-sizing:border-box;width:92%;margin:0 auto;padding:2px 4px;font-size:9px;line-height:1.2;border:1px solid #e05a47;color:#f87171;background:var(--well);cursor:pointer";
  }
  mountStop();
  setTimeout(mountStop, 150);
  setTimeout(mountStop, 600);
})();
/* /STEP3_STOP */
