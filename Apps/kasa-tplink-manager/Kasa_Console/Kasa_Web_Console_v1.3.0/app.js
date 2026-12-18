'use strict';
const $ = id => document.getElementById(id);
const API_BASE_URL = 'http://mykasa:4180';
let model = null; let stream = null; let activePage = 'overview'; let discoveryStartedAt = null; let workflowBusy = false; let inventorySort = {key:'name', direction:1};
let parentStageMessageOverride = null;
let parentStageCompleted = false;
let combinedWorkflow = { active:false, phase:'', percent:0, status:'IDLE', message:'' };
// Counter state is deliberately independent of snapshot replacement. This prevents
// stale snapshots from clearing completed work or reversing a successful device result.
let discoveryCounterCache = null;
let authenticationCounterRun = false;
let authenticatedThisRun = new Set();
let reconciliationCounterRun = false;
let reconciliationThisRunComplete = false;
function setParentStageMessage(message){ parentStageMessageOverride = String(message || ''); setText('parentStageMessage', parentStageMessageOverride); }
const CONSOLE_VERSION = window.KASA_CONSOLE_VERSION;
let healthInfo = null;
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
async function refresh(){const [snapshot,health]=await Promise.all([api('/api/snapshot'),api('/api/health')]);healthInfo=health;applySnapshot(snapshot);}
function setText(id,value){const el=$(id);if(el)el.textContent=value==null?'—':String(value);}
function badge(el,status){if(!el)return;el.className='status '+(status==='COMPLETE'||status==='Online'?'good':status==='RUNNING'?'warn':status==='ERROR'||status==='Offline'?'bad':'neutral');el.textContent=status==='IDLE'?'Not started':status;}
function setDot(id,ok,title){
  const el=$(id); if(!el)return;
  el.className=`status-dot ${ok?'good':'bad'}`;
  el.title=title||'';
}
function updateStatusPopup(){
  if(!model)return;
  const nasOk=true; // A fresh authenticated snapshot is available to render().
  const parentOk=model.hubitat?.status==='CONNECTED';
  const ks200Ok=String(model.hubitat?.ks200DriverStatus||'').toUpperCase()==='PRESENT';
  const hs220Ok=String(model.hubitat?.hs220DriverStatus||'').toUpperCase()==='PRESENT';
  setDot('nasStatusDot',nasOk,'NAS Console API returned the current snapshot');
  setDot('parentStatusDot',parentOk,parentOk?'Hubitat Parent connected':'Hubitat Parent is not connected');
  setDot('ks200DriverStatusDot',ks200Ok,ks200Ok?`${model.hubitat.ks200ChildCount||0} KS200 child device(s) installed`:'No KS200 child device installed');
  setDot('hs220DriverStatusDot',hs220Ok,hs220Ok?`${model.hubitat.hs220ChildCount||0} HS220 child device(s) installed`:'No HS220 child device installed');
  setDot('overallStatusDot',nasOk&&parentOk,'Green when NAS and Hubitat Parent are connected; driver presence is shown separately');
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
  setText('webConsoleVersion',`v${CONSOLE_VERSION}`);
  setText('nasApiVersion',healthInfo?.version ? `v${healthInfo.version}` : 'Unavailable');
  setText('hubitatParentVersion',model.hubitat?.parentVersion ? `v${model.hubitat.parentVersion}` : (model.hubitat?.status==='CONNECTED'?'Not reported':'Not connected'));
  setText('ks200DriverVersion',model.hubitat?.ks200DriverStatus==='PRESENT' ? `${model.hubitat.ks200ChildCount||0} installed${model.hubitat.ks200DriverVersion ? ` · v${model.hubitat.ks200DriverVersion}` : ''}` : (model.hubitat?.status==='CONNECTED'?'None installed':'Not connected'));
  setText('hs220DriverVersion',model.hubitat?.hs220DriverStatus==='PRESENT' ? `${model.hubitat.hs220ChildCount||0} installed${model.hubitat.hs220DriverVersion ? ` · v${model.hubitat.hs220DriverVersion}` : ''}` : (model.hubitat?.status==='CONNECTED'?'None installed':'Not connected'));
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
    (String(x.status||'').toUpperCase()==='AVAILABLE' ||
     ['EXISTING - LEGACY KASA','EXISTING - LEGACY TAPO'].includes(String(x.status||'').toUpperCase()))
  ).length;
  setText('metricDiscovered',currentDiscovered);
  setText('metricHubitat',model.hubitat?.status==='CONNECTED'?managedCount:'—');
  setText('metricReady',model.hubitat?.status==='CONNECTED'?readyCount:'—');
  setText('hubitatMetricNote',model.hubitat?.status==='CONNECTED'
    ? 'Matched to existing Hubitat device records'
    : 'Connect Hubitat Parent to identify existing devices');
  setText('hubitatConnectionText',model.hubitat?.message||'');
  badge($('hubitatConnectionBadge'),model.hubitat?.status==='CONNECTED'?'Online':(model.hubitatConfig?.configured?'Offline':'Not tested'));
  badge($('hubitatSettingsBadge'),model.hubitat?.status==='CONNECTED'?'Online':(model.hubitatConfig?.configured?'Offline':'Not tested'));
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
  const protocolDone=h.parentDiscoveryStatus==='COMPLETE'||(ipDone&&protocolCount>0);
  setStage('stageProtocol',protocolDone?'done':(ipDone?'active':''),
    protocolDone?`${protocolCount} device protocols identified`:
    ipDone?`${discovered} network identities found · identifying protocols`:'Waiting for network discovery');
  const authStates=parentRows.map(x=>String(x.authenticationStatus||'').toUpperCase());
  const authCount=authStates.filter(x=>x==='AUTHENTICATED').length;
  const authTerminal=authStates.length>0&&authStates.every(x=>['AUTHENTICATED','FAILED','AUTHENTICATION FAILED','NOT CONFIGURED','SKIPPED','UNSUPPORTED','ERROR'].includes(x));
  setStage('stageAuthentication',authTerminal?(authCount===authStates.length?'done':'error'):(authCount?'active':''),
    parentRows.length?`${authCount} of ${parentRows.length} authenticated${authTerminal&&authCount!==authStates.length?' · some require attention':''}`:'Waiting for independent authentication');
  const ownershipDone=h.reconciliationStatus==='COMPLETE'||h.parentReconciliationStatus==='COMPLETE';
  setStage('stageNaming',ownershipDone?'done':(protocolDone&&authTerminal?'active':''),
    ownershipDone?'Hubitat ownership reconciliation complete':protocolDone&&authTerminal?'Ready for Hubitat ownership reconciliation':'Waiting for authentication and ownership reconciliation');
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
  const rangeLow=Number(model.config.lowIp);
  const rangeHigh=Number(model.config.highIp);
  const scanRangeTotal=Number.isFinite(rangeLow)&&Number.isFinite(rangeHigh)&&rangeHigh>=rangeLow
    ? rangeHigh-rangeLow+1 : 0;
  const hasDiscoveryCounts = ['reachable','unanswered','unreachable','identified','respondingUnidentified','withoutIdentity']
    .some(key=>s[key]!==undefined&&s[key]!==null) ||
    ['reachable','unanswered','unreachable','identified','respondingUnidentified'].some(key=>d[key]!==undefined&&d[key]!==null);
  const rawReachable=s.reachable??d.reachable;
  const rawUnreachable=s.unanswered??s.unreachable??d.unanswered??d.unreachable;
  const rawIdentified=s.identified??d.identified;
  const rawNoKlap=s.respondingUnidentified??s.withoutIdentity??d.respondingUnidentified??d.withoutIdentity;
  const incoming={
    reachable:rawReachable==null?null:Number(rawReachable),
    unreachable:rawUnreachable==null?null:Number(rawUnreachable),
    identified:rawIdentified==null?null:Number(rawIdentified),
    noKlap:rawNoKlap==null?null:Number(rawNoKlap)
  };
  const scanIsComplete=String(d.status||'').toUpperCase()==='COMPLETE';
  if(!discoveryCounterCache) discoveryCounterCache={reachable:0,unreachable:0,identified:0,noKlap:0};
  // Ignore the all-zero reset snapshot at scan start; retain the previous completed
  // results until the new scan supplies real counts. A completed zero-result scan is valid.
  const hasPositiveProgress=Object.values(incoming).some(v=>v!==null&&v>0);
  if(scanIsComplete || hasPositiveProgress || !hasDiscoveryCounts){
    Object.keys(incoming).forEach(k=>{if(incoming[k]!==null)discoveryCounterCache[k]=incoming[k];});
  }
  const reachableCount=discoveryCounterCache.reachable;
  const unreachableCount=discoveryCounterCache.unreachable;
  const identifiedCount=discoveryCounterCache.identified;
  const noKlapCount=discoveryCounterCache.noKlap;
  setText('scanReachable',`${reachableCount} / ${scanRangeTotal}`);
  setText('scanUnreachable',`${unreachableCount} / ${scanRangeTotal}`);
  setText('scanIdentified',`${identifiedCount} / ${reachableCount}`);
  setText('scanUnidentified',`${noKlapCount} / ${reachableCount}`);
  const inventoryRows=Array.isArray(model.inventory)?model.inventory:[];
  const identifiedTotal=identifiedCount;
  if(authenticationCounterRun){
    inventoryRows.forEach(x=>{
      if(String(x.authenticationStatus||'').toUpperCase()==='AUTHENTICATED'){
        const key=String(x.mac||x.dni||x.ip||x.deviceId||x.id||'').toUpperCase();
        if(key)authenticatedThisRun.add(key);
      }
    });
  }
  const authProgress=model.authentication||{};
  const authenticatedCount=authenticationCounterRun
    ? (Number.isFinite(Number(authProgress.succeeded))?Number(authProgress.succeeded):authenticatedThisRun.size)
    : inventoryRows.filter(x=>String(x.authenticationStatus||'').toUpperCase()==='AUTHENTICATED').length;
  const reconciliationProgress=parent.reconciliationProgress||model.hubitat?.reconciliationProgress||null;
  const reconciledCount=reconciliationCounterRun
    ? (reconciliationProgress?Number(reconciliationProgress.completed||0):(reconciliationThisRunComplete?identifiedTotal:0))
    : (String(parent.reconciliationStatus||parent.parentReconciliationStatus||'').toUpperCase()==='COMPLETE'?identifiedTotal:0);
  const reconciliationTotal=(reconciliationCounterRun&&reconciliationProgress&&Number(reconciliationProgress.total)>0)
    ? Number(reconciliationProgress.total) : identifiedTotal;
  setText('scanAuthenticated',`${Math.min(authenticatedCount,identifiedTotal)} / ${identifiedTotal}`);
  setText('scanReconciled',`${Math.min(reconciledCount,reconciliationTotal)} / ${reconciliationTotal}`);
  const scanPct=d.status==='COMPLETE'?100:(d.status==='RUNNING'||d.status==='SCANNING'?Math.max(0,Math.min(99,Number(d.percent ?? (d.phase==='Sequential KLAP discovery'?50:0)))):0);
  const pct=combinedWorkflow.active||combinedWorkflow.status==='COMPLETE'||combinedWorkflow.status==='ERROR'
    ? combinedWorkflow.percent : scanPct;
  if($('progressBar'))$('progressBar').style.width=`${pct}%`; if($('progressBar2'))$('progressBar2').style.width=`${pct}%`;
  setText('progressPercent',`${Math.round(pct)}%`);
  if(combinedWorkflow.active||combinedWorkflow.status==='COMPLETE'||combinedWorkflow.status==='ERROR'){
    setText('progressPhase',combinedWorkflow.message||combinedWorkflow.phase||'Workflow');
  }
  setText('discoveryTime',d.completedAt?`Last IP discovery: ${new Date(d.completedAt).toLocaleString()}`:d.startedAt?`Last IP discovery started: ${new Date(d.startedAt).toLocaleString()}`:'Last IP discovery: not yet run');
  $('discoverButton').disabled=!!model.scanRunning||workflowBusy;
  if($('inventoryDiscoverButton')) $('inventoryDiscoverButton').disabled=!!model.scanRunning||workflowBusy;
  if($('refreshDiscoveryButton')) $('refreshDiscoveryButton').disabled=!!model.scanRunning||workflowBusy;
  $('discoverButton').textContent=combinedWorkflow.active?'Working…':'⌕ Discover KASA Devices';
  $('discoveryMessage').textContent=combinedWorkflow.active?combinedWorkflow.message:(combinedWorkflow.status==='COMPLETE'?'Complete workflow finished: discovery, authentication, and Hubitat ownership reconciliation are complete.':combinedWorkflow.status==='ERROR'?`Workflow stopped: ${combinedWorkflow.message}`:d.error?`Discovery error: ${d.error}`:d.status==='COMPLETE'?`Network discovery complete: ${s.reachable||0} reachable, ${s.identified||0} identified. Run the complete workflow to refresh authentication and ownership.`:'The complete workflow scans the configured LAN, identifies device protocols, authenticates devices, and reconciles Hubitat ownership.');
  const unanswered=d.unansweredIps||[]; const unidentified=d.respondingUnidentifiedIps||[];
  const obs=[...unanswered.map(ip=>({ip,label:'Unanswered IP',kind:'neutral'})),...unidentified.map(ip=>({ip,label:'Responding — not identified as Kasa',kind:'warn'}))];
  $('ipObservations').innerHTML=obs.length?obs.map(x=>`<div class="event-row"><span class="event-message">${esc(x.ip)} <span class="status ${x.kind}">${esc(x.label)}</span></span></div>`).join(''):'<div class="empty-state">No unanswered or unidentified responding IPs recorded for the latest scan.</div>';
  const parentConnected=parent.status==='CONNECTED';
  $('discoverButton').disabled=!!model.scanRunning||workflowBusy||!parentConnected;
  if($('inventoryDiscoverButton')) $('inventoryDiscoverButton').disabled=!!model.scanRunning||workflowBusy;
  if($('refreshDiscoveryButton')) $('refreshDiscoveryButton').disabled=!!model.scanRunning||workflowBusy;
  const defaultStageMessage = !parentConfigured
    ? 'Connect the Hubitat Parent in Settings before running the complete workflow.'
    : 'The complete workflow runs discovery, protocol identification, KLAP authentication, and Hubitat ownership reconciliation in sequence.';
  if(parentStageMessageOverride === null) setText('parentStageMessage', defaultStageMessage);
  renderDiscoveryEvents();
}
async function waitForLocalDiscovery(){
  const deadline=Date.now()+8*60*1000;
  while(Date.now()<deadline){
    await new Promise(r=>setTimeout(r,2000));
    await refresh();
    if(combinedWorkflow.active){
      const raw=Math.max(0,Math.min(100,Number(model.discovery?.percent||0)));
      setCombinedWorkflow('Network discovery',5+Math.round(raw*0.25),`Step 1 of 4 — network discovery: ${Math.round(raw)}% of scan complete…`);
    }
    if(model.discovery?.status==='COMPLETE'&&!model.scanRunning)return;
    if(model.discovery?.status==='ERROR')throw new Error(model.discovery.error||'Network discovery failed');
  }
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
  const started=Date.now();
  const deadline=started+3*60*1000;
  while(Date.now()<deadline){
    await new Promise(r=>setTimeout(r,2000));
    const result=await refreshParent();
    const progress=result.inventory?.reconciliationProgress||model.hubitat?.reconciliationProgress||null;
    const status=progress?.status||result.inventory?.reconciliationStatus||model.hubitat?.parentReconciliationStatus;
    if(combinedWorkflow.active){
      const total=Number(progress?.total||0);
      const completed=Number(progress?.completed||0);
      const detail=progress?.currentDevice?` — ${progress.currentDevice}`:'';
      const pct=total>0?Math.min(98,82+Math.floor((completed/total)*16)):Math.min(84,82+Math.floor((Date.now()-started)/30000));
      setCombinedWorkflow('Hubitat ownership',pct,total>0
        ? `Step 4 of 4 — reconciling Hubitat ownership (${completed}/${total})${detail}…`
        : 'Step 4 of 4 — retrieving Hubitat inventory…');
    }
    if(status==='COMPLETE'||status==='PARTIAL')return;
    if(status==='ERROR')throw new Error(progress?.error||'Hubitat ownership reconciliation reported ERROR.');
  }
  throw new Error('Timed out waiting for Hubitat ownership reconciliation. Refresh Parent status and inspect Hubitat logs.');
}

