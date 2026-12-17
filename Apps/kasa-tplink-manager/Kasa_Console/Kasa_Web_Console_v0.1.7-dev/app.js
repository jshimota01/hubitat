'use strict';
const $ = id => document.getElementById(id);
const API_BASE_URL = 'http://mykasa:4180';
let model = null; let stream = null; let activePage = 'overview'; let discoveryStartedAt = null; let workflowBusy = false; let parentStageCompleted = false;
const pageNames = {overview:'Overview',discovery:'Discovery',inventory:'Device Inventory',installation:'Installation',diagnostics:'Monitoring & Diagnostics',settings:'Settings'};
async function api(url, options={}) {
  const response = await fetch(`${API_BASE_URL}${url}`, { credentials:'include', headers:{'Content-Type':'application/json', ...(options.headers||{})}, ...options });
  const data = await response.json().catch(()=>({}));
  if (response.status === 401) { showLogin(); throw new Error(data.error || 'Authentication required'); }
  if (!response.ok) throw new Error(data.error || `HTTP ${response.status}`);
  return data;
}
function showLogin(){ $('loginView').classList.remove('hidden'); $('appView').classList.add('hidden'); if(stream){stream.close();stream=null;} }
function showApp(){ $('loginView').classList.add('hidden'); $('appView').classList.remove('hidden'); connectStream(); }
$('loginForm').addEventListener('submit', async e=>{e.preventDefault();$('loginError').textContent='';try{await api('/api/session/login',{method:'POST',body:JSON.stringify({token:$('accessToken').value})});$('accessToken').value='';showApp();await refresh();}catch(err){$('loginError').textContent=err.message;}});
$('logoutButton').addEventListener('click',async()=>{try{await api('/api/session/logout',{method:'POST'});}catch{}showLogin();});
function navigate(page){activePage=page;document.querySelectorAll('.page').forEach(x=>x.classList.toggle('active',x.id===`page-${page}`));document.querySelectorAll('.nav-item[data-page]').forEach(x=>x.classList.toggle('active',x.dataset.page===page));$('pageTitle').textContent=pageNames[page];$('crumb').textContent=`MANAGEMENT / ${pageNames[page].toUpperCase()}`;if(page==='settings')fillSettings();if(page==='inventory')renderInventory();if(page==='installation')renderInstallation();if(page==='diagnostics')renderEvents();}
document.querySelectorAll('[data-page]').forEach(b=>b.addEventListener('click',()=>navigate(b.dataset.page)));
document.querySelectorAll('[data-go]').forEach(b=>b.addEventListener('click',()=>navigate(b.dataset.go)));
function connectStream(){if(stream)stream.close();stream=new EventSource(`${API_BASE_URL}/api/stream`, { withCredentials:true });stream.onmessage=e=>{try{const msg=JSON.parse(e.data);if(msg.type==='snapshot'){model=msg.snapshot;render();}else if(msg.type==='progress'){if(model)model.discovery=msg.discovery;renderDiscovery();}else if(msg.type==='event'){if(model){model.events=[...(model.events||[]),msg.event].slice(-60);renderEvents();}}}catch(err){console.error(err);}};stream.onerror=()=>{};}
async function refresh(){model=await api('/api/snapshot');render();}
function setText(id,value){$(id).textContent=value==null?'—':String(value);}
function badge(el,status){el.className='status '+(status==='COMPLETE'||status==='Online'?'good':status==='RUNNING'?'warn':status==='ERROR'?'bad':'neutral');el.textContent=status==='IDLE'?'Not started':status;}
function render(){if(!model)return;$('sidebarVersion').textContent=`v0.1.7-dev`; const activeInventory=(model.hubitatConfig||{}).configured?(model.hubitatInventory||[]):(model.inventory||[]);setText('metricDiscovered',activeInventory.length);setText('metricKlap',activeInventory.filter(x=>(x.protocol||'').toLowerCase()==='klap').length);setText('metricHubitat',model.hubitat.status==='CONNECTED'?(model.hubitat.relatedDevices??'—'):'—');setText('metricReady','—');setText('hubitatMetricNote',model.hubitat.status==='CONNECTED'?'Reconciled by Hubitat Parent':'Parent API not connected');setText('hubitatConnectionText',model.hubitat.message||'');badge($('hubitatConnectionBadge'),model.hubitat.status==='CONNECTED'?'Online':'Pending');renderDiscovery();renderRecent();renderInventory();renderExpected();renderInstallation();renderEvents();setText('expectedCount',`${model.expectedInventory.length} reference devices`);}
function renderDiscovery(){
  if(!model)return;
  const parent=model.hubitat||{};
  const d=model.discovery||{};
  const parentConfigured=!!(model.hubitatConfig||{}).configured;
  badge($('discoveryBadge'),d.status||'IDLE');
  badge($('discoveryBadge2'),d.status||'IDLE');
  setText('discoveryPhase',d.phase||'Waiting for network discovery');
  setText('discoveryProgress',d.progress||'Use Discover Devices to begin.');
  setText('discoveryRange',`${model.config.lanSubnet}.${model.config.lowIp} – ${model.config.lanSubnet}.${model.config.highIp}`);
  setText('progressPhase',d.progress||d.phase||'Ready');
  const s=d.summary||{};
  setText('scanReachable',s.reachable??'—');
  setText('scanUnreachable',s.unanswered??s.unreachable??'—');
  setText('scanIdentified',s.identified??model.inventory.length);
  setText('scanUnidentified',s.respondingUnidentified??s.withoutIdentity??'—');
  const pct=d.status==='COMPLETE'?100:(d.status==='RUNNING'||d.status==='SCANNING'?2:0);
  $('progressBar').style.width=`${pct}%`; $('progressBar2').style.width=`${pct}%`;
  setText('progressPercent',`${Math.round(pct)}%`);
  setText('discoveryTime',d.completedAt?`Completed ${new Date(d.completedAt).toLocaleString()}`:d.startedAt?`Started ${new Date(d.startedAt).toLocaleTimeString()}`:'No completed scan');
  $('discoverButton').disabled=!!model.scanRunning||workflowBusy;
  $('discoverButton').textContent='⌕ Discover Devices';
  $('discoveryMessage').textContent=d.error?`Discovery error: ${d.error}`:d.status==='COMPLETE'?`Network discovery complete: ${s.reachable||0} reachable, ${s.identified||0} identified. Next, run Hubitat discovery and authentication.`:'Step 1 — scan the configured LAN range. This records responding devices and KLAP identities; it does not authenticate or change devices.';
  const unanswered=d.unansweredIps||[]; const unidentified=d.respondingUnidentifiedIps||[];
  const obs=[...unanswered.map(ip=>({ip,label:'Unanswered IP',kind:'neutral'})),...unidentified.map(ip=>({ip,label:'Responding — not identified as Kasa',kind:'warn'}))];
  $('ipObservations').innerHTML=obs.length?obs.map(x=>`<div class="event-row"><span class="event-message">${esc(x.ip)} <span class="status ${x.kind}">${esc(x.label)}</span></span></div>`).join(''):'<div class="empty-state">No unanswered or unidentified responding IPs recorded for the latest scan.</div>';
  const parentConnected=parent.status==='CONNECTED';
  const parentDiscoveryComplete=parent.parentDiscoveryStatus==='COMPLETE';
  const authStates=(model.hubitatInventory||[]).map(x=>String(x.authenticationStatus||'').toUpperCase());
  const authDone=authStates.length===0||authStates.every(x=>['AUTHENTICATED','FAILED','NOT CONFIGURED','SKIPPED','UNSUPPORTED','ERROR'].includes(x));
  $('runParentAuthButton').disabled=!parentConnected||d.status!=='COMPLETE'||workflowBusy;
  $('runOwnershipButton').disabled=!parentConnected||!parentStageCompleted||!parentDiscoveryComplete||!authDone||workflowBusy;
  if(!parentConfigured) $('parentStageMessage').textContent='Connect the Hubitat Parent in Settings before running steps 2 and 3.';
  else if(d.status!=='COMPLETE') $('parentStageMessage').textContent='Complete Step 1 (Discover Devices) before running Hubitat discovery and authentication.';
  else if(!parentStageCompleted) $('parentStageMessage').textContent='Step 2 is ready. The Parent will discover devices and run sequential KLAP authentication when credentials are configured.';
  else if(!parentDiscoveryComplete||!authDone) $('parentStageMessage').textContent='Waiting for current Parent discovery and per-device authentication results before enabling ownership reconciliation.';
  else $('parentStageMessage').textContent=`Hubitat discovery/authentication complete (${authStates.filter(x=>x==='AUTHENTICATED').length} authenticated). Step 3 is ready.`;
  renderDiscoveryEvents();
}
async function waitForLocalDiscovery(){
  const deadline=Date.now()+8*60*1000;
  while(Date.now()<deadline){ await new Promise(r=>setTimeout(r,5000)); await refresh(); if(model.discovery?.status==='COMPLETE')return; if(model.discovery?.status==='ERROR')throw new Error(model.discovery.error||'Network discovery failed'); }
  throw new Error('Timed out waiting for network discovery. Check the Discovery status and NAS API events.');
}
async function refreshParent(){
  const result=await api('/api/hubitat/refresh');
  if(result.hubitat)model.hubitat=result.hubitat;
  if(Array.isArray(result.inventory?.devices))model.hubitatInventory=result.inventory.devices;
  render(); return result;
}
async function waitForParentDiscovery(){
  const deadline=Date.now()+10*60*1000;
  while(Date.now()<deadline){
    await new Promise(r=>setTimeout(r,10000));
    await refreshParent();
    const status=model.hubitat?.parentDiscoveryStatus;
    const auth=(model.hubitatInventory||[]).map(x=>String(x.authenticationStatus||'').toUpperCase());
    const authDone=auth.length>0&&auth.every(x=>['AUTHENTICATED','FAILED','NOT CONFIGURED','SKIPPED','UNSUPPORTED','ERROR'].includes(x));
    if(status==='ERROR')throw new Error('Hubitat Parent discovery reported ERROR. Check Hubitat logs.');
    if(status==='COMPLETE'&&authDone){parentStageCompleted=true;renderDiscovery();return;}
  }
  throw new Error('Timed out waiting for Hubitat discovery/authentication. Parent status and inventory have been refreshed; review per-device authentication status.');
}
async function waitForReconciliation(){
  const deadline=Date.now()+3*60*1000;
  while(Date.now()<deadline){
    await new Promise(r=>setTimeout(r,10000));
    const result=await refreshParent();
    const status=result.inventory?.reconciliationStatus||model.hubitat?.parentReconciliationStatus;
    if(status==='COMPLETE')return;
    if(status==='ERROR')throw new Error('Hubitat ownership reconciliation reported ERROR.');
  }
  throw new Error('Timed out waiting for Hubitat ownership reconciliation. Refresh Parent status and inspect Hubitat logs.');
}
$('discoverButton').addEventListener('click',async()=>{
  if(!confirm('Start the initial NAS network discovery scan?'))return;
  workflowBusy=true; renderDiscovery(); $('discoveryMessage').textContent='Step 1 running — scanning the configured LAN range…';
  try{await api('/api/discovery/start',{method:'POST',body:'{}'});await waitForLocalDiscovery();$('discoveryMessage').textContent='Step 1 complete. Network discovery results are ready for Hubitat discovery and authentication.';}
  catch(err){$('discoveryMessage').textContent=err.message;}
  finally{workflowBusy=false;await refresh().catch(()=>{});}
});
function esc(s){return String(s??'').replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));}
function renderRecent(){const items=(model.inventory||[]).slice(0,5);$('recentDevices').innerHTML=items.length?`<div class="table-scroll"><table><thead><tr><th>Device</th><th>IP</th><th>Model</th><th>Protocol</th><th>Management</th></tr></thead><tbody>${items.map(x=>`<tr><td><span class="device-name">${esc(x.expectedName||x.alias||x.model)}</span><span class="subtext">${esc(x.mac)}</span></td><td>${esc(x.ip)}</td><td>${esc(x.model)}</td><td>${esc((x.protocol||'').toUpperCase())}</td><td><span class="status neutral">${esc(x.discoveryPresence==='NOT_SEEN_THIS_SCAN'?'Not seen this scan':'Not reconciled')}</span></td></tr>`).join('')}</tbody></table></div>`:'<div class="empty-state">No devices discovered yet.</div>';}
function renderInventory(){if(!model)return;const q=($('inventorySearch')?.value||'').toLowerCase();const f=$('inventoryFilter')?.value||'all';let sourceInventory=(model.hubitatConfig||{}).configured?(model.hubitatInventory||[]):(model.inventory||[]);let rows=sourceInventory.map(x=>({...x,alias:x.name||x.alias,ip:x.ip||'',protocol:x.protocol||'unknown',mac:x.mac||x.dni||''})).filter(x=>{const text=[x.expectedName,x.alias,x.ip,x.model,x.mac].join(' ').toLowerCase();if(q&&!text.includes(q))return false;if(f==='klap'&&(x.protocol||'').toLowerCase()!=='klap')return false;if(f==='unreconciled'&&x.hubitatStatus==='RECONCILED')return false;if(f==='expected'&&!x.expectedName)return false;return true;});setText('inventoryCount',`${rows.length} devices`);$('inventoryRows').innerHTML=rows.length?rows.map(x=>`<tr><td><span class="device-name">${esc(x.expectedName||x.alias||'Unassigned device')}</span><span class="subtext">${esc(x.alias||'')}</span></td><td>${esc(x.ip)}</td><td>${esc(x.model)}</td><td>${esc(x.mac)}</td><td><span class="status neutral">${esc((x.protocol||'unknown').toUpperCase())}</span></td><td><span class="status ${String(x.authenticationStatus||'NOT TESTED').toUpperCase()==='AUTHENTICATED'?'good':String(x.authenticationStatus||'').toUpperCase()==='FAILED'?'warn':'neutral'}">${esc((x.authenticationStatus||'NOT TESTED').replaceAll('_',' '))}</span></td><td><span class="status ${x.existingOwner||x.existingName?'good':'neutral'}">${esc(x.existingOwner||x.existingName||(x.hubitatStatus||'NOT RECONCILED').replaceAll('_',' '))}</span></td><td><span class="status ${String(x.authenticationStatus||'').toUpperCase()==='AUTHENTICATED'&&(x.existingOwner||x.existingName)?'good':'warn'}">${esc(x.managementStatus||'Pending')}</span></td></tr>`).join(''):'<tr><td colspan="8" class="empty-state">No matching discovered devices.</td></tr>';}
$('inventorySearch').addEventListener('input',renderInventory);$('inventoryFilter').addEventListener('change',renderInventory);

