'use strict';
const $ = id => document.getElementById(id);
const API_BASE_URL = 'http://mykasa:4180';
let model = null; let stream = null; let activePage = 'overview'; let discoveryStartedAt = null; let workflowBusy = false; let inventorySort = {key:'name', direction:1};
let parentStageMessageOverride = null;
let parentStageCompleted = false;
function setParentStageMessage(message){ parentStageMessageOverride = String(message || ''); setText('parentStageMessage', parentStageMessageOverride); }
const CONSOLE_VERSION = window.KASA_CONSOLE_VERSION;
const pageNames = {overview:'Overview',discovery:'Discovery',installation:'Installation',diagnostics:'Monitoring & Diagnostics',settings:'Settings'};
async function api(url, options={}) {
  const response = await fetch(`${API_BASE_URL}${url}`, { cache:'no-store', credentials:'include', headers:{'Content-Type':'application/json', ...(options.headers||{})}, ...options });
  const data = await response.json().catch(()=>({}));
  if (response.status === 401) { showLogin(); throw new Error(data.error || 'Authentication required'); }
  if (!response.ok) throw new Error(data.error || `HTTP ${response.status}`);
  return data;
}
function showLogin(){ $('loginView').classList.remove('hidden'); $('appView').classList.add('hidden'); if(stream){stream.close();stream=null;} }
function showApp(){ $('loginView').classList.add('hidden'); $('appView').classList.remove('hidden'); connectStream(); }
$('loginForm').addEventListener('submit', async e=>{e.preventDefault();$('loginError').textContent='';try{await api('/api/session/login',{method:'POST',body:JSON.stringify({token:$('accessToken').value})});$('accessToken').value='';showApp();await refresh();}catch(err){$('loginError').textContent=err.message;}});
$('logoutButton').addEventListener('click',async()=>{try{await api('/api/session/logout',{method:'POST'});}catch{}showLogin();});
function navigate(page){activePage=page;document.querySelectorAll('.page').forEach(x=>x.classList.toggle('active',x.id===`page-${page}`));document.querySelectorAll('.nav-item[data-page]').forEach(x=>x.classList.toggle('active',x.dataset.page===page));$('pageTitle').textContent=pageNames[page];$('crumb').textContent=`MANAGEMENT / ${pageNames[page].toUpperCase()}`;if(page==='settings')fillSettings();if(page==='installation')renderInstallation();if(page==='diagnostics')renderEvents();}
document.querySelectorAll('[data-page]').forEach(b=>b.addEventListener('click',()=>navigate(b.dataset.page)));
document.querySelectorAll('[data-go]').forEach(b=>b.addEventListener('click',()=>navigate(b.dataset.go)));
$('statusButton').addEventListener('click',e=>{e.stopPropagation();const open=$('statusPopup').classList.toggle('hidden')===false;$('statusButton').setAttribute('aria-expanded',String(open));});
document.addEventListener('click',e=>{if(!$('statusPopup').contains(e.target)&&e.target!==$('statusButton')){$('statusPopup').classList.add('hidden');$('statusButton').setAttribute('aria-expanded','false');}});