function setCombinedWorkflow(phase, percent, message, status='RUNNING'){
  combinedWorkflow={active:status==='RUNNING',phase,percent:Math.max(0,Math.min(100,percent)),status,message};
  setText('progressPhase',message);
  setText('progressPercent',`${Math.round(combinedWorkflow.percent)}%`);
  if($('progressBar'))$('progressBar').style.width=`${combinedWorkflow.percent}%`;
  if($('progressBar2'))$('progressBar2').style.width=`${combinedWorkflow.percent}%`;
  setText('discoveryMessage',message);
  renderDiscovery();
}
async function runNetworkScanTask(){
  const result=await api('/api/discovery/start',{method:'POST',body:'{}'});
  if(result.discovery)model.discovery=result.discovery;
  await refresh();
  await waitForLocalDiscovery();
  await refresh();
  const finalSummary=model.discovery?.summary||{};
  discoveryCounterCache={
    reachable:Number(finalSummary.reachable??model.discovery?.reachable??0),
    unreachable:Number(finalSummary.unanswered??finalSummary.unreachable??model.discovery?.unanswered??0),
    identified:Number(finalSummary.identified??model.discovery?.identified??0),
    noKlap:Number(finalSummary.respondingUnidentified??finalSummary.withoutIdentity??model.discovery?.respondingUnidentified??0)
  };
  renderDiscovery();
  return finalSummary;
}
async function runParentIdentificationTask(required=true){
  if(required){
    await api('/api/hubitat/sync-inventory',{method:'POST',body:'{}'});
    await refreshParent();
  }else{
    await api('/api/hubitat/sync-inventory',{method:'POST',body:'{}'}).catch(err=>console.warn('Parent inventory sync after standalone discovery is pending:',err));
    await refreshParent().catch(err=>console.warn('Parent inventory refresh after standalone discovery is pending:',err));
  }
  await refresh();
}
async function runDiscoveryTask(){
  const summary=await runNetworkScanTask();
  await runParentIdentificationTask(false);
  return summary;
}
async function runAuthenticationTask(){
  authenticationCounterRun=true;
  authenticatedThisRun=new Set();
  parentStageCompleted=false;
  renderDiscovery();
  const startResponse=await api('/api/authentication/start',{method:'POST',body:'{}'});
  if(startResponse.ok!==true)throw new Error(startResponse.message||'NAS did not confirm acceptance of the authentication request.');
  const authStarted=Date.now();
  const deadline=authStarted+10*60*1000;
  while(Date.now()<deadline){
    await new Promise(r=>setTimeout(r,2000));
    await refresh();
    if(combinedWorkflow.active){
      const elapsed=Date.now()-authStarted;
      const authPct=Math.min(78,42+Math.floor(elapsed/15000));
      setCombinedWorkflow('KLAP authentication',authPct,'Step 3 of 4 — authenticating discovered devices…');
    }
    if(model.authentication?.status==='COMPLETE'||model.authentication?.status==='COMPLETE_WITH_ERRORS'){
      parentStageCompleted=true;
      break;
    }
    if(model.authentication?.status==='ERROR')throw new Error(model.authentication.message||'NAS authentication failed.');
  }
  if(!parentStageCompleted)throw new Error('Timed out waiting for KLAP authentication. Review per-device results and NAS events.');
  await refreshParent();
  await refresh();
  renderDiscovery();
  return model.authentication||{};
}
async function runOwnershipTask(){
  reconciliationCounterRun=true;
  reconciliationThisRunComplete=false;
  renderDiscovery();
  // Parent reconciliation is synchronous on the Hubitat side. Keep its request
  // in flight while polling the Parent's progress snapshot through the NAS API.
  const reconcileRequest=api('/api/hubitat/reconcile',{method:'POST',body:'{}'})
    .then(result=>({result}))
    .catch(error=>({error}));
  await waitForReconciliation();
  const reconcileOutcome=await reconcileRequest;
  if(reconcileOutcome.error)throw reconcileOutcome.error;
  if(reconcileOutcome.result?.ok===false)throw new Error(reconcileOutcome.result.message||'Hubitat reconciliation was rejected.');
  reconciliationThisRunComplete=true;
  await refreshParent();
  renderDiscovery();
  return model.hubitat||{};
}
async function startNetworkDiscovery(){
  if(workflowBusy||model?.scanRunning)return;
  workflowBusy=true;
  parentStageMessageOverride=null;
  combinedWorkflow={active:false,phase:'',percent:0,status:'IDLE',message:''};
  renderDiscovery();
  setText('discoveryMessage','Starting network discovery…');
  setText('discoveryProgress','Submitting discovery request to NAS Console Service…');
  try{
    await runDiscoveryTask();
    setText('discoveryMessage',`Network discovery complete: ${model.discovery?.summary?.reachable??0} reachable, ${model.discovery?.summary?.identified??0} identified.`);
  }catch(err){
    console.error('Network discovery failed:',err);
    setText('discoveryMessage',`Discovery could not be started or completed: ${err.message}`);
  }finally{
    workflowBusy=false;
    await refresh().catch(err=>console.error('Snapshot refresh after discovery failed:',err));
    renderDiscovery();renderInventory();
  }
}
async function runCompleteWorkflow(){
  if(workflowBusy||model?.scanRunning)return;
  if(!model?.hubitatConfig?.configured||model?.hubitat?.status!=='CONNECTED'){
    setText('discoveryMessage','Connect and verify the Hubitat Parent in Settings before running the complete workflow.');
    return;
  }
  if(!confirm('Run the complete Kasa workflow? This will scan the configured LAN, identify device protocols, authenticate discovered devices using credentials stored in Hubitat Parent, and reconcile Hubitat ownership. No device-control commands or device-setting changes will be sent.'))return;
  workflowBusy=true;
  parentStageMessageOverride=null;
  combinedWorkflow={active:true,phase:'Starting',percent:0,status:'RUNNING',message:'Preparing complete discovery workflow…'};
  authenticationCounterRun=false;
  authenticatedThisRun=new Set();
  reconciliationCounterRun=false;
  reconciliationThisRunComplete=false;
  renderDiscovery();
  const buttons=['discoverButton','inventoryDiscoverButton','refreshDiscoveryButton','diagnosticDiscoverButton','diagnosticAuthButton','diagnosticOwnershipButton'];
  buttons.forEach(id=>{if($(id))$(id).disabled=true;});
  try{
    setCombinedWorkflow('Network discovery',5,'Step 1 of 4 — scanning the configured LAN…');
    const summary=await runNetworkScanTask();
    setCombinedWorkflow('Protocol identification',32,`Step 2 of 4 — identifying device protocols and refreshing Hubitat inventory for ${summary.identified??0} devices…`);
    await runParentIdentificationTask(true);
    setCombinedWorkflow('KLAP authentication',42,'Step 3 of 4 — requesting credentials from Hubitat Parent and authenticating devices…');
    const auth=await runAuthenticationTask();
    const authCount=(model.inventory||[]).filter(x=>String(x.authenticationStatus||'').toUpperCase()==='AUTHENTICATED').length;
    const authTotal=(model.inventory||[]).length;
    setCombinedWorkflow('Hubitat ownership',82,`Step 4 of 4 — authentication finished (${authCount}/${authTotal} authenticated). Reconciling Hubitat ownership…`);
    await runOwnershipTask();
    combinedWorkflow={active:false,phase:'Complete',percent:100,status:'COMPLETE',message:'All four stages completed: discovery, protocol identification, KLAP authentication, and Hubitat ownership reconciliation.'};
    setText('progressPhase',combinedWorkflow.message);
    setText('progressPercent','100%');
    if($('progressBar'))$('progressBar').style.width='100%';
    if($('progressBar2'))$('progressBar2').style.width='100%';
    setText('discoveryMessage',`${combinedWorkflow.message} ${authCount} of ${authTotal} devices authenticated.`);
    setParentStageMessage(`Complete. ${summary.identified??0} identified; ${authCount}/${authTotal} authenticated; Hubitat ownership refreshed.`);
  }catch(err){
    console.error('[Kasa Console] Complete workflow stopped:',err);
    combinedWorkflow={active:false,phase:'Stopped',percent:Math.min(99,combinedWorkflow.percent),status:'ERROR',message:`Workflow stopped during ${combinedWorkflow.phase}: ${err.message}`};
    setText('progressPhase',combinedWorkflow.message);
    setText('progressPercent',`${Math.round(combinedWorkflow.percent)}%`);
    setText('discoveryMessage',combinedWorkflow.message);
    setParentStageMessage(combinedWorkflow.message);
  }finally{
    workflowBusy=false;
    await refreshParent().catch(err=>console.warn('Final Parent refresh failed:',err));
    await refresh().catch(err=>console.warn('Final snapshot refresh failed:',err));
    renderDiscovery();renderInventory();
  }
}
$('discoverButton').addEventListener('click',runCompleteWorkflow);
$('inventoryDiscoverButton').addEventListener('click',runCompleteWorkflow);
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
  const ownershipText = [
    x.existingOwner,
    x.existingName,
    x.hubitatStatus,
    x.managementStatus
  ].filter(Boolean).join(' ').toLowerCase();

  if (/kasa\s*manager/.test(ownershipText) && /app\s*1030/.test(ownershipText)) return 'good';
  if (/legacy\s+kasa/.test(ownershipText) || /legacy\s+tapo/.test(ownershipText)) return 'warn';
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
  // The NAS snapshot also carries the actual Hubitat ownership records. When a
  // physical MAC has multiple Hubitat records (legacy + Manager), show the
  // additional record(s) separately instead of collapsing them into one row.
  const ownershipRows=Array.isArray(model.hubitat?.ownershipInventory)?model.hubitat.ownershipInventory:[];
  const ownershipByMac=new Map();
  ownershipRows.forEach(record=>{const key=normalizeMac(record.mac||record.dni||record.deviceNetworkId);if(!key)return;if(!ownershipByMac.has(key))ownershipByMac.set(key,[]);ownershipByMac.get(key).push(record);});
  ownershipByMac.forEach((records,key)=>{
    if(records.length<2)return;
    const physical=parentByMac.get(key)||networkRows.find(row=>normalizeMac(row.mac||row.dni||row.deviceId)===key)||{};
    const primaryName=String(physical.existingName||'');
    records.forEach(record=>{
      const recordName=String(record.displayName||record.label||record.name||'');
      if(primaryName&&recordName===primaryName)return;
      sourceInventory.push({...physical,expectedName:recordName||'Hubitat device',name:recordName||'Hubitat device',alias:`${record.driverType||'Hubitat device'} · Hubitat ID ${record.deviceId||'unknown'}`,mac:key,ip:record.ip||physical.ip||'',existingName:recordName,existingOwner:record.classification||'Hubitat device record',hubitatStatus:'HUBITAT RECORD',managementStatus:record.driverType||'Hubitat device'});
    });
  });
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