function installationCandidates(){
  const rows=Array.isArray(model?.hubitatInventory)?model.hubitatInventory:[];
  return rows.filter(x=>String(x.model||'').toUpperCase().startsWith('KS200') && String(x.protocol||'').toUpperCase()==='KLAP' && String(x.authenticationStatus||'').toUpperCase()==='AUTHENTICATED' && String(x.status||'').toUpperCase()==='AVAILABLE' && !x.existingOwner && !x.existingName);
}
function renderInstallation(){
  if(!model||!$('installDevice'))return;
  const ready=!!(model.hubitatConfig||{}).configured && model.hubitat?.status==='CONNECTED' && model.hubitat?.reconciliationStatus==='COMPLETE';
  const candidates=ready?installationCandidates():[];
  const select=$('installDevice'); const prior=select.value;
  select.innerHTML='<option value="">Select an eligible KS200</option>'+candidates.map(x=>`<option value="${esc(x.mac||x.dni)}">${esc(x.name||x.alias||x.model)} · ${esc(x.ip||'IP unknown')} · ${esc(x.mac||x.dni)}</option>`).join('');
  if(candidates.some(x=>(x.mac||x.dni)===prior))select.value=prior;
  badge($('installReadiness'),ready?(candidates.length?`${candidates.length} eligible`:'No eligible KS200 devices'):'Reconciliation required');
  $('installButton').disabled=!ready||!candidates.length||!select.value;
  const history=model.installations||[];
  $('installationHistory').innerHTML=history.length?history.slice().reverse().map(x=>`<div class="event-row"><span class="event-time">${esc(new Date(x.at).toLocaleString())}</span><span class="status ${x.status==='INSTALLED'||x.status==='ALREADY_INSTALLED'?'good':'warn'}">${esc(x.status)}</span><span class="event-message">${esc(x.name||x.dni)} · ${esc(x.model||'KS200')} · ${esc(x.message||'')}</span></div>`).join(''):'<div class="empty-state">No installation requests yet.</div>';
}
$('installDevice')?.addEventListener('change',()=>{const row=installationCandidates().find(x=>(x.mac||x.dni)===$('installDevice').value);$('installLabel').value=row?.name||row?.alias||'';$('installButton').disabled=!row;});
$('refreshInstallButton')?.addEventListener('click',async()=>{try{$('installMessage').textContent='Refreshing Parent inventory and ownership…';await refreshParent();$('installMessage').textContent='Parent inventory refreshed.';}catch(err){$('installMessage').textContent=err.message;}});
$('installButton')?.addEventListener('click',async()=>{
  const dni=$('installDevice').value; if(!dni)return;
  const row=installationCandidates().find(x=>(x.mac||x.dni)===dni); if(!row){$('installMessage').textContent='This device is no longer eligible. Refresh Parent inventory.';return;}
  const label=$('installLabel').value.trim();
  if(!confirm(`Ask the Hubitat Parent to install ${label||row.name||row.alias||'this KS200'} (${dni})? This creates a child device but sends no physical ON/OFF command.`))return;
  $('installButton').disabled=true;$('installMessage').textContent='Sending installation request to NAS API, which will forward it to the Hubitat Parent…';
  try{const result=await api('/api/hubitat/devices/install',{method:'POST',body:JSON.stringify({dni,label})});if(!result.ok)throw new Error(result.message||`Parent rejected installation (${result.status||'unknown status'}).`);$('installMessage').textContent=result.message||'Parent installation request completed.';await refreshParent();await refresh();navigate('installation');}
  catch(err){$('installMessage').textContent=`Installation failed: ${err.message}`;await refreshParent().catch(()=>{});}
  finally{renderInstallation();}
});
function renderExpected(){if(!model)return;const list=model.expectedInventory||[];$('expectedInventory').innerHTML=list.map(x=>`<div class="expected-item"><div><strong>${esc(x.expectedName||'Unnamed')}</strong><span>${esc(x.modelExpected)} · ${esc(x.expectedIp)} · ${esc(x.mac)}</span></div><span class="status neutral">${esc(x.assignmentConfidence||'Unverified')}</span></div>`).join('');}
function eventHtml(e){return `<div class="event-row"><span class="event-time">${new Date(e.at).toLocaleTimeString()}</span><span class="event-level ${esc(e.level)}">${esc(e.level)}</span><span class="event-message">${esc(e.message)}${e.details&&Object.keys(e.details).length?`<span class="subtext">${esc(JSON.stringify(e.details))}</span>`:''}</span></div>`;}
function renderEvents(){if(!model)return;const html=(model.events||[]).slice().reverse().map(eventHtml).join('');$('allEvents').innerHTML=html||'<div class="empty-state">No management events yet.</div>';}
function renderDiscoveryEvents(){if(!model)return;const html=(model.events||[]).filter(e=>/Discovery|ICMP|Kasa device/i.test(e.message)).slice(-10).reverse().map(eventHtml).join('');$('discoveryEvents').innerHTML=html||'<div class="empty-state">No discovery activity yet.</div>';}
$('clearEventView').addEventListener('click',()=>{$('allEvents').innerHTML='<div class="empty-state">View cleared. Persistent event history is unchanged.</div>';});
function fillSettings(){if(!model)return;const hc=model.hubitatConfig||{};$('hubitatBaseUrl').value=hc.baseUrl||'http://192.168.1.36/apps/api/1030';$('hubitatAccessToken').value='';$('hubitatTokenHint').textContent=hc.configured?'Token saved on NAS. Leave blank to keep the existing token.':'No Parent token saved yet.';const c=model.config;$('lanSubnet').value=c.lanSubnet;$('lowIp').value=c.lowIp;$('highIp').value=c.highIp;$('pingTimeout').value=c.pingTimeoutSeconds;$('klapTimeout').value=c.klapTimeoutMs;}
$('settingsForm').addEventListener('submit',async e=>{e.preventDefault();$('settingsMessage').textContent='';try{const config={lanSubnet:$('lanSubnet').value.trim(),lowIp:Number($('lowIp').value),highIp:Number($('highIp').value),pingTimeoutSeconds:Number($('pingTimeout').value),klapTimeoutMs:Number($('klapTimeout').value)};await api('/api/settings/network',{method:'PUT',body:JSON.stringify(config)});await refresh();$('settingsMessage').textContent='Settings saved.';}catch(err){$('settingsMessage').textContent=err.message;}});
setInterval(()=>{const d=new Date();$('clock').textContent=d.toLocaleString([], {weekday:'short',month:'short',day:'numeric',hour:'numeric',minute:'2-digit'});},1000);
(async()=>{try{await refresh();showApp();}catch{showLogin();}})();