function isOlderDiscoveryUpdate(incoming){
  if(!model||!incoming)return false;
  const current=model.discovery||{};
  const currentStart=Date.parse(current.startedAt||'')||0;
  const incomingStart=Date.parse(incoming.startedAt||'')||0;
  if(currentStart&&incomingStart&&incomingStart<currentStart)return true;
  const currentTerminal=['COMPLETE','ERROR'].includes(String(current.status||'').toUpperCase());
  const incomingTerminal=['COMPLETE','ERROR'].includes(String(incoming.status||'').toUpperCase());
  if(currentStart&&incomingStart===currentStart&&currentTerminal&&!incomingTerminal)return true;
  return false;
}
function applySnapshot(next){
  if(!next)return;
  if(model&&isOlderDiscoveryUpdate(next.discovery)){
    // Keep the newest discovery state when a delayed SSE snapshot arrives after a newer API read.
    next={...next,discovery:model.discovery,scanRunning:model.scanRunning};
  }
  model=next;
  render();
}
function connectStream(){if(stream)stream.close();stream=new EventSource(`${API_BASE_URL}/api/stream`, { withCredentials:true });stream.onopen=()=>{refresh().catch(err=>console.error('Initial stream snapshot refresh failed:',err));};stream.onmessage=e=>{try{const msg=JSON.parse(e.data);if(msg.type==='snapshot'){applySnapshot(msg.snapshot);}else if(msg.type==='progress'){if(model&&model.discovery?.status!=='COMPLETE'&&model.discovery?.status!=='ERROR'&&!isOlderDiscoveryUpdate(msg.discovery)){model.discovery=msg.discovery;renderDiscovery();}}else if(msg.type==='event'){if(model){model.events=[...(model.events||[]),msg.event].slice(-60);renderEvents();}}}catch(err){console.error(err);}};stream.onerror=()=>{};}
async function refresh(){applySnapshot(await api('/api/snapshot'));}
function setText(id,value){const el=$(id);if(el)el.textContent=value==null?'—':String(value);}
function badge(el,status){if(!el)return;el.className='status '+(status==='COMPLETE'||status==='Online'?'good':status==='RUNNING'?'warn':status==='ERROR'?'bad':'neutral');el.textContent=status==='IDLE'?'Not started':status;}
function setDot(id,ok,title){
  const el=$(id); if(!el)return;
  el.className=`status-dot ${ok?'good':'bad'}`;
  el.title=title||'';
}
function updateStatusPopup(){
  if(!model)return;
  const nasOk=true; // A fresh authenticated snapshot is available to render().
  const parentOk=model.hubitat?.status==='CONNECTED';
  const driverOk=String(model.hubitat?.universalDriverStatus||'').toUpperCase()==='PRESENT';
  setDot('nasStatusDot',nasOk,'NAS Console API returned the current snapshot');
  setDot('parentStatusDot',parentOk,parentOk?'Hubitat Parent connected':'Hubitat Parent is not connected');
  setDot('driverStatusDot',driverOk,driverOk?'At least one Kasa-TPLink child driver is installed':'No Kasa-TPLink child driver is currently installed');
  setDot('overallStatusDot',nasOk&&parentOk&&driverOk,'Green only when all three layers report healthy');
}
function protocolDisplay(x){
  const transport=String(x.protocol||'').toUpperCase();
  const deviceType=String(x.deviceType||x.device_type||'').toUpperCase();
  if(transport==='KLAP' && deviceType.startsWith('IOT.')) return 'KLAP + IoT';
  if(transport==='KLAP' && deviceType.startsWith('SMART.')) return 'KLAP + Smart';
  return transport||'Unknown';
}
function render(){
  if(!model)return;
  $('sidebarVersion').textContent=`v${CONSOLE_VERSION}`;
  if($('footerVersion'))$('footerVersion').textContent=`v${CONSOLE_VERSION}`;
  updateStatusPopup();
  const networkRows=Array.isArray(model.inventory)?model.inventory:[];
  const parentRows=Array.isArray(model.hubitatInventory)?model.hubitatInventory:[];
  const discovery=model.discovery||{};
  const currentDiscovered=discovery.status==='COMPLETE'
    ? Number(discovery.summary?.identified??model.inventoryCount??networkRows.filter(x=>x.discoveryPresence!=='NOT_SEEN_THIS_SCAN').length)
    : Number(model.inventoryCount??networkRows.filter(x=>x.discoveryPresence!=='NOT_SEEN_THIS_SCAN').length);
  const managedCount=parentRows.filter(x=>Boolean(x.existingOwner||x.existingName)).length;
  const readyCount=parentRows.filter(x=>
    String(x.authenticationStatus||'').toUpperCase()==='AUTHENTICATED' &&
    String(x.status||'').toUpperCase()==='AVAILABLE' &&
    !x.existingOwner && !x.existingName
  ).length;
  setText('metricDiscovered',currentDiscovered);
  setText('metricHubitat',model.hubitat?.status==='CONNECTED'?managedCount:'—');
  setText('metricReady',model.hubitat?.status==='CONNECTED'?readyCount:'—');
  setText('hubitatMetricNote',model.hubitat?.status==='CONNECTED'
    ? 'Matched to existing Hubitat device records'
    : 'Connect Hubitat Parent to identify existing devices');
  setText('hubitatConnectionText',model.hubitat?.message||'');
  badge($('hubitatConnectionBadge'),model.hubitat?.status==='CONNECTED'?'Online':'Pending');
  renderDiscovery();
  renderOverviewStages();
  renderInventory();renderExpected();renderInstallation();renderEvents();renderDiscoveryEvents();renderRecent();
  setText('expectedCount',`${(model.expectedInventory||[]).length} reference devices`);
}
function setStage(id,state,detail){
  const el=$(id); if(!el)return;
  el.className=`stage-item ${state||''}`.trim();
  setText(`${id}Detail`,detail);
}
function renderOverviewStages(){
  if(!model)return;
  const d=model.discovery||{}, h=model.hubitat||{};
  const rows=Array.isArray(model.inventory)?model.inventory:[];
  const parentRows=Array.isArray(model.hubitatInventory)?model.hubitatInventory:[];
  const discovered=Number(d.summary?.identified??rows.filter(x=>x.discoveryPresence!=='NOT_SEEN_THIS_SCAN').length);
  const ipDone=d.status==='COMPLETE';
  setStage('stageIp',ipDone?'done':(d.status==='RUNNING'||d.status==='SCANNING'?'active':''),
    ipDone?`${discovered} devices identified in configured range`:d.status==='RUNNING'||d.status==='SCANNING'?'Network scan in progress':'Not yet run');
  const protocolCount=parentRows.filter(x=>x.protocol&&String(x.protocol).toLowerCase()!=='unknown').length;
  const ownershipDone=h.reconciliationStatus==='COMPLETE';
  const protocolState=ownershipDone?'done':(h.parentDiscoveryStatus==='COMPLETE'?'active':(ipDone&&discovered?'active':''));
  setStage('stageProtocol',protocolState,
    ownershipDone?`${protocolCount} protocols observed · ownership comparison complete`:
    h.parentDiscoveryStatus==='COMPLETE'?`${protocolCount} protocols observed · ownership comparison pending`:
    ipDone?`${discovered} network identities found · Parent ownership check pending`:'Waiting for protocol identification');
  const authStates=parentRows.map(x=>String(x.authenticationStatus||'').toUpperCase());
  const authCount=authStates.filter(x=>x==='AUTHENTICATED').length;
  const authTerminal=authStates.length>0&&authStates.every(x=>['AUTHENTICATED','FAILED','AUTHENTICATION FAILED','NOT CONFIGURED','SKIPPED','UNSUPPORTED','ERROR'].includes(x));
  setStage('stageAuthentication',authTerminal?(authCount===authStates.length?'done':'error'):(authCount?'active':''),
    parentRows.length?`${authCount} of ${parentRows.length} authenticated${authTerminal&&authCount!==authStates.length?' · some require attention':''}`:'Waiting for independent authentication');
  const meaningfulName=x=>{
    const name=String(x.expectedName||x.alias||'').trim();
    const modelName=String(x.model||'').trim();
    return !!name && name.toLowerCase()!=='unnamed kasa device' && name.toLowerCase()!==modelName.toLowerCase();
  };
  const named=rows.filter(meaningfulName).length;
  const namingState=rows.length&&named===rows.length?'done':named?'active':'';
  setStage('stageNaming',namingState,rows.length?`${named} of ${rows.length} have a descriptive name or inventory match`:'No discovered device names yet');
  const gatheredAt=d.completedAt||d.startedAt||null;
  setText('discoveryTime',gatheredAt?`Last IP discovery: ${new Date(gatheredAt).toLocaleString()}`:'Last IP discovery: not yet run');
}
function renderDiscovery(){
  if(!model)return;
  const parent=model.hubitat||{};
  const d=model.discovery||{};
  const parentConfigured=!!(model.hubitatConfig||{}).configured;
  badge($('discoveryBadge'),d.status||'IDLE');
  badge($('discoveryBadge2'),d.status||'IDLE');
  setText('discoveryPhase',d.phase||'Waiting for network discovery');
  setText('discoveryProgress',d.progress||'Use Discover KASA Devices on Network to begin.');
  setText('discoveryRange',`${model.config.lanSubnet}.${model.config.lowIp} – ${model.config.lanSubnet}.${model.config.highIp}`);
  setText('progressPhase',d.progress||d.phase||'Ready');
  const s=d.summary||{};
  setText('scanReachable',s.reachable??d.reachable??'—');
  setText('scanUnreachable',s.unanswered??s.unreachable??d.unanswered??'—');
  setText('scanIdentified',s.identified??d.identified??(Array.isArray(model.inventory)?model.inventory.filter(x=>x.discoveryPresence!=='NOT_SEEN_THIS_SCAN').length:0));
  setText('scanUnidentified',s.respondingUnidentified??s.withoutIdentity??d.respondingUnidentified??'—');
  const pct=d.status==='COMPLETE'?100:(d.status==='RUNNING'||d.status==='SCANNING'?Math.max(0,Math.min(99,Number(d.percent ?? (d.phase==='Sequential KLAP discovery'?50:0)))):0);
  if($('progressBar'))$('progressBar').style.width=`${pct}%`; if($('progressBar2'))$('progressBar2').style.width=`${pct}%`;
  setText('progressPercent',`${Math.round(pct)}%`);
  setText('discoveryTime',d.completedAt?`Last IP discovery: ${new Date(d.completedAt).toLocaleString()}`:d.startedAt?`Last IP discovery started: ${new Date(d.startedAt).toLocaleString()}`:'Last IP discovery: not yet run');
  $('discoverButton').disabled=!!model.scanRunning||workflowBusy;
  if($('inventoryDiscoverButton')) $('inventoryDiscoverButton').disabled=!!model.scanRunning||workflowBusy;
  if($('refreshDiscoveryButton')) $('refreshDiscoveryButton').disabled=!!model.scanRunning||workflowBusy;
  $('discoverButton').textContent='⌕ Discover KASA Devices on Network';
  $('discoveryMessage').textContent=d.error?`Discovery error: ${d.error}`:d.status==='COMPLETE'?`Network discovery complete: ${s.reachable||0} reachable, ${s.identified||0} identified. Next, run Authentication and/or Reconcile Hubitat Ownership.`:'Step 1 — scan the configured LAN range. This records responding devices and KLAP identities; it does not authenticate or change devices.';
  const unanswered=d.unansweredIps||[]; const unidentified=d.respondingUnidentifiedIps||[];
  const obs=[...unanswered.map(ip=>({ip,label:'Unanswered IP',kind:'neutral'})),...unidentified.map(ip=>({ip,label:'Responding — not identified as Kasa',kind:'warn'}))];
  $('ipObservations').innerHTML=obs.length?obs.map(x=>`<div class="event-row"><span class="event-message">${esc(x.ip)} <span class="status ${x.kind}">${esc(x.label)}</span></span></div>`).join(''):'<div class="empty-state">No unanswered or unidentified responding IPs recorded for the latest scan.</div>';
  const parentConnected=parent.status==='CONNECTED';
  const authStates=(model.inventory||[]).map(x=>String(x.authenticationStatus||'').toUpperCase());
  $('runParentAuthButton').disabled=!parentConnected||d.status!=='COMPLETE'||workflowBusy||model.authentication?.status==='RUNNING';
  $('runOwnershipButton').disabled=!parentConnected||d.status!=='COMPLETE'||workflowBusy;
  const defaultStageMessage = !parentConfigured
    ? 'Connect the Hubitat Parent in Settings before running authentication or ownership reconciliation.'
    : d.status!=='COMPLETE'
      ? 'Complete Step 1 (Discover KASA Devices on Network) before running the other stages.'
      : 'Authentication and Hubitat ownership are independent operations. Run either stage when needed.';
  // Routine discovery/snapshot renders must not overwrite authentication or ownership feedback.
  if(parentStageMessageOverride === null) setText('parentStageMessage', defaultStageMessage);
  renderDiscoveryEvents();
}
async function waitForLocalDiscovery(){
  const deadline=Date.now()+8*60*1000;
  while(Date.now()<deadline){ await new Promise(r=>setTimeout(r,2000)); await refresh(); if(model.discovery?.status==='COMPLETE'&&!model.scanRunning)return; if(model.discovery?.status==='ERROR')throw new Error(model.discovery.error||'Network discovery failed'); }
  throw new Error('Timed out waiting for network discovery. Check the Discovery status and NAS API events.');
}
async function refreshParent(){
  const result=await api('/api/hubitat/refresh');
  if(result.hubitat)model.hubitat=result.hubitat;
  if(Array.isArray(result.inventory?.devices))model.hubitatInventory=result.inventory.devices;
  render(); return result;
}
async function waitForAuthentication(){
  const deadline=Date.now()+10*60*1000;
  while(Date.now()<deadline){
    await new Promise(r=>setTimeout(r,5000));
    await refresh();
    const statuses=(model.inventory||[]).map(x=>String(x.authenticationStatus||'').toUpperCase());
    if(model.authentication?.status==='COMPLETE' && statuses.length===0)return;
    const done=statuses.length>0&&statuses.every(x=>['AUTHENTICATED','FAILED','AUTHENTICATION FAILED','NOT CONFIGURED','SKIPPED','UNSUPPORTED','ERROR'].includes(x));
    if(done)return;
    if(model.authentication?.status==='ERROR')throw new Error(model.authentication.message||'Authentication failed.');
  }
  throw new Error('Timed out waiting for KLAP authentication. Refresh the inventory and inspect Parent logs.');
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
async function startNetworkDiscovery(){
  if(workflowBusy||model?.scanRunning)return;
  parentStageMessageOverride = null;
  renderDiscovery();
  let discoveryFailure=null;
  workflowBusy=true;
  const buttons=['discoverButton','inventoryDiscoverButton','refreshDiscoveryButton'];
  buttons.forEach(id=>{if($(id))$(id).disabled=true;});
  setText('discoveryMessage','Starting network discovery…');
  setText('discoveryProgress','Submitting discovery request to NAS Console Service…');
  try{
    const result=await api('/api/discovery/start',{method:'POST',body:'{}'});
    if(result.discovery)model.discovery=result.discovery;
    await refresh();
    setText('discoveryMessage',result.message||'Network discovery accepted. Scanning configured range…');
    await waitForLocalDiscovery();
    await api('/api/hubitat/sync-inventory',{method:'POST',body:'{}'}).catch(err=>console.warn('Parent inventory sync after network discovery is pending:',err));
    await refreshParent().catch(err=>console.warn('Parent inventory refresh after network discovery is pending:',err));
    await refresh();
    setText('discoveryMessage',`Network discovery complete: ${model.discovery?.summary?.reachable??0} reachable, ${model.discovery?.summary?.identified??0} identified.`);
  }catch(err){
    discoveryFailure=err;
    console.error('Network discovery failed:',err);
  }finally{
    workflowBusy=false;
    await refresh().catch(err=>console.error('Snapshot refresh after discovery failed:',err));
    renderDiscovery();renderInventory();
    if(discoveryFailure){
      setText('discoveryMessage',`Discovery could not be started or completed: ${discoveryFailure.message}`);
      setText('discoveryProgress',`Discovery error: ${discoveryFailure.message}`);
    }
  }
}
$('discoverButton').addEventListener('click',startNetworkDiscovery);
$('inventoryDiscoverButton').addEventListener('click',startNetworkDiscovery);
$('refreshDiscoveryButton')?.addEventListener('click',startNetworkDiscovery);
function esc(s){return String(s??'').replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));}
function renderRecent(){
  if(!$('recentDevices')||!model)return;
  const items=(model.inventory||[]).slice(0,5);
  $('recentDevices').innerHTML=items.length?`<div class="table-scroll"><table><thead><tr><th>Device</th><th>IP</th><th>Model</th><th>Protocol</th><th>Management</th></tr></thead><tbody>${items.map(x=>`<tr><td><span class="device-name">${esc(x.expectedName||x.alias||x.model)}</span><span class="subtext">${esc(x.mac)}</span></td><td>${esc(x.ip)}</td><td>${esc(x.model)}</td><td>${esc(protocolDisplay(x))}</td><td><span class="status neutral">${esc(x.discoveryPresence==='NOT_SEEN_THIS_SCAN'?'Not seen this scan':'Not reconciled')}</span></td></tr>`).join('')}</tbody></table></div>`:'<div class="empty-state">No devices discovered yet.</div>';
}
function inventoryValue(x,key){
  if(key==='name')return x.expectedName||x.alias||'Unassigned device';
  if(key==='ownership')return x.existingOwner||x.existingName||x.hubitatStatus||'NOT RECONCILED';
  return x[key]??'';
}
function ownershipBadgeClass(x){
  // Evaluate every ownership field: existingOwner may contain a generic
  // ownership state while existingName contains the actual integration label.
  const ownershipText = [
    x.existingOwner,
    x.existingName,
    x.hubitatStatus,
    x.managementStatus
  ].filter(Boolean).join(' ').toLowerCase();

  // Our Kasa Manager is green; legacy integrations are orange for migration.
  if (/kasa\\s*manager/.test(ownershipText) && /app\\s*536/.test(ownershipText) === false &&
      /app\\s*1030/.test(ownershipText)) return 'good';
  if (/legacy\\s+kasa/.test(ownershipText) || /legacy\\s+tapo/.test(ownershipText)) return 'warn';
  return 'neutral';
}
function renderInventory(){
  if(!model||!$('inventoryRows'))return;
  const q=($('inventorySearch')?.value||'').toLowerCase();const f=$('inventoryFilter')?.value||'all';
  const networkRows=Array.isArray(model.inventory)?model.inventory:[];
  const parentRows=Array.isArray(model.hubitatInventory)?model.hubitatInventory:[];
  const normalizeMac=value=>String(value||'').replace(/[^a-f0-9]/gi,'').toUpperCase();
  const parentByMac=new Map();
  parentRows.forEach(row=>{const key=normalizeMac(row.mac||row.dni||row.deviceId);if(key)parentByMac.set(key,row);});
  const networkKeys=new Set();
  let sourceInventory=networkRows.map(row=>{
    const key=normalizeMac(row.mac||row.dni||row.deviceId);if(key)networkKeys.add(key);
    const parent=key?parentByMac.get(key):null;
    return {...(parent||{}),...row,
      existingOwner:parent?.existingOwner||row.existingOwner,
      existingName:parent?.existingName||row.existingName,
      hubitatStatus:parent?.hubitatStatus||row.hubitatStatus,
      managementStatus:parent?.managementStatus||row.managementStatus,
      authenticationStatus:parent?.authenticationStatus||row.authenticationStatus,
      expectedName:row.expectedName||parent?.expectedName,
      name:row.name||parent?.name,
      alias:row.alias||row.name||parent?.alias||parent?.name,
      ip:row.ip||parent?.ip||'',
      mac:row.mac||parent?.mac||row.dni||parent?.dni||'',
      protocol:row.protocol||parent?.protocol,
      deviceType:row.deviceType||row.device_type||parent?.deviceType||parent?.device_type
    };
  });
  parentRows.forEach(row=>{const key=normalizeMac(row.mac||row.dni||row.deviceId);if(!key||!networkKeys.has(key))sourceInventory.push(row);});
  // The Parent inventory is a useful fallback if the NAS inventory payload is temporarily empty;
  // it must never cause a previously known device to disappear from the shared table.
  if(!sourceInventory.length && parentRows.length) sourceInventory=parentRows.slice();
  let rows=sourceInventory.map(x=>({...x,alias:x.expectedName||x.name||x.alias,ip:x.ip||'',protocol:protocolDisplay(x),mac:x.mac||x.dni||''})).filter(x=>{
    const text=[x.expectedName,x.alias,x.ip,x.model,x.mac].join(' ').toLowerCase();if(q&&!text.includes(q))return false;
    if(f==='klap'&&!String(x.protocol||'').toLowerCase().startsWith('klap'))return false;if(f==='unreconciled'&&x.hubitatStatus==='RECONCILED')return false;if(f==='expected'&&!x.expectedName)return false;return true;
  });
  rows.sort((a,b)=>String(inventoryValue(a,inventorySort.key)).localeCompare(String(inventoryValue(b,inventorySort.key)),undefined,{numeric:true,sensitivity:'base'})*inventorySort.direction);
  setText('inventoryCount',`${rows.length} devices`);
  $('inventoryRows').innerHTML=rows.length?rows.map(x=>`<tr><td><span class="device-name">${esc(x.expectedName||x.alias||'Unassigned device')}</span><span class="subtext">${esc(x.alias||'')}</span></td><td>${esc(x.ip)}</td><td>${esc(x.model)}</td><td>${esc(x.mac)}</td><td><span class="status neutral">${esc(x.protocol||'Unknown')}</span></td><td>${esc(x.serviceFamily||(/IOT\./i.test(x.deviceType||'')?'IoT':/SMART\./i.test(x.deviceType||'')?'Smart':'Unclassified'))}</td><td><span class="status ${String(x.capabilityEvaluationStatus||'NOT TESTED').toUpperCase()==='VERIFIED_RESPONSE'?'good':String(x.capabilityEvaluationStatus||'').toUpperCase()==='FAILED'?'warn':'neutral'}">${esc((x.capabilityEvaluationStatus||'NOT TESTED').replaceAll('_',' '))}</span></td><td><span class="status ${String(x.authenticationStatus||'NOT TESTED').toUpperCase()==='AUTHENTICATED'?'good':['FAILED','AUTHENTICATION FAILED'].includes(String(x.authenticationStatus||'').toUpperCase())?'warn':'neutral'}">${esc((x.authenticationStatus||'NOT TESTED').replaceAll('_',' '))}</span></td><td><span class="status ${ownershipBadgeClass(x)}">${esc(x.existingOwner||x.existingName||(x.hubitatStatus||'NOT RECONCILED').replaceAll('_',' '))}</span></td><td><span class="status ${String(x.authenticationStatus||'').toUpperCase()==='AUTHENTICATED'&&(x.existingOwner||x.existingName)?'good':'warn'}">${esc(x.managementStatus||'Pending')}</span></td></tr>`).join(''):'<tr><td colspan="10" class="empty-state">No matching discovered devices.</td></tr>';
  document.querySelectorAll('.sort-header').forEach(b=>{const active=b.dataset.sort===inventorySort.key;b.querySelector('span').textContent=active?(inventorySort.direction===1?'▲':'▼'):'';b.setAttribute('aria-sort',active?(inventorySort.direction===1?'ascending':'descending'):'none');});
}
document.querySelectorAll('.sort-header').forEach(b=>b.addEventListener('click',()=>{const key=b.dataset.sort;if(inventorySort.key===key)inventorySort.direction*=-1;else inventorySort={key,direction:1};renderInventory();}));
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
function renderEvents(){if(!model||!$('allEvents'))return;const html=(model.events||[]).slice().reverse().map(eventHtml).join('');$('allEvents').innerHTML=html||'<div class="empty-state">No management events yet.</div>';}
function renderDiscoveryEvents(){if(!model||!$('discoveryEvents'))return;const html=(model.events||[]).filter(e=>/Discovery|ICMP|Kasa device/i.test(e.message)).slice(-10).reverse().map(eventHtml).join('');$('discoveryEvents').innerHTML=html||'<div class="empty-state">No discovery activity yet.</div>';}
$('clearEventView').addEventListener('click',()=>{$('allEvents').innerHTML='<div class="empty-state">View cleared. Persistent event history is unchanged.</div>';});
function fillSettings(){if(!model)return;const hc=model.hubitatConfig||{};$('hubitatBaseUrl').value=hc.baseUrl||'http://192.168.1.36/apps/api/1030';$('hubitatAccessToken').value='';$('hubitatTokenHint').textContent=hc.configured?'Token saved on NAS. Leave blank to keep the existing token.':'No Parent token saved yet.';const c=model.config;$('lanSubnet').value=c.lanSubnet;$('lowIp').value=c.lowIp;$('highIp').value=c.highIp;$('pingTimeout').value=c.pingTimeoutSeconds;$('klapTimeout').value=c.klapTimeoutMs;}
$('settingsForm').addEventListener('submit',async e=>{e.preventDefault();$('settingsMessage').textContent='';try{const config={lanSubnet:$('lanSubnet').value.trim(),lowIp:Number($('lowIp').value),highIp:Number($('highIp').value),pingTimeoutSeconds:Number($('pingTimeout').value),klapTimeoutMs:Number($('klapTimeout').value)};await api('/api/settings/network',{method:'PUT',body:JSON.stringify(config)});await refresh();$('settingsMessage').textContent='Settings saved.';}catch(err){$('settingsMessage').textContent=err.message;}});
setInterval(()=>{const d=new Date();$('clock').textContent=d.toLocaleString([], {weekday:'short',month:'short',day:'numeric',hour:'numeric',minute:'2-digit'});},1000);
(async()=>{try{await refresh();showApp();}catch{showLogin();}})();