function isInstallableKasaModel(row){
  const modelName=String(row?.model||'').toUpperCase();
  if(modelName.startsWith('KS200'))return true;
  if(!modelName.startsWith('HS220'))return false;
  // The HS220 child driver dispatches to the IoT or Smart application protocol
  // from the Parent-reported discovery identity. Both remain KLAP-only here.
  const identity=[row?.deviceType,row?.serviceFamily,row?.protocolFamily].map(x=>String(x||'').toUpperCase());
  return identity.some(x=>x==='IOT'||x==='SMART'||x.includes('IOT.SMARTPLUGSWITCH')||x.includes('SMART.KASASWITCH'));
}
function installationCandidates(){
  const rows=Array.isArray(model?.hubitatInventory)?model.hubitatInventory:[];
  return rows.filter(x=>{
    if(!isInstallableKasaModel(x) || String(x.protocol||'').toUpperCase()!=='KLAP' || String(x.authenticationStatus||'').toUpperCase()!=='AUTHENTICATED')return false;
    const smartHs220=String(x.model||'').toUpperCase().startsWith('HS220') && [x.deviceType,x.serviceFamily,x.protocolFamily].some(v=>String(v||'').toUpperCase()==='SMART'||String(v||'').toUpperCase().includes('SMART.KASASWITCH'));
    if(smartHs220 && String(x.capabilityEvaluationStatus||'').toUpperCase()!=='VERIFIED_RESPONSE')return false;
    return String(x.status||'').toUpperCase()==='AVAILABLE' || ['EXISTING - LEGACY KASA','EXISTING - LEGACY TAPO'].includes(String(x.status||'').toUpperCase());
  });
}
function renderInstallation(){
  if(!model||!$('installDevice'))return;
  const ready=!!(model.hubitatConfig||{}).configured && model.hubitat?.status==='CONNECTED' && model.hubitat?.reconciliationStatus==='COMPLETE';
  const candidates=ready?installationCandidates():[];
  const select=$('installDevice'); const prior=select.value;
  select.innerHTML='<option value="">Select an eligible Kasa device</option>'+candidates.map(x=>{const legacy=String(x.status||'').toUpperCase().includes('LEGACY');const source=String(x.status||'').toUpperCase().includes('TAPO')?'Legacy Tapo':'Legacy Kasa';return `<option value="${esc(x.mac||x.dni)}">${esc(x.name||x.alias||x.model)}${legacy?` · ${source}`:''} · ${esc(x.ip||'IP unknown')} · ${esc(x.mac||x.dni)}</option>`;}).join('');
  if(candidates.some(x=>(x.mac||x.dni)===prior))select.value=prior;
  badge($('installReadiness'),ready?(candidates.length?`${candidates.length} eligible`:'No eligible KS200 / HS220 KLAP devices'):'Reconciliation required');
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
  if(!confirm(`Ask the Hubitat Parent to install ${label||row.name||row.alias||'this Kasa device'} (${dni})? This creates the model-specific child device but sends no physical ON/OFF command.`))return;
  workflowBusy=true;
  $('installButton').disabled=true;
  renderDiscovery();
  $('installMessage').textContent='Sending installation request to NAS API, which will forward it to the Hubitat Parent…';
  let installationSucceeded=false;
  try{
    const result=await api('/api/hubitat/devices/install',{method:'POST',body:JSON.stringify({dni,label})});
    if(!result.ok)throw new Error(result.message||`Parent rejected installation (${result.status||'unknown status'}).`);
    installationSucceeded=true;
    $('installMessage').textContent='Child created. Running the Console Hubitat Ownership reconciliation…';
    // Reuse the exact ownership task used by Monitoring & Diagnostics. This
    // invokes the same Parent reconcile endpoint and waits for its terminal status.
    await runOwnershipTask();
    // Pull the completed Parent ownership snapshot into NAS, then refresh the
    // shared Console inventory and installation eligibility from the NAS snapshot.
    await refreshParent();
    await refresh();
    renderInventory();
    $('installMessage').textContent='Installation complete. Hubitat ownership reconciled and Device Inventory refreshed.';
    navigate('installation');
  }catch(err){
    console.error('Kasa device installation workflow failed:',err);
    if(installationSucceeded){
      $('installMessage').textContent=`Child was created, but Hubitat ownership reconciliation or inventory refresh failed: ${err.message}. Run Hubitat Ownership from Monitoring & Diagnostics to update inventory.`;
      await refreshParent().catch(()=>{});
      await refresh().catch(()=>{});
      renderInventory();
    }else{
      $('installMessage').textContent=`Installation failed: ${err.message}`;
      await refreshParent().catch(()=>{});
      await refresh().catch(()=>{});
    }
  }finally{
    workflowBusy=false;
    renderDiscovery();
    renderInventory();
    renderInstallation();
  }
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


async function runDiagnosticTask(task){
  if(workflowBusy)return;
  if(task!=='discovery'&&(!model?.hubitatConfig?.configured||model?.hubitat?.status!=='CONNECTED')){
    setText('diagnosticWorkflowMessage','Connect and verify the Hubitat Parent in Settings before running authentication or ownership reconciliation.');
    return;
  }
  if(task==='authentication'&&!confirm('Run KLAP authentication on the NAS for discovered Kasa devices? Credentials remain stored in Hubitat Parent. No device-control commands will be sent.'))return;
  if(task==='ownership'&&!confirm('Reconcile Hubitat ownership for discovered Kasa devices? This is a read-only comparison; it does not create or modify devices.'))return;
  workflowBusy=true;
  ['discoverButton','inventoryDiscoverButton','refreshDiscoveryButton','diagnosticDiscoverButton','diagnosticAuthButton','diagnosticOwnershipButton'].forEach(id=>{if($(id))$(id).disabled=true;});
  const message=$('diagnosticWorkflowMessage');
  try{
    if(task==='discovery'){
      if(message)message.textContent='Running network discovery…';
      await runDiscoveryTask(false);
      if(message)message.textContent='Network discovery completed.';
    }else if(task==='authentication'){
      if(message)message.textContent='Running KLAP authentication…';
      const result=await runAuthenticationTask();
      if(message)message.textContent=result.message||'KLAP authentication completed. Review per-device results in Device Inventory.';
    }else{
      if(message)message.textContent='Reconciling Hubitat ownership…';
      await runOwnershipTask();
      if(message)message.textContent='Hubitat ownership reconciliation completed.';
    }
  }catch(err){
    console.error(`[Kasa Console] Diagnostic ${task} failed:`,err);
    if(message)message.textContent=`${task} failed: ${err.message}`;
  }finally{
    workflowBusy=false;
    await refreshParent().catch(err=>console.warn('Diagnostic Parent refresh failed:',err));
    await refresh().catch(err=>console.warn('Diagnostic snapshot refresh failed:',err));
    renderDiscovery();renderInventory();
    ['diagnosticDiscoverButton','diagnosticAuthButton','diagnosticOwnershipButton'].forEach(id=>{if($(id))$(id).disabled=false;});
  }
}
$('diagnosticDiscoverButton').addEventListener('click',()=>runDiagnosticTask('discovery'));
$('diagnosticAuthButton').addEventListener('click',()=>runDiagnosticTask('authentication'));
$('diagnosticOwnershipButton').addEventListener('click',()=>runDiagnosticTask('ownership'));