const parentForm=$('hubitatForm');
parentForm.addEventListener('submit',async e=>{e.preventDefault();$('hubitatMessage').textContent='';try{const payload={baseUrl:$('hubitatBaseUrl').value.trim(),accessToken:$('hubitatAccessToken').value.trim()};if(!payload.accessToken && !(model.hubitatConfig||{}).configured)throw new Error('Enter the Hubitat Parent access token.');if(!payload.accessToken){$('hubitatMessage').textContent='No new token entered; testing the saved connection.';await api('/api/hubitat/test',{method:'POST',body:'{}'});}else{await api('/api/settings/hubitat',{method:'PUT',body:JSON.stringify(payload)});$('hubitatAccessToken').value='';await api('/api/hubitat/test',{method:'POST',body:'{}'});}await refresh();$('hubitatMessage').textContent='Hubitat Parent connected and inventory retrieved.';}catch(err){$('hubitatMessage').textContent=err.message;}});
$('hubitatRefreshButton').addEventListener('click',async()=>{try{await api('/api/hubitat/test',{method:'POST',body:'{}'});await refresh();$('hubitatMessage').textContent='Parent status and inventory refreshed.';}catch(err){$('hubitatMessage').textContent=err.message;}});
$('hubitatDiscoveryButton').addEventListener('click',async()=>{if(!confirm('Start discovery in the Hubitat Parent app?'))return;try{const r=await api('/api/hubitat/discovery/start',{method:'POST',body:'{}'});$('hubitatMessage').textContent=r.result?.message||'Hubitat discovery request accepted.';await refresh();}catch(err){$('hubitatMessage').textContent=err.message;}});
$('hubitatReconcileButton').addEventListener('click',async()=>{if(!confirm('Request Hubitat inventory reconciliation now?'))return;try{const r=await api('/api/hubitat/reconcile',{method:'POST',body:'{}'});$('hubitatMessage').textContent=r.result?.message||'Hubitat reconciliation requested.';await refresh();}catch(err){$('hubitatMessage').textContent=err.message;}});