const parentForm=$('hubitatForm');
parentForm.addEventListener('submit',async e=>{e.preventDefault();$('hubitatMessage').textContent='';try{const payload={baseUrl:$('hubitatBaseUrl').value.trim(),accessToken:$('hubitatAccessToken').value.trim()};if(!payload.accessToken && !(model.hubitatConfig||{}).configured)throw new Error('Enter the Hubitat Parent access token.');if(!payload.accessToken){$('hubitatMessage').textContent='No new token entered; testing the saved connection.';await api('/api/hubitat/test',{method:'POST',body:'{}'});}else{await api('/api/settings/hubitat',{method:'PUT',body:JSON.stringify(payload)});$('hubitatAccessToken').value='';await api('/api/hubitat/test',{method:'POST',body:'{}'});}await refresh();$('hubitatMessage').textContent='Hubitat Parent connected and inventory retrieved.';}catch(err){$('hubitatMessage').textContent=err.message;}});
$('hubitatRefreshButton').addEventListener('click',async()=>{try{await api('/api/hubitat/test',{method:'POST',body:'{}'});await refresh();$('hubitatMessage').textContent='Parent status and inventory refreshed.';}catch(err){$('hubitatMessage').textContent=err.message;}});

$('runParentAuthButton').addEventListener('click',async()=>{
  if(!confirm('Run KLAP authentication on the NAS for discovered Kasa devices? Credentials remain stored in Hubitat Parent. No device-control commands will be sent.'))return;
  workflowBusy=true;
  parentStageCompleted=false;
  setParentStageMessage('Authentication confirmed. Preparing request to NAS…');
  renderDiscovery();
  setParentStageMessage('Sending authentication-start request to NAS…');
  console.info('[Kasa Console] Sending POST /api/authentication/start');
  try{
    const startResponse=await api('/api/authentication/start',{method:'POST',body:'{}'});
    console.info('[Kasa Console] NAS authentication-start response:',startResponse);
    if(startResponse.ok!==true)throw new Error(startResponse.message||'NAS did not confirm acceptance of the authentication request.');
    setParentStageMessage('NAS accepted the request. Retrieving credentials from Hubitat Parent and testing devices…');
    const deadline=Date.now()+10*60*1000;
    while(Date.now()<deadline){
      await new Promise(r=>setTimeout(r,2000));
      await refresh();
      if(model.authentication?.status==='COMPLETE'||model.authentication?.status==='COMPLETE_WITH_ERRORS'){parentStageCompleted=true;break;}
      if(model.authentication?.status==='ERROR')throw new Error(model.authentication.message||'NAS authentication failed.');
    }
    if(!parentStageCompleted)throw new Error('Timed out waiting for NAS authentication. Review per-device results and NAS events.');
    setParentStageMessage(model.authentication.message||'NAS authentication complete. Review per-device results in Device Inventory.');
  }catch(err){
    console.error('[Kasa Console] Authentication request/workflow failed:',err);
    setParentStageMessage(`Authentication failed: ${err.message}`);
  }finally{
    workflowBusy=false;
    await refreshParent().catch(err=>console.warn('[Kasa Console] Parent refresh after authentication failed:',err));
    await refresh().catch(err=>console.warn('[Kasa Console] Snapshot refresh after authentication failed:',err));
    renderDiscovery();
    renderInventory();
  }
});
$('runOwnershipButton').addEventListener('click',async()=>{
  if(!confirm('Reconcile Hubitat ownership for the discovered Kasa devices? This is a read-only comparison; it does not create or modify devices.'))return;
  workflowBusy=true;renderDiscovery();setParentStageMessage('Step 3 running — requesting Hubitat ownership reconciliation…');
  try{await api('/api/hubitat/reconcile',{method:'POST',body:'{}'});await waitForReconciliation();setParentStageMessage('Step 3 complete. Hubitat ownership and existing Kasa/Tapo device matches have been refreshed.');}
  catch(err){setParentStageMessage(err.message);}
  finally{workflowBusy=false;await refreshParent().catch(err=>{setParentStageMessage(`${parentStageMessageOverride} Parent refresh failed: ${err.message}`);});renderDiscovery();}
});