$('runParentAuthButton').addEventListener('click',async()=>{
  if(!confirm('Run Hubitat Parent discovery and sequential KLAP authentication?'))return;
  workflowBusy=true;parentStageCompleted=false;renderDiscovery();$('parentStageMessage').textContent='Step 2 running — requesting Parent discovery, then waiting for discovery and device authentication to finish…';
  try{await api('/api/hubitat/discovery/start',{method:'POST',body:'{}'});await waitForParentDiscovery();$('parentStageMessage').textContent='Step 2 complete. Parent discovery and per-device authentication results have been retrieved. Step 3 is ready.';}
  catch(err){$('parentStageMessage').textContent=err.message;}
  finally{workflowBusy=false;await refreshParent().catch(err=>{$('parentStageMessage').textContent+=` Parent refresh failed: ${err.message}`;});renderDiscovery();}
});
$('runOwnershipButton').addEventListener('click',async()=>{
  if(!confirm('Reconcile Hubitat ownership for the discovered Kasa devices? This is a read-only comparison; it does not create or modify devices.'))return;
  workflowBusy=true;renderDiscovery();$('parentStageMessage').textContent='Step 3 running — requesting Hubitat ownership reconciliation…';
  try{await api('/api/hubitat/reconcile',{method:'POST',body:'{}'});await waitForReconciliation();$('parentStageMessage').textContent='Step 3 complete. Hubitat ownership and existing Kasa/Tapo device matches have been refreshed.';}
  catch(err){$('parentStageMessage').textContent=err.message;}
  finally{workflowBusy=false;await refreshParent().catch(err=>{$('parentStageMessage').textContent+=` Parent refresh failed: ${err.message}`;});renderDiscovery();}
});
