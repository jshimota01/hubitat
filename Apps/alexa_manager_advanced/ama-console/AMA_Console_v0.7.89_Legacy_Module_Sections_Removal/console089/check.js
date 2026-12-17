

// All Console version displays read from the single release source.
(function applyConsoleReleaseVersion(){
 const version=window.AMA_CONSOLE_RELEASE?.version;
 if(!version) return;
 document.title=`Alexa Manager Advanced — Console v${version}`;
 const footer=document.getElementById("consoleVersion");
 if(footer) footer.textContent=`AMA Console · v${version}`;
})();

const pages=[...document.querySelectorAll('.workspace')];
function go(id){document.querySelectorAll('.nav button').forEach(b=>b.classList.toggle('active',b.dataset.page===id));pages.forEach(p=>p.classList.toggle('active',p.id===id));window.scrollTo({top:0,behavior:'smooth'});}
let previousPage='control';let savedDisplayMode='light';let displayModeDraft='light';let savedTimeFormat='us-short';let timeFormatDraft='us-short';
function effectiveTheme(mode){if(mode==='system')return window.matchMedia&&window.matchMedia('(prefers-color-scheme: dark)').matches?'dark':'light';return mode;}
function applyDisplayMode(mode){document.body.dataset.theme=effectiveTheme(mode);}
function loadDisplayMode(){try{savedDisplayMode=localStorage.getItem('amaConsoleDisplayMode')||'light';savedTimeFormat=localStorage.getItem('amaConsoleTimeFormat')||'us-short';}catch(e){savedDisplayMode='light';savedTimeFormat='us-short';}displayModeDraft=savedDisplayMode;timeFormatDraft=savedTimeFormat;applyDisplayMode(savedDisplayMode);}
function openSettings(){const active=document.querySelector('.workspace.active');if(active&&active.id!=='settings')previousPage=active.id;displayModeDraft=savedDisplayMode;timeFormatDraft=savedTimeFormat;document.getElementById('displayMode').value=displayModeDraft;document.getElementById('timeFormat').value=timeFormatDraft;document.getElementById('settingsSaveState').textContent='Saved preferences loaded.';go('settings');loadSecurityInventory();}
async function loadSecurityInventory(){
 const credentialRows=document.getElementById('securityCredentialRows');const envRows=document.getElementById('securityEnvironmentRows');const endpointRows=document.getElementById('securityEndpointRows');const persistenceRows=document.getElementById('securityPersistenceRows');const updated=document.getElementById('securityInventoryUpdated');
 if(!credentialRows||!endpointRows||!persistenceRows)return;
 credentialRows.innerHTML='<tr><td colspan="5" class="type">Loading actual configuration values…</td></tr>';
 try{
  const data=await apiRequest('/v1/console/security-inventory');
  data.credentials=[...(data.credentials||[]),{name:'Console API base URL',source:'AMA_API_BASE in index.html',purpose:'Browser-to-NAS API destination.',location:'Console source: index.html',value:AMA_API_BASE,futureAction:'Update this source constant if the NAS API address changes.'},{name:'Console API key',source:'AMA_API_KEY in index.html',purpose:'Bearer key used by Console API requests.',location:'Console source: index.html',value:AMA_API_KEY,futureAction:'Keep synchronized with AMA_API_KEY in NAS .env and Hubitat Parent.'},{name:'Console Influx token copy',source:'AMA_INFLUX_TOKEN in index.html',purpose:'Value shown in Health and kept visible during development.',location:'Console source: index.html',value:AMA_INFLUX_TOKEN,futureAction:'Keep synchronized with INFLUX_TOKEN or remove duplicate during production lockdown.'}];
  credentialRows.innerHTML=(data.credentials||[]).map(item=>`<tr><td><strong>${esc(item.name)}</strong><br><code>${esc(item.source)}</code></td><td>${esc(item.purpose)}${item.note?`<br><span class="sub">${esc(item.note)}</span>`:''}</td><td>${esc(item.location)}</td><td><pre style="white-space:pre-wrap;overflow-wrap:anywhere;margin:0;max-width:520px">${esc(item.value||'(not configured / not present)')}</pre></td><td>${esc(item.futureAction)}</td></tr>`).join('')||'<tr><td colspan="5">No credential records returned.</td></tr>';
  if(envRows)envRows.innerHTML=(data.environment||[]).map(item=>`<tr><td><code>${esc(item.name)}</code></td><td><pre style="white-space:pre-wrap;overflow-wrap:anywhere;margin:0">${esc(item.value||'(empty)')}</pre></td><td>${item.configured?'<span class="status ok">SET</span>':'<span class="status warn">EMPTY</span>'}</td></tr>`).join('');
  endpointRows.innerHTML=(data.endpoints||[]).map(item=>`<tr><td><strong>${esc(item.name)}</strong></td><td><code>${esc(item.setting)}</code><br><span class="sub">${esc(item.location)}</span></td><td><code>${esc(item.value)}</code></td><td>${esc(item.purpose)}</td></tr>`).join('')||'<tr><td colspan="4">No endpoints returned.</td></tr>';
  persistenceRows.innerHTML=(data.persistence||[]).map(item=>`<div class="detailbox"><label>${esc(item.name)}</label><strong>${esc(item.location)}</strong><p class="sub">${esc(item.purpose)}</p></div>`).join('');
  const stamp=data.generatedAt?formatUsDateTime(data.generatedAt):'just now';updated.textContent=`Live values refreshed · ${stamp}`;
  document.getElementById('securityInventoryNote').textContent=data.note||'Development values are intentionally visible.';
 }catch(error){credentialRows.innerHTML=`<tr><td colspan="5" class="type">Could not load NAS inventory: ${esc(error.message||error)}</td></tr>`;if(envRows)envRows.innerHTML='<tr><td colspan="3">Unavailable</td></tr>';endpointRows.innerHTML='<tr><td colspan="4">Unavailable</td></tr>';persistenceRows.innerHTML='<div class="hint">Unavailable</div>';updated.textContent='Load failed';}
}
function returnFromSettings(){go(previousPage||'control');}
function resetSettingsDraft(){displayModeDraft=savedDisplayMode;document.getElementById('displayMode').value=savedDisplayMode;document.getElementById('timeFormat').value=savedTimeFormat;applyDisplayMode(savedDisplayMode);document.getElementById('settingsSaveState').textContent='Unsaved changes discarded.';}
function saveSettings(){const mode=document.getElementById('displayMode').value;const timeFormat=document.getElementById('timeFormat').value;try{localStorage.setItem('amaConsoleDisplayMode',mode);localStorage.setItem('amaConsoleTimeFormat',timeFormat);savedDisplayMode=mode;displayModeDraft=mode;savedTimeFormat=timeFormat;timeFormatDraft=timeFormat;applyDisplayMode(mode);document.getElementById('settingsSaveState').textContent='Saved in this browser.';renderActivity(consoleSnapshot||{});if(consoleSnapshot){renderHealth(consoleSnapshot);renderPotential(consoleSnapshot);}if(inventoryDomainData.relationships)renderRelationships();toast('Display preferences saved.');}catch(e){document.getElementById('settingsSaveState').textContent='Could not save. Check browser storage settings.';toast('Could not save display preference.');}}
function showControlPanel(panel){go('control');document.querySelectorAll('#controlTabs button').forEach(b=>b.classList.toggle('active',b.dataset.panel===panel));document.querySelectorAll('#control > .panel').forEach(p=>p.classList.toggle('active',p.id===panel));}

document.querySelectorAll('.nav button').forEach(b=>b.addEventListener('click',()=>go(b.dataset.page)));
document.querySelectorAll('#inventoryTabs button').forEach(b=>b.addEventListener('click',()=>{if(['amazon','ama','relationships'].includes(b.dataset.panel))refreshInventoryDomains();}));
setInterval(async()=>{if(document.getElementById('relationships')?.classList.contains('active')){try{const data=await apiRequest('/v1/inventory/relationships');inventoryDomainData.relationships=data.relationships||[];renderRelationships();}catch(_e){}}},15000);
function bindTabs(navId,containerSelector){document.querySelectorAll('#'+navId+' button').forEach(b=>b.addEventListener('click',()=>{document.querySelectorAll('#'+navId+' button').forEach(x=>x.classList.toggle('active',x===b));document.querySelectorAll(containerSelector+' > .panel').forEach(p=>p.classList.toggle('active',p.id===b.dataset.panel));}));}
bindTabs('controlTabs','#control');bindTabs('inventoryTabs','#inventory');bindTabs('intelligenceTabs','#intelligence');bindTabs('operationsTabs','#operations');
function showInventory(which){go('inventory');document.querySelectorAll('#inventoryTabs button').forEach(b=>{b.classList.toggle('active',b.dataset.panel===which)});document.querySelectorAll('#inventory > .panel').forEach(p=>p.classList.toggle('active',p.id===which));if(['amazon','ama','relationships'].includes(which))refreshInventoryDomains();}
function showGuidedOverview(){openManagementStage('discovery');}
function openGuidedStage(stage){openManagementStage(stage);}
function openManagementStage(stage){const normalized=stage==='identity'?'exposure':stage;const ids={discovery:'dmStageDiscovery',preparation:'dmStagePreparation',exposure:'dmStageExposure',approvalExposure:'dmStageApprovalExposure'};Object.entries(ids).forEach(([key,id])=>{const el=document.getElementById(id);if(el)el.open=key===normalized;});if(normalized==='preparation'||normalized==='exposure')renderLifecycleStage(normalized);if(normalized==='approvalExposure')renderExposureNamingReview(currentExposureCandidates);document.getElementById(ids[normalized])?.scrollIntoView({behavior:'smooth',block:'start'});}
function completeManagementStage(stage){saveManagementStage(stage);const next=stage==='discovery'?'preparation':stage==='preparation'?'identity':stage==='identity'?'approvalExposure':null;if(next)openManagementStage(next);}
let stageCompletion={};
function saveManagementStage(stage){const normalized=stage==='identity'?'exposure':stage;const labels={discovery:'Discovery',preparation:'Preparation',exposure:'Identity',approvalExposure:'Approval & Exposure'};if(!Object.prototype.hasOwnProperty.call(labels,normalized))return;stageCompletion={...stageCompletion,[normalized]:new Date().toISOString()};const statusId=normalized==='exposure'?'dmExposureSaveState':normalized==='approvalExposure'?'dmApprovalExposureSaveState':'dm'+normalized.charAt(0).toUpperCase()+normalized.slice(1)+'SaveState';const status=document.getElementById(statusId);if(status)status.textContent='Saving '+labels[normalized]+' completion to NAS…';persistConsoleSetting('amaConsole.stageCompletion.v1',stageCompletion,labels[normalized]+' completion').then(saved=>{if(saved===false){if(status)status.textContent='Could not save '+labels[normalized]+' completion to AMA NAS.';return;}if(status)status.textContent=labels[normalized]+' completion saved to AMA NAS.';toast(labels[normalized]+' completion saved.');});}
let preparationPageState={page:1,pageSize:10};let preparationInventoryPageState={page:1,pageSize:10};let preparationTypePageState={page:1,pageSize:10};let preparationCompatibilityPageState={page:1,pageSize:5};let preparationSort={classification:{key:'name',dir:'asc'},type:{key:'name',dir:'asc'},inventory:{key:'name',dir:'asc'}};
function preparationAssignmentSearchChanged(){preparationPageState.page=1;renderLifecycleStage('preparation');}
function preparationTypeSearchChanged(){preparationTypePageState.page=1;renderLifecycleStage('preparation');}
function sortPreparation(kind,key){const st=preparationSort[kind];if(st.key===key)st.dir=st.dir==='asc'?'desc':'asc';else{st.key=key;st.dir='asc';}if(kind==='classification')preparationPageState.page=1;else preparationTypePageState.page=1;renderLifecycleStage('preparation');}
function sortPreparationInventory(key){const st=preparationSort.inventory;if(st.key===key)st.dir=st.dir==='asc'?'desc':'asc';else{st.key=key;st.dir='asc';}preparationInventoryPageState.page=1;renderLifecycleStage('preparation');}
function prepSortValue(item,key){const d=item.d||{},a=assignmentFor(item);if(key==='name')return String(d.hubitatLabel||d.hubitatName||item.id);if(key==='driver')return String(d.driverType||'');if(key==='capabilities')return (d.capabilities||[]).join(', ');if(key==='classification')return a.classification;if(key==='primary')return a.primary;if(key==='status'){const r=item.record||{};return String(r.readinessStatus||r.preparationStatus||(hasPreparationManagement(item)?'RECORDED':'NOT REVIEWED'));}return ''; }
function prepSorted(items,kind){const st=preparationSort[kind];return [...items].sort((a,b)=>prepSortValue(a,st.key).localeCompare(prepSortValue(b,st.key),undefined,{numeric:true,sensitivity:'base'})*(st.dir==='asc'?1:-1));}
function prepUpdateSortIndicators(){for(const [kind,prefix,map] of [['classification','prepClassSort',{name:'Name',driver:'Driver',capabilities:'Capabilities',classification:'Classification'}],['type','prepTypeSort',{name:'Name',driver:'Driver',capabilities:'Capabilities',primary:'Primary'}],['inventory','prepInvSort',{name:'Name',capabilities:'Capabilities',classification:'Classification',primary:'Primary',status:'Status'}]]){const st=preparationSort[kind];for(const [key,suffix] of Object.entries(map)){const el=document.getElementById(prefix+suffix);if(el)el.textContent=st.key===key?(st.dir==='asc'?'↑':'↓'):'↕';}}}
function setPreparationPageSize(v){preparationPageState.pageSize=Number(v)||10;preparationPageState.page=1;renderLifecycleStage('preparation');}
function setPreparationTypePageSize(v){preparationTypePageState.pageSize=Number(v)||10;preparationTypePageState.page=1;renderLifecycleStage('preparation');}
function changePreparationTypePage(d){preparationTypePageState.page=Math.max(1,preparationTypePageState.page+d);renderLifecycleStage('preparation');}
function changePreparationPage(d){preparationPageState.page=Math.max(1,preparationPageState.page+d);renderLifecycleStage('preparation');}
function setPreparationInventoryPageSize(v){preparationInventoryPageState.pageSize=Number(v)||10;preparationInventoryPageState.page=1;renderLifecycleStage('preparation');}
function changePreparationInventoryPage(d){preparationInventoryPageState.page=Math.max(1,preparationInventoryPageState.page+d);renderLifecycleStage('preparation');}
const AMA_CAPABILITY_REVIEW_RULES = [
 {key:'switch',match:['switch'],label:'Switch',alexa:'Alexa.PowerController',level:'supported',note:'AMA supports Alexa on/off commands and can return the current power state when Alexa asks.'},
 {key:'contact',match:['contactsensor','contact'],label:'Contact Sensor',alexa:'Alexa.ContactSensor',level:'notFullySupported',note:'Contact Sensor event delivery requires the Alexa Event Gateway credentials and customer permission grant to be configured on the NAS.'},
 {key:'motion',match:['motionsensor'],label:'Motion Sensor',alexa:'Alexa.MotionSensor',level:'notFullySupported',note:'The Motion Sensor Alexa function is not yet fully implemented in AMA. It is not ready to proceed to Identity.'},
 {key:'temperature',match:['temperaturemeasurement','temperaturesensor'],label:'Temperature Measurement',alexa:'Alexa.TemperatureSensor',level:'notFullySupported',note:'The Temperature Sensor Alexa function is not yet fully implemented in AMA. It is not ready for Exposure; the device must also provide a valid temperature unit.'},
 {key:'humidity',match:['relativehumiditymeasurement','humiditymeasurement'],label:'Humidity Measurement',alexa:'Alexa.HumiditySensor',level:'notFullySupported',note:'The Humidity Sensor Alexa function is not yet fully implemented in AMA. It is not ready to proceed to Identity.'},
 {key:'brightness',match:['switchlevel'],label:'Switch Level / Dimming',alexa:'Alexa.BrightnessController',level:'notImplemented',note:'The Alexa brightness function is identified, but this AMA build does not support dimming yet.'},
 {key:'color',match:['colorcontrol'],label:'Color Control',alexa:'Alexa.ColorController',level:'notImplemented',note:'The Alexa color function is identified, but this AMA build does not support color control yet.'},
 {key:'colorTemperature',match:['colortemperature'],label:'Color Temperature',alexa:'Alexa.ColorTemperatureController',level:'notImplemented',note:'The Alexa color-temperature function is identified, but this AMA build does not support it yet.'},
 {key:'thermostat',match:['thermostat'],label:'Thermostat',alexa:'Alexa.ThermostatController',level:'notImplemented',note:'The Alexa thermostat function is identified, but this AMA build does not support thermostat control yet.'},
 {key:'lock',match:['lock'],label:'Lock',alexa:'Alexa.LockController',level:'notImplemented',note:'The Alexa lock function is identified, but this AMA build does not support lock control yet.'},
 {key:'shade',match:['windowshade','windowcovering'],label:'Window Covering',alexa:'Not assigned in AMA',level:'noMapping',note:'AMA has not selected the Alexa interface for this capability; device position and movement semantics need a design decision.'},
 {key:'fan',match:['fancontrol'],label:'Fan Control',alexa:'Not assigned in AMA',level:'noMapping',note:'AMA has not selected the Alexa interface for this capability; speed and mode semantics need a design decision.'},
 {key:'button',match:['pushablebutton','holdablebutton','doubletapablebutton'],label:'Button Events',alexa:'Alexa.SimpleEventSource (identified in the Console catalog)',level:'notImplemented',note:'The Alexa button-event function is identified, but this AMA build does not support button events yet.'},
 {key:'illuminance',match:['illuminancemeasurement'],label:'Illuminance Measurement',alexa:'No AMA Alexa equivalent assigned',level:'noMapping',note:'AMA has not established an Alexa interface mapping or NAS adapter for illuminance.'},
 {key:'presence',match:['presence','presencesensor','occupancysensor'],label:'Presence / Occupancy',alexa:'No AMA Alexa equivalent assigned',level:'noMapping',note:'AMA has not assigned an Alexa interface or NAS adapter for this capability.'},
 {key:'water',match:['watersensor','leaksensor','water'],label:'Water / Leak Detection',alexa:'No AMA Alexa equivalent assigned',level:'noMapping',note:'AMA has not assigned an Alexa interface or NAS adapter for this capability.'},
 {key:'smoke',match:['smokesensor','smokedetector','carbonmonoxidesensor','cosensor'],label:'Smoke / CO Detection',alexa:'No AMA Alexa equivalent assigned',level:'noMapping',note:'AMA has not assigned an Alexa interface or NAS adapter for this capability.'},
 {key:'garageDoor',match:['garagedoorcontrol','doorcontrol'],label:'Garage Door Control',alexa:'No AMA Alexa equivalent assigned',level:'noMapping',note:'AMA has not assigned an Alexa interface or NAS adapter for this capability.'},
 {key:'media',match:['musicplayer','mediaplayer','playback'],label:'Media Playback',alexa:'No AMA Alexa equivalent assigned',level:'noMapping',note:'AMA has not assigned an Alexa interface or NAS adapter for this capability.'}
];
const AMA_IDENTITY_ONLY_CAPS = new Set(['bulb','light']);
const AMA_CAPABILITY_LABELS = {
 switch:'Switch',contactsensor:'Contact Sensor',contact:'Contact Sensor',motionsensor:'Motion Sensor',temperaturemeasurement:'Temperature Measurement',temperaturesensor:'Temperature Sensor',
 relativehumiditymeasurement:'Relative Humidity Measurement',humiditymeasurement:'Humidity Measurement',switchlevel:'Switch Level',colorcontrol:'Color Control',colortemperature:'Color Temperature',
 thermostat:'Thermostat',lock:'Lock',windowshade:'Window Shade',windowcovering:'Window Covering',fancontrol:'Fan Control',pushablebutton:'Pushable Button',holdablebutton:'Holdable Button',
 doubletapablebutton:'Double Tapable Button',illuminancemeasurement:'Illuminance Measurement',bulb:'Bulb',light:'Light'
};
const PRIMARY_TYPE_FUNCTIONS = {
 'Appliance':['switch'], 'Outlet / Plug':['switch'], 'Switch':['switch'], 'Switch - Relay':['switch'],
 'Contact Sensor':['contact'], 'Motion Sensor':['motion'], 'Temperature Sensor':['temperature'], 'Humidity Sensor':['humidity'], 'Illuminance Sensor':['illuminance'],
 'Dimmer':['brightness'], 'Light - Dimmable':['brightness'], 'Light - Color Temperature (CT)':['colorTemperature'], 'Light - RGBW / Color':['color'],
 'Thermostat':['thermostat'], 'Lock':['lock'], 'Fan':['fan'], 'Window Covering':['shade'], 'Button':['button'],
 'Presence Sensor':['presence'], 'Water / Leak Sensor':['water'], 'Smoke / CO Sensor':['smoke'], 'Garage Door':['garageDoor'], 'Garage Door Opener':['garageDoor'], 'Media Player':['media']
};
function compatibilityToken(value){return String(value??'').toLowerCase().replace(/[^a-z0-9]/g,'');}
function compatibilityStringList(value){return Array.isArray(value)?value.map(x=>String(x)):[];}
function contactEventReportingAssessment(){
 if(alexaEventGatewayStatus.available!==true)return {level:'notFullySupported',note:'AMA cannot currently verify its Alexa Event Gateway configuration. Confirm that the NAS and its event-status service are reachable.'};
 if(alexaEventGatewayStatus.configured!==true)return {level:'notFullySupported',note:'The NAS is missing the Alexa Event Messaging Client ID and Client Secret. Add ALEXA_EVENT_CLIENT_ID and ALEXA_EVENT_CLIENT_SECRET from the AMA skill Permissions page to the existing NAS .env.'};
 if(alexaEventGatewayStatus.permissionGrantStored!==true)return {level:'notFullySupported',note:'Alexa has not yet granted AMA permission to send events. Enable Send Alexa Events in the Alexa Developer Console, then re-enable the AMA skill in the Alexa app to generate the authorization grant.'};
 return {level:'supported',note:'Contact Sensor is fully implemented: AMA can return current open/closed state and proactively notify Alexa when contact changes. Event Gateway authorization is stored on the NAS.'};
}
function capabilityReviewRule(key){const rule=AMA_CAPABILITY_REVIEW_RULES.find(item=>item.key===key);if(!rule)return null;return key==='contact'?{...rule,...contactEventReportingAssessment()}:rule;}
function compatibilityRuleForCapability(capability){
 const token=compatibilityToken(capability);
 if(AMA_IDENTITY_ONLY_CAPS.has(token))return {key:'identity-'+token,match:[token],label:AMA_CAPABILITY_LABELS[token]||String(capability),alexa:'Identity marker only — no separate Alexa interface',level:'identity',note:'This Hubitat declaration identifies a device family; it does not represent a separate function to expose.'};
 const rule=AMA_CAPABILITY_REVIEW_RULES.find(item=>item.match.includes(token));
 return rule?capabilityReviewRule(rule.key):{key:'unmapped-'+token,match:[token],label:AMA_CAPABILITY_LABELS[token]||String(capability),alexa:'No AMA Alexa equivalent assigned',level:'noMapping',note:'This Hubitat capability is present in the inventory, but AMA has not defined an Alexa interface or NAS adapter for it.'};
}
function compatibilityCapabilityList(item){return compatibilityStringList(item?.d?.capabilities);}
function primaryFunctionRules(item){const assignment=assignmentFor(item);const keys=PRIMARY_TYPE_FUNCTIONS[assignment.primary]||[];return keys.map(capabilityReviewRule).filter(Boolean);}
function compatibilityFingerprint(item){const caps=compatibilityCapabilityList(item).map(compatibilityToken).sort();return JSON.stringify({primary:assignmentFor(item).primary,capabilities:caps});}
function compatibilityReviewRecord(item){
 const stored=DEVICE_COMPATIBILITY_REVIEWS[String(item.id)];
 if(!stored||stored.fingerprint!==compatibilityFingerprint(item))return {fingerprint:compatibilityFingerprint(item),primaryReviewed:false,updatedAt:null,stale:Boolean(stored)};
 const record={...stored,stale:false};
 // Older releases stored manual PASS/FAIL values. They are obsolete: support status is automatic.
 delete record.primaryResult;
 delete record.functionResults;
 return record;
}
function findPreparationItem(deviceId){return (inventoryState.potential.items||[]).find(item=>String(item.id)===String(deviceId));}
async function saveCompatibilityReview(deviceId,mutator,label){
 const item=findPreparationItem(deviceId);if(!item)return false;
 const current=compatibilityReviewRecord(item);mutator(current);current.fingerprint=compatibilityFingerprint(item);current.updatedAt=new Date().toISOString();delete current.stale;
 DEVICE_COMPATIBILITY_REVIEWS={...DEVICE_COMPATIBILITY_REVIEWS,[String(deviceId)]:current};
 const saved=await persistConsoleSetting(DEVICE_COMPATIBILITY_REVIEWS_KEY,DEVICE_COMPATIBILITY_REVIEWS,'Functionality review results');
 if(saved!==false){renderLifecycleStage('preparation');toast(label+' saved to AMA NAS.');return true;}
 toast('Could not save '+label.toLowerCase()+' to AMA NAS.');return false;
}
function setPrimaryFunctionReviewed(deviceId,checked){saveCompatibilityReview(deviceId,record=>{record.primaryReviewed=checked===true;},checked?'Primary assignment Reviewed':'Primary assignment review cleared');}
function compatibilitySupportLabel(level){return ({supported:'SUPPORTED',notFullySupported:'NOT YET FULLY SUPPORTED',notImplemented:'NOT YET FULLY SUPPORTED',noMapping:'NO ALEXA MATCH IDENTIFIED',identity:'IDENTITY ONLY'})[level]||'NO ALEXA MATCH IDENTIFIED';}
function compatibilitySupportPill(level){const label=compatibilitySupportLabel(level);const cls=level==='supported'?'ok':level==='identity'?'neutral':'warn';return `<span class="status ${cls}">${label}</span>`;}
function primaryCapabilityAssessment(item){
 const assignment=assignmentFor(item),rules=primaryFunctionRules(item),caps=compatibilityCapabilityList(item),tokens=caps.map(compatibilityToken);
 if(!rules.length)return {assignment,rules:[],present:false,level:'noMapping',alexa:'No AMA Alexa mapping assigned',expected:'No functional capability mapping is defined for this Primary Device Type.',reason:`Primary Device Type “${assignment.primary}” has no function mapping in the current AMA review catalog.`};
 const found=rules.filter(rule=>rule.match.some(token=>tokens.includes(token)));
 if(!found.length){const expected=rules.map(rule=>rule.label).join(' / ');return {assignment,rules,present:false,level:'missing',alexa:rules.map(rule=>rule.alexa).join(' / '),expected,reason:`Primary Device Type “${assignment.primary}” expects Hubitat capability ${expected}, but that capability is not reported for this device.`};}
 const levels=found.map(rule=>rule.level);
 const level=levels.includes('notImplemented')||levels.includes('notFullySupported')?'notFullySupported':levels.includes('noMapping')?'noMapping':levels.includes('supported')?'supported':'identity';
 return {assignment,rules:found,present:true,level,alexa:found.map(rule=>rule.alexa).join(' + '),expected:found.map(rule=>rule.label).join(' + '),reason:found.map(rule=>rule.note).join(' ')};
}
function otherCapabilityAssessments(item){
 const primaryRules=primaryFunctionRules(item),primaryTokens=new Set(primaryRules.flatMap(rule=>rule.match));
 return compatibilityCapabilityList(item).filter(cap=>!primaryTokens.has(compatibilityToken(cap))).map(cap=>({cap,token:compatibilityToken(cap),rule:compatibilityRuleForCapability(cap)}));
}
function readinessAssessment(item){
 const primary=primaryCapabilityAssessment(item),review=compatibilityReviewRecord(item),others=otherCapabilityAssessments(item),reasons=[],blockers=[],limitations=[];
 if(primary.level==='missing')blockers.push(primary.reason);
 else if(primary.level==='notImplemented'||primary.level==='notFullySupported')blockers.push(`The primary Alexa function ${primary.alexa} is NOT YET FULLY SUPPORTED by this AMA build. It cannot proceed to Exposure until implementation is complete.`);
 else if(primary.level==='noMapping')blockers.push(primary.reason);

 if(!review.primaryReviewed)reasons.push('The Primary Device Type has not been visually reviewed and confirmed as the best fit.');
 others.forEach(({cap,token,rule})=>{
  if(rule.level==='identity')return;
  if(rule.level==='notFullySupported'||rule.level==='notImplemented')limitations.push(`${cap} → ${rule.alexa}: NOT YET FULLY SUPPORTED by the current AMA build. This additional function cannot be offered to Alexa yet.`);
  else if(rule.level==='noMapping')limitations.push(`${cap}: NO ALEXA MATCH IDENTIFIED for this Hubitat capability.`);
 });
 let readiness;
 if(blockers.length)readiness='BLOCKED';
 else if(reasons.length)readiness='NEEDS REVIEW';
 else if(limitations.length)readiness='READY WITH LIMITATIONS';
 else readiness='READY';
 let action='Preparation is complete. This device can continue to Identity; no endpoint has been created yet.';
 if(readiness==='BLOCKED')action='The primary function cannot proceed to Exposure. Correct the Primary Device Type or wait for AMA support, then review again.';
 else if(readiness==='NEEDS REVIEW')action='Complete the outstanding human review items listed here. Then reassess preparation readiness.';
 else if(readiness==='READY WITH LIMITATIONS')action='Preparation is complete with the listed limitations acknowledged. You may continue to Identity and review the device name and voice implications there.';
 return {readiness,reasons:[...blockers,...reasons],limitations,action,primary,review,others,assignment:primary.assignment};
}
function preparationCompatibilitySearchChanged(){preparationCompatibilityPageState.page=1;renderLifecycleStage('preparation');}
function setPreparationCompatibilityPageSize(value){preparationCompatibilityPageState.pageSize=Number(value)||10;preparationCompatibilityPageState.page=1;renderLifecycleStage('preparation');}
function changePreparationCompatibilityPage(delta){preparationCompatibilityPageState.page=Math.max(1,preparationCompatibilityPageState.page+delta);renderLifecycleStage('preparation');}
function renderPreparationCompatibilityReview(rows){
 const body=document.getElementById('preparationCompatibilityRows');if(!body)return;
 const q=(document.getElementById('preparationCompatibilitySearch')?.value||'').trim().toLowerCase();
 const assessed=(rows||[]).map(item=>({item,primary:primaryCapabilityAssessment(item),others:otherCapabilityAssessments(item),review:compatibilityReviewRecord(item)}));
 const filtered=assessed.filter(({item,primary,others})=>{const d=item.d||{},a=assignmentFor(item);const text=[item.id,d.hubitatName,d.hubitatLabel,d.driverType,a.classification,a.primary,compatibilityCapabilityList(item).join(' '),primary.alexa,others.map(x=>x.rule.alexa).join(' ')].join(' ').toLowerCase();return text.includes(q);});
 const counts={supported:0,notFullySupported:0,notImplemented:0,noMapping:0,missing:0};let extraCount=0;
 assessed.forEach(({primary,others})=>{if(counts[primary.level]!=null)counts[primary.level]++;extraCount+=others.filter(x=>x.rule.level!=='identity').length;});
 const summary=document.getElementById('preparationCompatibilitySummary');if(summary)summary.textContent=`${filtered.length} of ${rows.length} devices shown · ${extraCount} additional function declarations`;
 const countEl=document.getElementById('preparationCompatibilityCounts');if(countEl)countEl.textContent=`${counts.supported} primary fully supported · ${counts.notFullySupported+counts.notImplemented+counts.missing} primary not yet fully supported or missing · ${counts.noMapping} primary without an Alexa match`;
 const stageSummary=document.getElementById('preparationCompatibilityStageSummary');if(stageSummary)stageSummary.textContent=`${rows.length} Step 2B devices · ${rows.filter(item=>compatibilityReviewRecord(item).primaryReviewed===true).length} human-reviewed primary assignments`;
 const state=preparationCompatibilityPageState,pages=Math.max(1,Math.ceil(filtered.length/state.pageSize));state.page=Math.min(state.page,pages);const from=(state.page-1)*state.pageSize,pageRows=filtered.slice(from,from+state.pageSize);
 body.innerHTML=pageRows.length?pageRows.map(({item,primary,others,review})=>{
  const {id,d}=item,a=assignmentFor(item);const deviceName=d.hubitatName||('Hubitat device '+id),label=d.hubitatLabel||'Not labeled',driver=d.driverType||'Unknown driver';
  const primarySupport=primary.level==='missing'?'<span class="status warn">HUBITAT CAPABILITY MISSING</span>':compatibilitySupportPill(primary.level);
  const reviewed=`<label class="compat-reviewed"><input type="checkbox" ${review.primaryReviewed?'checked':''} onchange="setPrimaryFunctionReviewed('${String(id).replace(/[^0-9A-Za-z_-]/g,'')}',this.checked)"><span><strong>Reviewed</strong><small>I visually confirmed this is the best Primary Device Type for this device.</small></span></label>`;
  const primaryCell=`<div class="compat-primary"><strong>${esc(a.primary)}</strong><div class="device-meta">Classification: ${esc(a.classification)}</div>${primarySupport}<div class="device-meta"><strong>Hubitat capability:</strong> ${esc(primary.expected)}</div>${reviewed}</div>`;
  const primaryCheck=`<div class="compat-function"><strong>${esc(primary.alexa)}</strong><div class="device-meta">${esc(primary.reason)}</div>${primarySupport}</div>`;
  const extraHtml=others.length?others.map(({cap,token,rule})=>{
   return `<div class="compat-other-function"><div class="compat-other-head"><strong>${esc(cap)}</strong>${compatibilitySupportPill(rule.level)}</div><div class="device-meta">Alexa equivalent: ${esc(rule.alexa)}</div><div class="device-meta">${esc(rule.note)}</div></div>`;
  }).join(''):'<div class="compat-other-empty">No additional Hubitat capabilities were reported.</div>';
  return `<tr class="compat-device-row" id="compat-device-${esc(id)}"><td><div class="compat-device-identity"><strong>Device Name:</strong> ${esc(deviceName)}<div><strong>Label:</strong> ${esc(label)}</div><div><strong>Driver:</strong> ${esc(driver)}</div><div class="device-meta">Hubitat ID ${esc(id)}</div></div></td><td>${primaryCell}</td><td>${primaryCheck}</td></tr><tr class="compat-other-row"><td colspan="3"><section class="compat-other-section"><h4 class="compat-other-title">Other Hubitat Capabilities &amp; Alexa Compatibility</h4><div class="compat-other-grid">${extraHtml}</div></section></td></tr>`;
 }).join(''):'<tr><td colspan="3" class="type">'+(rows.length?'No devices match this search.':'No final Discovery candidates are available from Step 2B.')+'</td></tr>';
 const pager=document.getElementById('preparationCompatibilityPagination');if(pager)pager.innerHTML=`<div class="pagination-info">Showing ${filtered.length?from+1:0}–${Math.min(from+state.pageSize,filtered.length)} of ${filtered.length}</div><div class="pagination-controls"><label>Rows per page</label><select class="select page-size" onchange="setPreparationCompatibilityPageSize(this.value)">${[5,10,25,50].map(n=>`<option value="${n}" ${state.pageSize===n?'selected':''}>${n}</option>`).join('')}</select><button class="btn page-btn" ${state.page<=1?'disabled':''} onclick="changePreparationCompatibilityPage(-1)">Previous</button><span class="page-number">Page ${state.page} of ${pages}</span><button class="btn page-btn" ${state.page>=pages?'disabled':''} onclick="changePreparationCompatibilityPage(1)">Next</button></div>`;
 renderPreparationReadiness(rows);
}
function openCompatibilityDevice(deviceId){openManagementStage('preparation');const section=document.getElementById('dmPreparationCompatibility');if(section)section.open=true;const row=document.getElementById('compat-device-'+String(deviceId));if(row)row.scrollIntoView({behavior:'smooth',block:'center'});}
function renderPreparationReadiness(rows){
 const body=document.getElementById('preparationReadinessRows');if(!body)return;
 const assessed=(rows||[]).map(item=>({item,assessment:readinessAssessment(item)}));
 const counts={READY:0,'READY WITH LIMITATIONS':0,'NEEDS REVIEW':0,BLOCKED:0};assessed.forEach(x=>counts[x.assessment.readiness]++);
 const summary=document.getElementById('preparationReadinessSummary');if(summary)summary.textContent=`${counts.READY} READY · ${counts['READY WITH LIMITATIONS']} READY WITH LIMITATIONS · ${counts['NEEDS REVIEW']} NEEDS REVIEW · ${counts.BLOCKED} BLOCKED`;
 const stageSummary=document.getElementById('preparationReadinessStageSummary');if(stageSummary)stageSummary.textContent=`${counts.READY} READY · ${counts['READY WITH LIMITATIONS']} WITH LIMITATIONS · ${counts['NEEDS REVIEW']} NEEDS REVIEW · ${counts.BLOCKED} BLOCKED`;
 body.innerHTML=assessed.length?assessed.map(({item,assessment})=>{
  const {id,d}=item,a=assessment.assignment;const kind=assessment.readiness==='READY'?'ok':assessment.readiness==='BLOCKED'?'warn':'neutral';
  const reasonItems=[...assessment.reasons,...(assessment.limitations||[]).map(x=>'Known limitation: '+x)];const reasons=reasonItems.length?`<ul class="compat-readiness-reasons">${reasonItems.map(reason=>`<li>${esc(reason)}</li>`).join('')}</ul>`:'<span class="device-meta">No outstanding review items or known capability limitations.</span>';
  return `<tr><td><strong>${esc(d.hubitatName||('Hubitat device '+id))}</strong><div class="device-meta">Label: ${esc(d.hubitatLabel||'Not labeled')} · Driver: ${esc(d.driverType||'Unknown driver')} · ID ${esc(id)}</div></td><td><div>${esc(a.classification)}</div><strong>${esc(a.primary)}</strong><div class="device-meta">Primary assignment reviewed: ${assessment.review.primaryReviewed?'YES':'NO'}</div></td><td>${statusPill(assessment.readiness,kind)}</td><td>${reasons}</td><td><div class="device-meta">${esc(assessment.action)}</div><button type="button" class="btn page-btn" onclick="openCompatibilityDevice('${String(id).replace(/[^0-9A-Za-z_-]/g,'')}')">Open Step 2C review</button></td></tr>`;
 }).join(''):'<tr><td colspan="5" class="type">No final Discovery candidates are available.</td></tr>';
 const footer=document.getElementById('preparationReadinessFooter');if(footer)footer.textContent=`Based on ${rows.length} final Discovery candidates, their Primary Device Type, Hubitat capability declarations, current AMA support, and saved human decisions. READY and READY WITH LIMITATIONS mean the device has completed Preparation and may move to Identity. Stage 04 Approval and Exposure follow; an Alexa endpoint is not created during Preparation or Identity.`;
}

function exposureDeviceName(item){
 const id=String(item?.id??'');
 const saved=DEVICE_EXPOSURE_NAMES[id];
 if(typeof saved==='string'&&saved.trim())return saved.trim();
 const d=item?.d||{};
 return String(d.hubitatLabel||d.hubitatName||('Hubitat device '+id)).trim();
}
async function saveExposureDeviceName(deviceId,value,input){
 const id=String(deviceId),name=String(value??'').trim();
 if(name.length>128){toast('Alexa Device Name must be 128 characters or fewer.');if(input)input.value=exposureDeviceName(findPreparationItem(id));return false;}
 const previous={...DEVICE_EXPOSURE_NAMES};
 if(name)DEVICE_EXPOSURE_NAMES={...DEVICE_EXPOSURE_NAMES,[id]:name};
 else{DEVICE_EXPOSURE_NAMES={...DEVICE_EXPOSURE_NAMES};delete DEVICE_EXPOSURE_NAMES[id];}
 const saved=await persistConsoleSetting(DEVICE_EXPOSURE_NAMES_KEY,DEVICE_EXPOSURE_NAMES,'Alexa Device Names');
 if(saved===false){DEVICE_EXPOSURE_NAMES=previous;if(input)input.value=exposureDeviceName(findPreparationItem(id));return false;}
 if(input)input.value=exposureDeviceName(findPreparationItem(id));
 const state=document.getElementById('exposureNamingSaveState');if(state)state.textContent='Alexa Device Name saved to AMA NAS.';
 toast('Alexa Device Name saved to AMA NAS.');
 return true;
}
function renderExposureNamingReview(rows){
 const body=document.getElementById('approvalReviewRows');if(!body)return;
 const candidates=Array.isArray(rows)?rows:[];
 const assessed=candidates.map(item=>({item,assessment:readinessAssessment(item)}));
 const summary=document.getElementById('approvalReviewSummary');
 if(!assessed.length){if(summary)summary.textContent='No candidates available';body.innerHTML='<tr><td colspan="4"><div class="stage-empty">No devices currently pass the final Discovery selection. Return to Discovery to review the selected capabilities.</div></td></tr>';return;}
 const reviewLine=(label,value,okay,reason='',severity='warning')=>{const cls=okay?'ok':severity==='hardstop'?'bad':'warn',pill=okay?'Okay':severity==='hardstop'?'Hard Stop':'Warning';return `<div class="final-review-line"><span class="final-review-label">${esc(label)}</span><span class="final-review-value">${esc(value||'Not available')}${reason?`<small>${esc(reason)}</small>`:''}</span><span class="status ${cls} final-review-pill">${pill}</span></div>`;};
 let passCount=0,blockedCount=0;
 body.innerHTML=assessed.map(({item,assessment})=>{
  const {id,d}=item,a=assessment.assignment,safeId=String(id).replace(/[^0-9A-Za-z_-]/g,'');
  const name=exposureDeviceName(item),review=assessment.review;

  // Section 2: preserve each preparation stage as its own independent check.
  const classification=String(a.classification||'').trim();
  const classOkay=!!classification;
  const classReason=classOkay?'Classification is assigned.':'Assign a device Classification in Step 2A.';

  const primaryType=String(a.primary||'').trim();
  const primaryOkay=!!primaryType&&review.primaryReviewed===true;
  const primaryReason=!primaryType?'Assign a Primary Device Type in Step 2B.':!review.primaryReviewed?'Confirm that the Primary Device Type is the best fit in Step 2B.':'Primary Device Type is assigned and reviewed.';

  const primary=assessment.primary,others=assessment.others||[];
  const functionIssues=[];
  if(primary.level!=='supported')functionIssues.push(primary.reason||`Primary function status: ${compatibilitySupportLabel(primary.level)}.`);
  others.forEach(({cap,rule})=>{if(!['supported','identity'].includes(rule.level))functionIssues.push(`${cap}: ${rule.note||compatibilitySupportLabel(rule.level)}.`);});
  const functionalityOkay=functionIssues.length===0;
  const functionalityValue=functionalityOkay?'Primary and additional functions supported':`${functionIssues.length} functionality issue${functionIssues.length===1?'':'s'}`;
  const functionalityReason=functionIssues.join(' ');

  const readiness=assessment.readiness,readinessOkay=readiness==='READY';
  const readinessReason=[...(assessment.reasons||[]),...(assessment.limitations||[])].join(' ')||assessment.action;

  // Section 3: Room / group, exposure, naming, and voice remain distinct.
  const room=roomAssignment(item),roomGroup=namingRoomAndGroup(item);
  const roomValue=room.assigned||'No room assigned',groupValue=roomGroup.group||'No Alexa Group assigned';
  const roomOkay=!!room.assigned&&!!(roomGroup.group&&roomGroup.group!=='No Alexa Group assigned');
  const roomReason=roomOkay?'Room and Alexa Group are assigned.':(!room.assigned?'Assign or confirm the device room in Step 3A.':'Assign an Alexa Group for this room in Step 3A.');

  const exposure=namingExposureFor(item),exposureOkay=exposure.key==='available';
  const nameResult=(namingAnalysisResults||[]).find(x=>String(x.id)===String(id));
  const nameFindings=nameResult?.findings||[],voiceFindings=nameResult?.voiceFindings||[];
  const nameOkay=nameFindings.length===0,voiceOkay=voiceFindings.length===0;
  const nameReason=nameFindings.map(f=>f.text).join(' ')||'No Step 3B naming conflicts detected.';
  const voiceReason=voiceFindings.map(f=>f.text).join(' ')||'No Step 3C voice warnings detected.';

  const checks=[classOkay,primaryOkay,functionalityOkay,readinessOkay,roomOkay,exposureOkay,nameOkay,voiceOkay];
  const allGreen=checks.every(Boolean);
  // Only explicit hard-stop conditions prevent this device from proceeding:
  // unsupported functionality (2C), or an Unavailable exposure status (3A).
  // Other orange warnings remain visible but may be consciously overridden.
  const exposureUnavailable=exposure.key==='echo'||exposure.key==='ama'||/unavailable/i.test(String(exposure.label||''));
  const primaryTypeHardStop=!primaryType||primary.level!=='supported';
  const hardStop=primaryTypeHardStop||exposureUnavailable;
  const canProceed=!hardStop;
  if(allGreen)passCount++;else if(hardStop)blockedCount++;
  const finalLabel=hardStop?'HARD STOP — Cannot Proceed':allGreen?'PASS — Ready for Exposure':'Proceed — Ignore Warnings';
  const finalClass=hardStop?'bad':allGreen?'ok':'warn';
  const finalDetail=hardStop
   ? (primaryTypeHardStop?(!primaryType?'Primary Device Type is not assigned. This device cannot be exposed.':'Primary Device Type is not yet supported for Alexa exposure. This device cannot be exposed.'):`Exposure Status: ${exposure.label}. This device cannot proceed to Exposure.`)
   : allGreen?'All review criteria are satisfied. This device may proceed to Approval.':'Warnings remain. You may consciously accept them as part of the approval decision.';
  const finalLine=`<div class="final-review-decision"><strong>Final Review Decision</strong><span class="status ${finalClass}">${finalLabel}</span><small>${finalDetail}</small></div>`;
  return `<tr><td><strong>${esc(d.hubitatName||('Hubitat device '+id))}</strong><div class="device-meta">Label: ${esc(d.hubitatLabel||'Not labeled')} · ${esc(d.driverType||'Unknown driver')} · ID ${esc(id)}</div></td><td><strong>${esc(a.primary)}</strong><div class="device-meta">${esc(a.classification)}</div></td><td>${finalLine}</td><td><strong>${esc(name||'Not assigned')}</strong></td></tr>`;
 }).join('');
 if(summary)summary.textContent=`${assessed.length} candidates · ${passCount} pass · ${assessed.length-passCount-blockedCount} may proceed with warnings · ${blockedCount} hard stops`;
}
function inferredRoomFromDeviceName(name){
 const value=String(name||'').trim();if(!value)return '';
 const match=value.match(/^(.{2,48}?)\s+(?:[-–—|:]\s*)/);if(match)return match[1].trim();
 // Recognize common room labels only when they form a complete leading phrase.
 const known=[...observedHubitatRooms(),'Master Bedroom','Primary Bedroom','Guest Bedroom','Living Room','Family Room','Dining Room','Great Room','Laundry Room','Utility Room','Office','Bedroom','Bathroom','Kitchen','Garage','Hallway','Entryway','Foyer','Basement','Attic','Patio','Porch','Deck','Nursery','Workshop','Closet'];
 const lower=value.toLowerCase();return known.find(room=>lower.startsWith(room.toLowerCase()+' '))||'';
}
function roomAssignment(item){const id=String(item.id),d=item.d||{},explicit=String(d.roomName||'').trim(),override=String(DEVICE_ROOMS[id]||'').trim(),inferred=inferredRoomFromDeviceName(d.hubitatName||'');return {explicit,override,inferred,assigned:explicit||override||inferred,source:explicit?'Hubitat':override?'AMA reviewed':inferred?'Inferred':'Unassigned'};}
function saveDeviceRoom(id,value,el){const clean=String(value||'').trim();if(clean)DEVICE_ROOMS[String(id)]=clean;else delete DEVICE_ROOMS[String(id)];persistConsoleSetting(DEVICE_ROOMS_KEY,DEVICE_ROOMS,'Hubitat room assignments').then(ok=>{if(ok!==false){const state=document.getElementById('exposureRoomsSaveState');if(state)state.textContent='Room assignments saved to AMA NAS.';renderHubitatRooms();}});}

function amazonGroupRecords(){
 const raw=inventoryDomainData.amazonGroups?.groups?.applianceGroups;
 const rows=Array.isArray(raw)?raw:[];
 // Alexa Group names are the selectable entities. Keep every actual Group;
 // hierarchy is deliberately not used to hide, rename, or decorate choices.
 return rows.map(g=>({id:String(g.groupId||''),name:String(g.name||'').trim(),childIds:Array.isArray(g.childIds)?g.childIds.map(String):[],applianceIds:Array.isArray(g.applianceIds)?g.applianceIds.map(String):[]}))
  .filter(g=>g.id&&g.name)
  .sort((a,b)=>a.name.localeCompare(b.name,undefined,{sensitivity:'base'}));
}
function amazonAssignableGroups(){return amazonGroupRecords();}

function observedHubitatRooms(){const names=new Map();for(const item of (completeInventoryRows||[])){const r=String(item.d?.roomName||'').trim();if(r&&!names.has(r.toLowerCase()))names.set(r.toLowerCase(),r);}return [...names.values()].sort((a,b)=>a.localeCompare(b,undefined,{sensitivity:'base'}));}
function suggestAlexaGroup(room,groups){if(!room)return null;const exact=groups.find(g=>g.name.toLowerCase()===room.toLowerCase());if(exact)return exact;const norm=v=>String(v).toLowerCase().replace(/\b(room|area)\b/g,'').replace(/[^a-z0-9]/g,'');const matches=groups.filter(g=>norm(g.name)===norm(room));return matches.length===1?matches[0]:null;}
function saveDeviceGroupOverride(deviceId,groupId){if(groupId)DEVICE_GROUP_OVERRIDES[String(deviceId)]=String(groupId);else delete DEVICE_GROUP_OVERRIDES[String(deviceId)];persistConsoleSetting(DEVICE_GROUP_OVERRIDES_KEY,DEVICE_GROUP_OVERRIDES,'Per-device Alexa Group overrides').then(ok=>{if(ok!==false){const el=document.getElementById('exposureRoomsSaveState');if(el)el.textContent='Device Alexa Group override saved to AMA NAS.';renderHubitatRooms();renderExposureCandidateRooms(exposureCandidateRows);}});}
function saveRoomGroupMapping(room,groupId){if(groupId)ROOM_GROUP_MAPPINGS[room]=String(groupId);else delete ROOM_GROUP_MAPPINGS[room];persistConsoleSetting(ROOM_GROUP_MAPPINGS_KEY,ROOM_GROUP_MAPPINGS,'Hubitat room to Alexa Group mappings').then(ok=>{if(ok!==false){renderIntelligenceRoomMappings();renderHubitatRooms();renderExposureCandidateRooms(exposureCandidateRows);const el=document.getElementById('exposureRoomsSaveState');if(el)el.textContent='Room-to-group mapping saved to AMA NAS.';}});}
function renderIntelligenceRoomMappings(){
 const body=document.getElementById('intelligenceRoomMapRows');if(!body)return;
 const rooms=observedHubitatRooms(),groups=amazonGroupRecords().slice().sort((a,b)=>a.name.localeCompare(b.name,undefined,{sensitivity:'base'}));
 const summary=document.getElementById('intelligenceRoomMapSummary');if(summary)summary.textContent=`${rooms.length} Hubitat rooms · ${groups.length} Alexa Groups`;
 if(!rooms.length&&!groups.length){body.innerHTML='<div class="type">No Hubitat rooms or Alexa Groups were returned.</div>';return;}
 const usedGroups=new Set(),rows=[];
 rooms.forEach(room=>{
  const suggested=suggestAlexaGroup(room,groups),saved=ROOM_GROUP_MAPPINGS[room],savedExists=groups.some(g=>g.id===saved),selected=savedExists?saved:(suggested?.id||'');
  if(selected)usedGroups.add(selected);
  const options='<option value="">— No Alexa Group assigned —</option>'+groups.map(g=>`<option value="${esc(g.id)}" ${selected===g.id?'selected':''}>${esc(g.name)}</option>`).join('');
  const state=savedExists?'User override':suggested?'Exact name match':'No confident match';
  rows.push({key:'room:'+room,html:`<tr><td><strong>${esc(room)}</strong></td><td><select class="select" style="min-width:150px;width:100%" aria-label="Alexa Group for Hubitat room ${esc(room)}" onchange="saveRoomGroupMapping('${esc(room)}',this.value)">${options}</select></td><td>${statusPill(state,savedExists?'info':suggested?'ok':'warn')}</td></tr>`});
 });
 groups.filter(g=>!usedGroups.has(g.id)).forEach(g=>rows.push({key:'group:'+g.id,html:`<tr class="room-map-unmatched"><td><span class="type">— — —</span></td><td><strong>${esc(g.name)}</strong></td><td>${statusPill('No confident match','warn')}</td></tr>`}));
 const columnCount=3,rowsPerColumn=Math.ceil(rows.length/columnCount),columns=Array.from({length:columnCount},(_,index)=>rows.slice(index*rowsPerColumn,(index+1)*rowsPerColumn));
 body.innerHTML=columns.map(column=>`<div class="tablewrap room-map-column"><table><thead><tr><th>Hubitat Room</th><th>Suggested / Assigned Alexa Group</th><th>Match</th></tr></thead><tbody>${column.map(row=>row.html).join('')||'<tr><td colspan="3" class="type">No additional entries.</td></tr>'}</tbody></table></div>`).join('');
}

function renderHubitatRooms(){
 // The complete Hubitat room / Alexa Group inventory belongs to Intelligence.
 // Device Management Stage 3A is rendered separately from Preparation candidates.
 renderIntelligenceRoomMappings();
}

let exposureCandidateRows=[];
function renderExposureCandidateRooms(rows){
 exposureCandidateRows=Array.isArray(rows)?rows:[];
 const body=document.getElementById('exposureRoomCandidateRows');if(!body)return;
 const groups=amazonAssignableGroups();let assigned=0,needsReview=0;
 const rendered=exposureCandidateRows.map(item=>{
  const id=String(item.id),d=item.d||{},record=item.record||{},a=roomAssignment(item);
  // Only Hubitat-reported or explicitly user-confirmed room assignments are
  // treated as the Hubitat Room. Name-prefix inference is not silently promoted.
  const hubitatRoom=a.explicit||a.override||'';
  const suggested=hubitatRoom?(ROOM_GROUP_MAPPINGS[hubitatRoom]||suggestAlexaGroup(hubitatRoom,groups)?.id||''):'';
  const selected=DEVICE_GROUP_OVERRIDES[id]||suggested;
  if(selected)assigned++;else needsReview++;
  const groupOptions='<option value="">— No Alexa Group assigned —</option>'+groups.map(g=>`<option value="${esc(g.id)}" ${selected===g.id?'selected':''}>${esc(g.name)}</option>`).join('');
  const group=groups.find(g=>g.id===selected),mappingState=DEVICE_GROUP_OVERRIDES[id]?'Device override':selected?(ROOM_GROUP_MAPPINGS[hubitatRoom]?'Room mapping':'Suggested match'):'No confident match';
  const readiness=readinessAssessment(item).readiness,prepStatus=record.readinessStatus||record.preparationStatus||(hasPreparationManagement(item)?'RECORDED':'NOT REVIEWED');
  const name=d.hubitatLabel||d.hubitatName||('Hubitat device '+id);
  return `<tr><td><strong>${esc(name)}</strong><div class="device-meta">Hubitat ID ${esc(id)} · ${esc(d.driverType||'Unknown driver')}</div></td><td class="type">${esc((d.capabilities||[]).join(', ')||'Not reported')}</td><td>${esc(assignmentFor(item).classification||'Unclassified')}</td><td>${esc(assignmentFor(item).primary||inferPrimaryDeviceType(d)||'Other Device')}</td><td>${statusPill(String(prepStatus).replaceAll('_',' '),readiness==='READY'?'ok':readiness==='BLOCKED'?'warn':'neutral')}</td><td>${hubitatRoom?esc(hubitatRoom):'<span class="type">Not assigned</span>'}</td><td><div style="display:flex;flex-direction:column;gap:5px;min-width:180px"><select class="select" aria-label="Alexa Group for ${esc(name)}" onchange="saveDeviceGroupOverride('${esc(id)}',this.value)">${groupOptions}</select><span>${statusPill(mappingState,DEVICE_GROUP_OVERRIDES[id]?'info':selected?'ok':'warn')}</span></div></td></tr>`;
 });
 if(body)body.innerHTML=rendered.length?rendered.join(''):'<tr><td colspan="7" class="type">No devices have progressed from Preparation into the Identity candidate list.</td></tr>';
 const set=(id,value)=>{const el=document.getElementById(id);if(el)el.textContent=String(value);};
 set('exposureRoomCandidateCount',exposureCandidateRows.length);set('exposureRoomAssignedCount',assigned);set('exposureRoomNeedsReviewCount',needsReview);
 set('exposureRoomsSummary',`${exposureCandidateRows.length} candidates · ${assigned} with Alexa Group assignments · ${needsReview} need room review`);
}

let currentExposureCandidates=[];
function namingKey(value){return String(value||'').normalize('NFKD').toLowerCase().replace(/[\u0300-\u036f]/g,'').replace(/&/g,' and ').replace(/[^a-z0-9]+/g,' ').trim().replace(/\s+/g,' ');}
function namingSimilarity(a,b){const x=namingKey(a),y=namingKey(b);if(!x||!y)return 0;if(x===y)return 1;const m=x.length,n=y.length;let prev=Array.from({length:n+1},(_,i)=>i);for(let i=1;i<=m;i++){const cur=[i];for(let j=1;j<=n;j++)cur[j]=Math.min(cur[j-1]+1,prev[j]+1,prev[j-1]+(x[i-1]===y[j-1]?0:1));prev=cur;}return 1-prev[n]/Math.max(m,n);}
function namingAmazonRecords(){return (inventoryDomainData.amazon?.devices||[]).map(d=>({name:String(d.name||d.raw?.friendlyName||d.raw?.displayName||'').trim(),entityId:String(d.entityId||''),source:amazonSourceLabel(d)})).filter(d=>d.name);}
function namingRoomAndGroup(item){const id=String(item.id),a=roomAssignment(item),room=a.explicit||a.override||'',groups=amazonAssignableGroups(),groupId=DEVICE_GROUP_OVERRIDES[id]||(room?(ROOM_GROUP_MAPPINGS[room]||suggestAlexaGroup(room,groups)?.id||''):''),group=groups.find(g=>g.id===groupId);return {room:room||'Unassigned',group:group?.name||'No Alexa Group assigned'};}
let namingAnalysisSort={key:'hubitat',dir:'asc'};
function sortNamingAnalysis(key){if(namingAnalysisSort.key===key)namingAnalysisSort.dir=namingAnalysisSort.dir==='asc'?'desc':'asc';else namingAnalysisSort={key,dir:'asc'};renderNamingAnalysis(currentExposureCandidates);}
function namingExposureFor(item){
 const id=String(item.id),rawExposure=item.exposure,rels=inventoryDomainData.relationships||[];
 const rel=rels.find(r=>String(r.hubitatDeviceId||'')===id)||null;
 const amazon=(inventoryDomainData.amazon?.devices||[]).find(d=>rel&&String(d.entityId||'')===String(rel.amazonEntityId||''))||null;
 const ama=(inventoryDomainData.ama?.devices||[]).find(d=>rel&&String(d.endpointId||'')===String(rel.amaEndpointId||''))||null;
 // Parent per-device exposure observations are objects ({owner, endpoints, ...}),
 // while older child payloads may provide an array. Preserve both shapes.
 const exposureObject=rawExposure&&typeof rawExposure==='object'&&!Array.isArray(rawExposure)?rawExposure:null;
 const observed=Array.isArray(rawExposure)?rawExposure:(Array.isArray(exposureObject?.endpoints)?exposureObject.endpoints:[]);
 const observedName=e=>String(e?.friendlyName||e?.name||e?.displayName||e?.alexaDeviceName||e?.exposedName||'').trim();
 const ownerKey=value=>String(value||'').trim().toUpperCase();
 const observedOwner=ownerKey(exposureObject?.owner);
 const amaObserved=observed.find(e=>ownerKey(e.owner||e.source)==='AMA')|| (observedOwner==='AMA'?exposureObject:null);
 const legacyOwners=new Set(['LEGACY_HUBITAT','LEGACY ECHO SKILL','ECHO SKILL']);
 const legacyObserved=observed.find(e=>legacyOwners.has(ownerKey(e.owner||e.source||e.skillName)))|| (legacyOwners.has(observedOwner)?exposureObject:null);
 const otherObserved=observed.find(e=>ownerKey(e.owner||e.source)&&!['AMA',...legacyOwners].includes(ownerKey(e.owner||e.source)));
 if(ama||amaObserved)return {key:'ama',label:'Unavailable - in use by AMA',kind:'bad',name:String(ama?.friendlyName||observedName(amaObserved)||'').trim(),detail:'Already exposed through AMA; unavailable for a new exposure'};
 if(legacyObserved)return {key:'echo',label:'Unavailable - used by Echo Skill',kind:'bad',name:observedName(legacyObserved)||observedName(observed[0]),detail:'Already exposed through the legacy Hubitat Echo Skill; unavailable for new AMA exposure'};
 if(amazon){const source=amazonSourceLabel(amazon),legacy=source==='Legacy Echo Skill'||/legacy|echo.?skill/i.test(source);return {key:legacy?'echo':'other',label:legacy?'Unavailable - used by Echo Skill':'Already Connected',kind:legacy?'bad':'neutral',name:String(amazon.name||'').trim(),detail:legacy?'Already exposed through the legacy Hubitat Echo Skill; unavailable for new AMA exposure':source+' exposure'};}
 if(otherObserved)return {key:'other',label:'Already Connected',kind:'neutral',name:observedName(otherObserved),detail:String(otherObserved.owner||otherObserved.source||'Other')+' exposure'};
 // When the Parent has no explicit Hubitat↔Amazon relationship yet, use a
 // conservative source-qualified match: the Amazon endpoint must be an exact
 // Hubitat device-name/label match AND its inventory source must identify the
 // legacy Hubitat Echo Skill. A generic name match is never sufficient.
 const d=item.d||{},identityNames=[d.hubitatName,d.hubitatLabel].map(namingKey).filter(Boolean);
 const legacyInventoryMatch=(inventoryDomainData.amazon?.devices||[]).find(endpoint=>{
  const source=amazonSourceLabel(endpoint),endpointName=String(endpoint.name||endpoint.raw?.friendlyName||endpoint.raw?.displayName||'').trim();
  return (source==='Legacy Echo Skill'||/legacy|echo.?skill/i.test(source))&&endpointName&&identityNames.includes(namingKey(endpointName));
 });
 if(legacyInventoryMatch)return {key:'echo',label:'Unavailable - used by Echo Skill',kind:'bad',name:String(legacyInventoryMatch.name||legacyInventoryMatch.raw?.friendlyName||legacyInventoryMatch.raw?.displayName||'').trim(),detail:'Already exposed through the legacy Hubitat Echo Skill; unavailable for new AMA exposure'};
 return {key:'available',label:'Available',kind:'ok',name:'',detail:'No confirmed existing exposure'};
}
function namingProposedValue(item,exposure){
 const id=String(item.id),saved=DEVICE_EXPOSURE_NAMES[id];
 if(typeof saved==='string'&&saved.trim())return saved.trim();
 if(exposure.name)return exposure.name;
 const d=item.d||{};return String(d.hubitatLabel||d.hubitatName||('Hubitat device '+id)).trim();
}
function renderVoiceNamingRuleControls(){const map={voiceRuleTypeName:'typeName',voiceRuleSingularPlural:'singularPlural',voiceRuleSimilarNames:'similarNames',voiceRuleRoomContext:'roomContext'};Object.entries(map).forEach(([id,key])=>{const el=document.getElementById(id);if(el)el.checked=voiceNamingRules[key]!==false;});}
function saveVoiceNamingRules(){const map={voiceRuleTypeName:'typeName',voiceRuleSingularPlural:'singularPlural',voiceRuleSimilarNames:'similarNames',voiceRuleRoomContext:'roomContext'};Object.entries(map).forEach(([id,key])=>{const el=document.getElementById(id);if(el)voiceNamingRules[key]=el.checked;});const state=document.getElementById('voiceNamingRulesSaveState');if(state)state.textContent='Saving Voice Naming Rules to AMA NAS…';persistConsoleSetting(VOICE_NAMING_RULES_KEY,voiceNamingRules,'Voice Naming Rules').then(ok=>{if(state)state.textContent=ok===false?'Could not save Voice Naming Rules.':'Voice Naming Rules saved to AMA NAS.';if(currentExposureCandidates.length)renderNamingAnalysis(currentExposureCandidates);});}
function voiceRoomFor(item){const actual=item?.item||item,id=String(actual?.id??''),assigned=String(DEVICE_ROOMS[id]||'').trim();if(assigned)return assigned;const d=actual?.d||{};return String(d.roomName||d.hubitatRoom||'').trim();}
function voiceTypeTerms(item){const t=primaryDeviceType(item).toLowerCase();if(t.startsWith('light'))return ['light','lights'];if(t==='fan')return ['fan','fans'];if(t.includes('switch'))return ['switch','switches'];if(t.includes('outlet')||t.includes('plug'))return ['outlet','outlets','plug','plugs'];if(t.includes('garage door'))return ['garage door','garage doors'];if(t.includes('contact sensor'))return ['contact sensor','contact sensors'];if(t.includes('motion sensor'))return ['motion sensor','motion sensors'];if(t.includes('thermostat'))return ['thermostat','thermostats'];if(t.includes('lock'))return ['lock','locks'];if(t.includes('sensor'))return ['sensor','sensors'];return [];}
function voiceSingularForm(value){const words=String(value||'').toLowerCase().trim().split(/\s+/);if(!words.length)return '';const last=words[words.length-1];const irregular={switches:'switch',lights:'light',fans:'fan',lamps:'lamp',outlets:'outlet',plugs:'plug',sensors:'sensor',doors:'door',locks:'lock',thermostats:'thermostat'};if(irregular[last])words[words.length-1]=irregular[last];else if(last.length>3&&last.endsWith('ies'))words[words.length-1]=last.slice(0,-3)+'y';else if(last.length>3&&last.endsWith('s')&&!last.endsWith('ss'))words[words.length-1]=last.slice(0,-1);return words.join(' ');}
function evaluateVoiceFindings(item,allNames,amazon){const name=String(item.proposed||'').trim(),findings=[];if(!name)return findings;const normalized=namingKey(name),type=primaryDeviceType(item),terms=voiceTypeTerms(item);if(voiceNamingRules.typeName!==false){const last=normalized.split(' ').pop()||'';if(terms.includes(last)||terms.includes(normalized))findings.push({kind:'type-name',text:`Type vs. name conflict: “${name}” repeats the ${type} device type. Alexa may interpret “${last}” as a generic device command.`});}
 if(voiceNamingRules.singularPlural!==false){const singular=voiceSingularForm(name);const peer=[...allNames.filter(x=>String(x.id)!==String(item.id)).map(x=>({name:x.proposed,source:'another proposed device'})),...amazon.map(x=>({name:x.name,source:'Amazon inventory'}))].find(x=>x.name&&namingKey(x.name)!==normalized&&voiceSingularForm(x.name)===singular);if(peer)findings.push({kind:'singular-plural',text:`Singular/plural collision: “${name}” is easily confused with “${peer.name}” in ${peer.source}.`});}
 if(voiceNamingRules.similarNames!==false){const peer=[...allNames.filter(x=>String(x.id)!==String(item.id)).map(x=>({name:x.proposed,source:'another proposed device'})),...amazon.map(x=>({name:x.name,source:'Amazon inventory'}))].find(x=>x.name&&namingKey(x.name)!==normalized&&namingSimilarity(name,x.name)>=0.82);if(peer)findings.push({kind:'similar',text:`Similar spoken name: “${peer.name}” in ${peer.source} may be difficult for Alexa to distinguish from “${name}”.`});}
 if(voiceNamingRules.roomContext!==false){const room=voiceRoomFor(item),sameType=allNames.filter(x=>String(x.id)!==String(item.id)&&primaryDeviceType(x.item)===type&&x.proposed&&namingKey(x.proposed)===normalized),differentRoom=sameType.some(x=>voiceRoomFor(x.item)&&room&&namingKey(voiceRoomFor(x.item))!==namingKey(room));if(sameType.length&&differentRoom)findings.push({kind:'room',text:`Room context may help: another ${type} device in a different room uses this same name. Consider adding a room distinction to the Alexa name.`});}
 return findings;}
function renderVoiceAnalysis(){const body=document.getElementById('voiceAnalysisRows');if(!body)return;const rows=namingAnalysisResults||[];const warnings=rows.reduce((n,x)=>n+x.voiceFindings.length,0),room=rows.filter(x=>x.voiceFindings.some(f=>f.kind==='room')).length,clear=rows.filter(x=>!x.voiceFindings.length).length;const set=(id,v)=>{const el=document.getElementById(id);if(el)el.textContent=String(v);};set('voiceAnalysisCandidateCount',rows.length);set('voiceAnalysisWarningCount',warnings);set('voiceAnalysisRoomCount',room);set('voiceAnalysisClearCount',clear);const summary=document.getElementById('exposureVoiceSummary');if(summary)summary.textContent=`${rows.length} candidates · ${warnings} voice warnings · ${room} room-context suggestions`;body.innerHTML=rows.length?rows.map(x=>{const findings=x.voiceFindings.length?x.voiceFindings.map(f=>statusPill(f.text,'warn')).join('<div style="height:5px"></div>'):statusPill('No voice flags','ok');return `<tr><td><strong>${esc(x.device||'Not reported')}</strong><div class="device-meta">Hubitat ID ${esc(x.id)}</div></td><td>${esc(primaryDeviceType(x.item))}</td><td>${esc(voiceRoomFor(x.item)||'Not assigned')}</td><td>${esc(x.proposed)}</td><td>${findings}</td></tr>`;}).join(''):'<tr><td colspan="5" class="type">No Step 3B candidates are available.</td></tr>';}
function namingAnalysisSortValue(x,key){if(key==='hubitat')return `${x.device} ${x.label}`;if(key==='exposure')return x.exposure.label;if(key==='proposed')return x.proposed;if(key==='findings')return x.findings.map(f=>f.text).join(' ');return '';}
function renderNamingAnalysis(rows){
 const body=document.getElementById('namingAnalysisRows');if(!body)return;const candidates=Array.isArray(rows)?rows:[],amazon=namingAmazonRecords();
 const names=candidates.map(item=>{const d=item.d||{},exposure=namingExposureFor(item);return {item,id:String(item.id),device:String(d.hubitatName||'').trim(),label:String(d.hubitatLabel||'').trim(),exposure,proposed:namingProposedValue(item,exposure)};});
 const findings=names.map(x=>{const f=[],own=[x.device,x.label].filter(Boolean);for(const value of own){const key=namingKey(value);if(!key)continue;const peers=names.filter(y=>y.id!==x.id&&[y.device,y.label].some(v=>namingKey(v)===key));if(peers.length)f.push({kind:'duplicate',text:`Duplicate Hubitat name: ${value} (${peers.map(p=>p.device||p.label||p.id).join(', ')})`});}
  const comparisons=[];const key=namingKey(x.proposed);if(key)for(const a of amazon){if(namingKey(a.name)===key){comparisons.push({...a,level:'exact'});continue;}const sim=namingSimilarity(x.proposed,a.name);if(sim>=0.82)comparisons.push({...a,level:'similar',similarity:sim});}
  const unique=[...new Map(comparisons.map(a=>[a.entityId||a.name,a])).values()];
  // Naming conflict evaluation is independent of exposure ownership/status.
  // Even when the matching Alexa endpoint belongs to this Hubitat device via
  // the legacy Echo Skill, the proposed name already exists in Amazon inventory.
  const conflicts=unique;
  if(conflicts.some(a=>a.level==='exact'))f.push({kind:'amazon',text:'Proposed name already exists in Amazon inventory'});else if(conflicts.length)f.push({kind:'similar',text:'Proposed name is similar to an Amazon inventory name'});
  if(!x.device)f.push({kind:'missing',text:'Hubitat Device Name is missing'});return {...x,comparisons:unique,findings:f};});
 findings.forEach(x=>{x.voiceFindings=evaluateVoiceFindings(x,names,amazon);});
 // Keep Step 3B Analysis Findings limited to its existing Hubitat/Amazon name checks.
 // Voice-specific warnings are carried separately into Step 3C.
 namingAnalysisResults=findings;
 renderVoiceAnalysis();
 if(currentExposureCandidates&&currentExposureCandidates.length)renderExposureNamingReview(currentExposureCandidates);
 const dupCount=findings.filter(x=>x.findings.some(f=>f.kind==='duplicate')).length,amazonCount=findings.filter(x=>x.findings.some(f=>f.kind==='amazon'||f.kind==='similar')).length,reviewCount=findings.filter(x=>x.findings.length).length;
 const set=(id,v)=>{const el=document.getElementById(id);if(el)el.textContent=String(v);};set('namingAnalysisCandidateCount',candidates.length);set('namingAnalysisDuplicateCount',dupCount);set('namingAnalysisAmazonCount',amazonCount);set('namingAnalysisReviewCount',reviewCount);
 const summary=document.getElementById('exposureNamingAnalysisSummary');if(summary)summary.textContent=`${candidates.length} candidates · ${dupCount} with duplicate Hubitat names · ${amazonCount} proposed-name conflicts · ${reviewCount} need review`;
 const status=document.getElementById('namingAnalysisDataStatus');if(status)status.textContent=inventoryDomainData.amazon?`${amazon.length} Amazon household names compared · cache ${inventoryDomainData.amazon.retrievedAt?formatUsDateTime(inventoryDomainData.amazon.retrievedAt):'not timestamped'}`:'Amazon household inventory unavailable — Hubitat-only checks active';
 const q=namingKey(document.getElementById('namingAnalysisSearch')?.value||'');let filtered=findings.filter(x=>!q||[x.device,x.label,x.exposure.label,x.exposure.detail,x.proposed,...x.findings.map(f=>f.text)].some(v=>namingKey(v).includes(q)));
 const st=namingAnalysisSort;filtered.sort((a,b)=>namingAnalysisSortValue(a,st.key).localeCompare(namingAnalysisSortValue(b,st.key),undefined,{numeric:true,sensitivity:'base'})*(st.dir==='asc'?1:-1));
 for(const key of ['Hubitat','Exposure','Proposed','Findings']){const el=document.getElementById('namingSort'+key);if(el)el.textContent=st.key===key.toLowerCase()?(st.dir==='asc'?'↑':'↓'):'↕';}
 body.innerHTML=filtered.length?filtered.map(x=>{const pills=x.findings.length?x.findings.map(f=>statusPill(f.text,f.kind==='duplicate'||f.kind==='amazon'?'warn':f.kind==='similar'?'neutral':'warn')).join('<div style="height:5px"></div>'):statusPill('No issue detected','ok');const safeId=x.id.replace(/[^0-9A-Za-z_-]/g,'');const existingHint=x.exposure.name?`<div class="device-meta">Existing Alexa name: ${esc(x.exposure.name)}</div>`:'';return `<tr><td><strong>${esc(x.device||'Not reported')}</strong><div class="device-meta">${esc(x.label||'No Hubitat Label')} · Hubitat ID ${esc(x.id)}</div></td><td>${statusPill(x.exposure.label,x.exposure.kind)}<div class="device-meta">${esc(x.exposure.detail)}</div></td><td><input class="search" style="width:100%;min-width:190px" maxlength="128" aria-label="Proposed Alexa Name for ${esc(x.device||x.id)}" value="${esc(x.proposed)}" onchange="saveNamingAnalysisProposedName('${safeId}',this.value,this)">${existingHint}</td><td>${pills}</td></tr>`;}).join(''):'<tr><td colspan="4" class="type">No candidates match this filter.</td></tr>';
}
async function saveNamingAnalysisProposedName(deviceId,value,input){const id=String(deviceId),name=String(value??'').trim();if(name.length>128){toast('Proposed Alexa Name must be 128 characters or fewer.');if(input)input.value=exposureDeviceName(findPreparationItem(id));return false;}const previous={...DEVICE_EXPOSURE_NAMES};if(name)DEVICE_EXPOSURE_NAMES={...DEVICE_EXPOSURE_NAMES,[id]:name};else{DEVICE_EXPOSURE_NAMES={...DEVICE_EXPOSURE_NAMES};delete DEVICE_EXPOSURE_NAMES[id];}const saved=await persistConsoleSetting(DEVICE_EXPOSURE_NAMES_KEY,DEVICE_EXPOSURE_NAMES,'Proposed Alexa Names');if(saved===false){DEVICE_EXPOSURE_NAMES=previous;if(input)input.value=previous[id]||exposureDeviceName(findPreparationItem(id));return false;}renderNamingAnalysis(currentExposureCandidates);renderExposureNamingReview(currentExposureCandidates);const state=document.getElementById('exposureNamingSaveState');if(state)state.textContent='Proposed Alexa Name saved to AMA NAS; carried into Approval.';toast('Proposed Alexa Name saved.');return true;
}

function renderLifecycleStage(stage){
 if(stage==='preparation'){
  const rows=(inventoryState.potential.items||[]).filter(item=>passesSelectionRequirements(item)).filter(item=>passesCapabilitySelection(item)).filter(item=>!isAmaManaged(item));
  const reviewed=rows.filter(item=>compatibilityReviewRecord(item).primaryReviewed===true).length;
  const summary=document.getElementById('dmPreparationSummary');if(summary)summary.textContent=`${rows.length} Discovery candidates · ${reviewed} Primary Device Types human-reviewed`;
  const inventorySummary=document.getElementById('preparationInventorySummary');if(inventorySummary)inventorySummary.textContent=`${rows.length} final Discovery candidates · ${reviewed} Primary Device Types reviewed · ${rows.length-reviewed} awaiting review`;
  const q=(document.getElementById('preparationAssignmentSearch')?.value||'').toLowerCase();
  const tq=(document.getElementById('preparationTypeSearch')?.value||'').toLowerCase();
  const filtered=rows.filter(({id,d})=>(String(d.hubitatLabel||'')+' '+String(d.hubitatName||'')+' '+String(d.driverType||'')).toLowerCase().includes(q));
  const typeFiltered=rows.filter(({id,d})=>(String(d.hubitatLabel||'')+' '+String(d.hubitatName||'')+' '+String(d.driverType||'')).toLowerCase().includes(tq));
  const classItems=prepSorted(filtered,'classification'),typeItems=prepSorted(typeFiltered,'type');
  function pageSlice(items,state){const pages=Math.max(1,Math.ceil(items.length/state.pageSize));state.page=Math.min(state.page,pages);const from=(state.page-1)*state.pageSize;return {slice:items.slice(from,from+state.pageSize),pages,from};}
  function pagerHtml(items,state,info,prev,next){const pg=pageSlice(items,state);return `<div class="pagination-info">Showing ${items.length?pg.from+1:0}–${Math.min(pg.from+state.pageSize,items.length)} of ${items.length}</div><div class="pagination-controls"><label>Rows per page</label><select class="select page-size" onchange="${info}(this.value)">${[10,25,50,100].map(n=>`<option value="${n}" ${state.pageSize===n?'selected':''}>${n}</option>`).join('')}</select><button class="btn page-btn" ${state.page<=1?'disabled':''} onclick="${prev}(-1)">Previous</button><span class="page-number">Page ${state.page} of ${pg.pages}</span><button class="btn page-btn" ${state.page>=pg.pages?'disabled':''} onclick="${next}(1)">Next</button></div>`;}
  const classPage=pageSlice(classItems,preparationPageState),typePage=pageSlice(typeItems,preparationTypePageState);
  const classBody=document.getElementById('preparationClassificationRows');if(classBody)classBody.innerHTML=classPage.slice.length?classPage.slice.map(item=>{const {id,d}=item,a=assignmentFor(item),caps=(d.capabilities||[]).join(', ')||'Not reported';return `<tr><td><strong>${esc(d.hubitatLabel||d.hubitatName||('Hubitat device '+id))}</strong><div class="device-meta">Hubitat ID ${esc(id)}</div></td><td>${esc(d.driverType||'Unknown driver')}</td><td class="type">${esc(caps)}</td><td><select class="select" aria-label="Classification for ${esc(d.hubitatName||id)}" onchange="setDeviceAssignment('${esc(id)}','classification',this.value)"><option value="" ${!a.saved.classification?'selected':''}>Automatic: ${esc(a.classification)}</option>${CLASSIFICATIONS.map(t=>`<option value="${esc(t)}" ${a.saved.classification===t?'selected':''}>${esc(t)}</option>`).join('')}</select></td></tr>`;}).join(''):'<tr><td colspan="4" class="type">No matching Discovery candidates.</td></tr>';
  const typeBody=document.getElementById('preparationTypeRows');if(typeBody)typeBody.innerHTML=typePage.slice.length?typePage.slice.map(item=>{const {id,d}=item,a=assignmentFor(item),caps=(d.capabilities||[]).join(', ')||'Not reported';return `<tr><td><strong>${esc(d.hubitatLabel||d.hubitatName||('Hubitat device '+id))}</strong><div class="device-meta">Hubitat ID ${esc(id)}</div></td><td>${esc(d.driverType||'Unknown driver')}</td><td class="type">${esc(caps)}</td><td><select class="select" aria-label="Primary Device Type for ${esc(d.hubitatName||id)}" onchange="setDeviceAssignment('${esc(id)}','primaryDeviceType',this.value)"><option value="">Automatic: ${esc(inferPrimaryDeviceType(d)||'Other Device')}</option>${PRIMARY_DEVICE_TYPES.map(t=>`<option value="${esc(t)}" ${a.saved.primaryDeviceType===t?'selected':''}>${esc(t)}</option>`).join('')}</select></td></tr>`;}).join(''):'<tr><td colspan="4" class="type">No matching Discovery candidates.</td></tr>';
  const cs=document.getElementById('preparationClassificationSummary');if(cs)cs.textContent=`${filtered.length} devices · ${rows.length} candidates`;
  const ts=document.getElementById('preparationTypeSummary');if(ts)ts.textContent=`${typeFiltered.length} devices · ${rows.length} candidates`;
  renderPreparationCompatibilityReview(rows);
  const cp=document.getElementById('preparationClassificationPagination');if(cp)cp.innerHTML=pagerHtml(classItems,preparationPageState,'setPreparationPageSize','changePreparationPage','changePreparationPage');
  const tp=document.getElementById('preparationTypePagination');if(tp)tp.innerHTML=pagerHtml(typeItems,preparationTypePageState,'setPreparationTypePageSize','changePreparationTypePage','changePreparationTypePage');
  const body=document.getElementById('preparationRows');const pstate=preparationInventoryPageState;const sortedRows=prepSorted(rows,'inventory');const ppages=Math.max(1,Math.ceil(sortedRows.length/pstate.pageSize));pstate.page=Math.min(pstate.page,ppages);const pfrom=(pstate.page-1)*pstate.pageSize,pslice=sortedRows.slice(pfrom,pfrom+pstate.pageSize);
  if(body)body.innerHTML=pslice.length?pslice.map(item=>{const {id,d,record}=item,a=assignmentFor(item);const status=record.readinessStatus||record.preparationStatus||(hasPreparationManagement(item)?'RECORDED':'NOT REVIEWED');return `<tr><td><strong>${esc(d.hubitatLabel||d.hubitatName||('Hubitat device '+id))}</strong><div class="device-meta">Hubitat ID ${esc(id)} · ${esc(d.driverType||'Unknown driver')}</div></td><td class="type">${esc((d.capabilities||[]).join(', ')||'Not reported')}</td><td>${statusPill(a.classification,'neutral')}</td><td>${statusPill(a.primary,'neutral')}</td><td>${statusPill(String(status).replaceAll('_',' '),hasPreparationManagement(item)?'ok':'neutral')}</td></tr>`;}).join(''):'<tr><td colspan="5"><div class="stage-empty">No devices currently pass Stage 1A eligibility and the selected Stage 1B Hubitat capabilities. Review Discovery selections.</div></td></tr>';
  const pp=document.getElementById('preparationPagination');if(pp)pp.innerHTML=`<div class="pagination-info">Showing ${rows.length?pfrom+1:0}–${Math.min(pfrom+pstate.pageSize,rows.length)} of ${rows.length}</div><div class="pagination-controls"><label>Rows per page</label><select class="select page-size" onchange="setPreparationInventoryPageSize(this.value)">${[10,25,50,100].map(n=>`<option value="${n}" ${pstate.pageSize===n?'selected':''}>${n}</option>`).join('')}</select><button class="btn page-btn" ${pstate.page<=1?'disabled':''} onclick="changePreparationInventoryPage(-1)">Previous</button><span class="page-number">Page ${pstate.page} of ${ppages}</span><button class="btn page-btn" ${pstate.page>=ppages?'disabled':''} onclick="changePreparationInventoryPage(1)">Next</button></div>`;
  prepUpdateSortIndicators();
 }
 if(stage==='exposure'){
  // Stage 3A reviews only the candidate set carried forward from Preparation.
  // A Step 2C Reviewed confirmation is a readiness input, not an AMA endpoint.
  const rows=(inventoryState.potential.items||[])
   .filter(item=>passesSelectionRequirements(item))
   .filter(item=>passesCapabilitySelection(item))
   .filter(item=>!isAmaManaged(item));
  currentExposureCandidates=rows;
  renderExposureCandidateRooms(rows);
  renderNamingAnalysis(rows);
  renderExposureNamingReview(rows);
  const counts={READY:0,'READY WITH LIMITATIONS':0,'NEEDS REVIEW':0,BLOCKED:0};
  rows.forEach(item=>{const status=readinessAssessment(item).readiness;counts[status]=(counts[status]||0)+1;});
  const exposureSummary=document.getElementById('exposureInventorySummary');if(exposureSummary)exposureSummary.textContent=`${rows.length} Discovery candidates · ${counts.READY+counts['READY WITH LIMITATIONS']} ready for final approval · ${counts['NEEDS REVIEW']+counts.BLOCKED} need attention`;
  const exposureBody=document.getElementById('exposureRows');
  if(exposureBody)exposureBody.innerHTML=rows.length?rows.map(item=>{const {id,d,exposure}=item;const readiness=readinessAssessment(item).readiness;const observed=exposure.length?exposure.map(e=>e.owner||'Amazon').join(', '):'NOT OBSERVED';const cls=readiness==='READY'?'ok':readiness==='BLOCKED'?'warn':'neutral';return `<tr><td><strong>${esc(d.hubitatLabel||d.hubitatName||('Hubitat device '+id))}</strong><div class="device-meta">Hubitat ID ${esc(id)} · ${esc(d.driverType||'Unknown driver')}</div></td><td>${statusPill(readiness,cls)}</td><td>${statusPill(observed,exposure.length?'ok':'neutral')}</td><td class="type">${esc(formatUsDateTime(d.lastVerifiedAt||d.detectedAt))}</td></tr>`;}).join(''):'<tr><td colspan="4"><div class="stage-empty">No devices currently pass the final Discovery selection.</div></td></tr>';
  const stageSummary=document.getElementById('dmExposureSummary');if(stageSummary)stageSummary.textContent=`${rows.length} candidates · ${counts.READY} READY · ${counts['READY WITH LIMITATIONS']} WITH LIMITATIONS · ${counts['NEEDS REVIEW']} NEEDS REVIEW · ${counts.BLOCKED} BLOCKED`;
 }
}
function selectInventoryDevice(id){const item=inventoryState.existing.items.find(x=>String(x.id)===String(id));if(!item)return;document.querySelectorAll('#existingRows tr').forEach(r=>r.classList.toggle('selected',r.dataset.id===String(id)));const d=item.d||{},r=item.record||{};document.getElementById('existingDetail').style.display='grid';document.getElementById('existingName').textContent=d.hubitatLabel||d.hubitatName||('Hubitat device '+id);document.getElementById('detailHubitatName').textContent=d.hubitatName||'—';document.getElementById('detailHubitatLabel').textContent=d.hubitatLabel||'—';document.getElementById('detailAlexaName').textContent=r.alexaDeviceName||r.exposedName||'Not assigned';document.getElementById('detailCapabilities').textContent=(d.capabilities||[]).join(', ')||d.driverType||'Not reported';document.getElementById('detailPrimaryStatus').textContent=primaryStatusForItem(item);document.getElementById('detailReason').textContent=primaryStatusReason(item);const issues=Array.isArray(r.issues)?r.issues:(Array.isArray(d.issues)?d.issues:[]);document.getElementById('detailIssues').innerHTML=issues.length?issues.map((issue,i)=>{const title=typeof issue==='string'?issue:(issue.title||issue.reason||issue.type||('Issue '+(i+1)));const description=typeof issue==='string'?'':(issue.description||issue.detail||'');const state=typeof issue==='string'?'Identified':(issue.status||'Identified');return `<div class="issue-item"><div><strong>${esc(title)}</strong>${description?`<div class="sub">${esc(description)}</div>`:''}</div>${statusPill(state,'warn')}</div>`;}).join(''):'<span class="sub">No separate issue details are currently supplied. AMA can list multiple independent issues here as evaluation data becomes available.</span>';}
function selectExisting(row,name){selectInventoryDevice(row.dataset.id);}
let toastTimer;function toast(msg){let el=document.getElementById('toast');el.textContent=msg;el.classList.add('show');clearTimeout(toastTimer);toastTimer=setTimeout(()=>el.classList.remove('show'),2800);}


// Live Console data layer. Device commands are intentionally not generalized here.
const AMA_API_BASE = 'http://192.168.1.23:4100/api'.replace(/\/$/, '');
const AMA_API_KEY = '732213169f1254116146d867180bfe23a9900b6edb02a01d5f1d8d1e681a3e67';
const AMA_INFLUX_TOKEN = 'yVsR0LAre_aRRLtZkzOB6KGQLsiAowJK04Oc_5c3zSgAUA6Ig_TkTdrhQSGP-jpYc3uZLzxZ4GYefwGVwaUECQ==';
let alexaEventGatewayStatus = { available:false, configured:false, permissionGrantStored:false };
let consoleSnapshot = null;
let completeInventoryCount = 0;
let stage1ExcludedCount = 0;
let completeInventoryRows = [];
function apiHeaders(){return {'Authorization':'Bearer '+AMA_API_KEY,'Accept':'application/json','Content-Type':'application/json'};}
async function apiRequest(path, options={}){
 if(!AMA_API_BASE || !AMA_API_KEY) throw new Error('Console API settings are not configured.');
 const started=performance.now();
 try{
  const response=await fetch(AMA_API_BASE+path,{...options,headers:{...apiHeaders(),...(options.headers||{})}});
  const data=await response.json().catch(()=>({}));
  if(!response.ok) throw new Error(data.message||data.error||('HTTP '+response.status));
  if(startupDiagnostics.active)startupMark(`API ${options.method||'GET'} ${path}`,started,`${response.status}`);
  return data;
 }catch(error){if(startupDiagnostics.active)startupMark(`API FAILED ${options.method||'GET'} ${path}`,started,error.message);throw error;}
}

async function refreshAlexaEventGatewayStatus(){try{alexaEventGatewayStatus={...await apiRequest('/v1/alexa/events/status'),available:true};}catch(error){alexaEventGatewayStatus={available:false,configured:false,permissionGrantStored:false,error:error.message};}return alexaEventGatewayStatus;}

// Shared AMA configuration is stored by the NAS in data/console-settings.json.
// localStorage is consulted only once to migrate values created by earlier Console
// releases; all subsequent operational settings are read from and written to NAS.
const CONSOLE_SETTING_KEYS=['ama.hubitatDeviceExclusions.v1','ama.selectionRequirements.v1','ama.deviceManagement.stage1Capabilities.v1','ama.deviceManagement.stage1SpecialCategories.v1','amaConsole.intelligentAssignmentRules.v1','amaConsole.classificationDefaults.v1','amaConsole.deviceAssignments.v1','amaConsole.deviceCompatibilityReviews.v1','amaConsole.deviceExposureNames.v1','amaConsole.deviceRooms.v1','amaConsole.roomGroupMappings.v1','amaConsole.deviceGroupOverrides.v1','amaConsole.stageCompletion.v1','amaConsole.voiceNamingRules.v1'];
const DEVICE_COMPATIBILITY_REVIEWS_KEY='amaConsole.deviceCompatibilityReviews.v1';
const DEVICE_EXPOSURE_NAMES_KEY='amaConsole.deviceExposureNames.v1';
const VOICE_NAMING_RULES_KEY='amaConsole.voiceNamingRules.v1';
const DEFAULT_VOICE_NAMING_RULES={typeName:true,singularPlural:true,similarNames:true,roomContext:true};
let voiceNamingRules={...DEFAULT_VOICE_NAMING_RULES};
let namingAnalysisResults=[];
const DEVICE_ROOMS_KEY='amaConsole.deviceRooms.v1';
const ROOM_GROUP_MAPPINGS_KEY='amaConsole.roomGroupMappings.v1';
let ROOM_GROUP_MAPPINGS={};
const DEVICE_GROUP_OVERRIDES_KEY='amaConsole.deviceGroupOverrides.v1';
let DEVICE_GROUP_OVERRIDES={};
let DEVICE_ROOMS={};
let DEVICE_COMPATIBILITY_REVIEWS={};
let DEVICE_EXPOSURE_NAMES={};
let consoleSettingsDocument={schemaVersion:1,settings:{}};
let consoleSettingsReady=false;
let consoleSettingsWriteQueue=Promise.resolve();
// Startup diagnostics: timings are emitted to the browser developer console for this test release.
const startupDiagnostics={startedAt:0,events:[],active:false};
function startupMark(label,started,detail=''){if(!startupDiagnostics.active)return;const ms=Number((performance.now()-started).toFixed(1));startupDiagnostics.events.push({step:label,ms,detail});console.info(`[AMA startup] ${label}: ${ms} ms${detail?' — '+detail:''}`);return ms;}
function readLegacyConsoleSetting(key){try{const raw=localStorage.getItem(key);return raw===null?undefined:JSON.parse(raw);}catch(e){return undefined;}}
function applyConsoleSettings(settings={}){
 stage1Exclusions={...defaultStage1Exclusions(),...(settings[STAGE1_EXCLUSIONS_KEY]||{})};
 const req=settings[SELECTION_REQUIREMENTS_KEY];
 if(req&&Array.isArray(req.categories)){const legacyAlexa=req.includeAlexaNamed!==false;selectionRequirements={schemaVersion:5,categories:POLICY_CATEGORIES.map(x=>x.key).filter(k=>req.categories.includes(k)),includeVirtual:req.includeVirtual!==false,includeUnclassified:req.includeUnclassified!==false,includeGroups:req.includeGroups!==false,includeAlexaNamed:legacyAlexa,includeModeSwitches:req.includeModeSwitches!==false};}else selectionRequirements=defaultSelectionRequirements();
 const caps=settings[STAGE1_CAPABILITIES_KEY];stage1CapabilitySelection=Array.isArray(caps)?caps.map(String):null;
 const special=settings[STAGE1_SPECIAL_KEY];
 // The Intelligence-card Discovery Requirements are authoritative when present.
 // Older installations may have only the separate Stage 1 special-category key;
 // migrate those values into the canonical policy object without overwriting a
 // newer policy record.
 if(!(req&&Array.isArray(req.categories))&&special&&typeof special==='object'){
  selectionRequirements={...selectionRequirements,includeGroups:special.includeGroups!==false,includeVirtual:special.includeVirtual!==false,includeUnclassified:special.includeUnclassified!==false,includeAlexaNamed:special.includeAlexaNamed!==false,includeModeSwitches:special.includeModeSwitches!==false};
 }
 stage1SpecialOverride=null;
 assignmentRules=Array.isArray(settings[ASSIGNMENT_RULES_KEY])?settings[ASSIGNMENT_RULES_KEY]:[];
 driverTypeMappings=settings[DRIVER_TYPE_MAP_KEY]&&typeof settings[DRIVER_TYPE_MAP_KEY]==='object'?settings[DRIVER_TYPE_MAP_KEY]:{};
 const assignments=settings[DEVICE_ASSIGNMENTS_KEY]&&typeof settings[DEVICE_ASSIGNMENTS_KEY]==='object'?settings[DEVICE_ASSIGNMENTS_KEY]:{};
 Object.keys(DEVICE_ASSIGNMENTS).forEach(k=>delete DEVICE_ASSIGNMENTS[k]);Object.assign(DEVICE_ASSIGNMENTS,assignments);
 DEVICE_COMPATIBILITY_REVIEWS=settings[DEVICE_COMPATIBILITY_REVIEWS_KEY]&&typeof settings[DEVICE_COMPATIBILITY_REVIEWS_KEY]==='object'?settings[DEVICE_COMPATIBILITY_REVIEWS_KEY]:{};
 DEVICE_EXPOSURE_NAMES=settings[DEVICE_EXPOSURE_NAMES_KEY]&&typeof settings[DEVICE_EXPOSURE_NAMES_KEY]==='object'?settings[DEVICE_EXPOSURE_NAMES_KEY]:{};
 voiceNamingRules={...DEFAULT_VOICE_NAMING_RULES,...(settings[VOICE_NAMING_RULES_KEY]&&typeof settings[VOICE_NAMING_RULES_KEY]==='object'?settings[VOICE_NAMING_RULES_KEY]:{})};
 DEVICE_ROOMS=settings[DEVICE_ROOMS_KEY]&&typeof settings[DEVICE_ROOMS_KEY]==='object'?settings[DEVICE_ROOMS_KEY]:{};
 ROOM_GROUP_MAPPINGS=settings[ROOM_GROUP_MAPPINGS_KEY]&&typeof settings[ROOM_GROUP_MAPPINGS_KEY]==='object'?settings[ROOM_GROUP_MAPPINGS_KEY]:{};
 DEVICE_GROUP_OVERRIDES=settings[DEVICE_GROUP_OVERRIDES_KEY]&&typeof settings[DEVICE_GROUP_OVERRIDES_KEY]==='object'?settings[DEVICE_GROUP_OVERRIDES_KEY]:{};
 stageCompletion=settings['amaConsole.stageCompletion.v1']&&typeof settings['amaConsole.stageCompletion.v1']==='object'?settings['amaConsole.stageCompletion.v1']:{};
}
async function loadPersistentConsoleSettings(){
 const doc=await apiRequest('/v1/console/settings');
 consoleSettingsDocument=doc&&typeof doc==='object'?doc:{schemaVersion:1,settings:{}};
 let settings={...(consoleSettingsDocument.settings||{})};
 const migration={},migrationCleanup={};
 for(const key of CONSOLE_SETTING_KEYS){
  if(!Object.prototype.hasOwnProperty.call(settings,key)){
   const legacy=readLegacyConsoleSetting(key);
   if(legacy!==undefined){migration[key]=legacy;migrationCleanup[key]=[key];}
  }
 }
 if(!Object.prototype.hasOwnProperty.call(settings,STAGE1_SPECIAL_KEY)){
  const legacy=readLegacyConsoleSetting('ama.deviceManagement.stage1TypesOverride.v1');
  if(legacy!==undefined){migration[STAGE1_SPECIAL_KEY]=legacy;migrationCleanup[STAGE1_SPECIAL_KEY]=['ama.deviceManagement.stage1TypesOverride.v1'];}
 }
 // Normalize legacy special-category settings to the complete NAS schema.
 // Missing flags retain the historical default (included unless explicitly false).
 if(migration[STAGE1_SPECIAL_KEY]&&typeof migration[STAGE1_SPECIAL_KEY]==='object'&&!Array.isArray(migration[STAGE1_SPECIAL_KEY])){
  const legacySpecial=migration[STAGE1_SPECIAL_KEY];
  migration[STAGE1_SPECIAL_KEY]={
   includeGroups:legacySpecial.includeGroups!==false,
   includeVirtual:legacySpecial.includeVirtual!==false,
   includeUnclassified:legacySpecial.includeUnclassified!==false,
   includeAlexaNamed:legacySpecial.includeAlexaNamed!==false,
   includeModeSwitches:legacySpecial.includeModeSwitches!==false
  };
 }
 if(!Object.prototype.hasOwnProperty.call(settings,'amaConsole.stageCompletion.v1')){
  const stages={},cleanup=[];
  for(const stage of ['discovery','preparation','exposure']){
   const sourceKey='ama.deviceManagement.'+stage+'.savedAt';
   const value=readLegacyConsoleSetting(sourceKey);
   if(typeof value==='string'){stages[stage]=value;cleanup.push(sourceKey);}
  }
  if(Object.keys(stages).length){migration['amaConsole.stageCompletion.v1']=stages;migrationCleanup['amaConsole.stageCompletion.v1']=cleanup;}
 }
 // Migrate all legacy browser values in one PATCH rather than serial requests.
 // If the batch is rejected, keep the values locally for retry and continue loading.
 const migrationFailures=[];
 if(Object.keys(migration).length){
  const migrationStarted=performance.now();
  try{
   const saved=await apiRequest('/v1/console/settings',{method:'PATCH',body:JSON.stringify({settings:migration})});
   settings={...settings,...(saved.settings||migration)};
   for(const sourceKeys of Object.values(migrationCleanup))for(const sourceKey of sourceKeys){try{localStorage.removeItem(sourceKey);}catch(e){}}
   startupMark('legacy-settings-migration',migrationStarted,`${Object.keys(migration).length} setting(s), one PATCH`);
  }catch(error){
   for(const [key,value] of Object.entries(migration)){settings[key]=value;migrationFailures.push({key,error:error.message});}
   console.warn('Legacy AMA Console settings batch migration will be retried:',error);
   startupMark('legacy-settings-migration-failed',migrationStarted,`${Object.keys(migration).length} setting(s): ${error.message}`);
  }
 }
 consoleSettingsDocument={...consoleSettingsDocument,settings};
 consoleSettingsReady=true;
 applyConsoleSettings(settings);
 renderVoiceNamingRuleControls();
 syncStage1ExclusionControls();renderSelectionRequirements();renderStage1CapabilityControls();renderStage1SpecialControls();renderAssignmentRules();renderDriverTypeMappings();
 const migrationNote=migrationFailures.length?` ${migrationFailures.length} older browser setting(s) remain queued for migration.`:'';
 const policySave=document.getElementById('policySaveState');if(policySave)policySave.textContent='Shared settings loaded from AMA NAS.'+migrationNote;
 const ruleSave=document.getElementById('assignmentRuleSaveState');if(ruleSave)ruleSave.textContent='Shared rules loaded from AMA NAS.';
 const classSave=document.getElementById('driverTypeSaveState');if(classSave)classSave.textContent='Shared defaults loaded from AMA NAS.';
 const prepSave=document.getElementById('preparationAssignmentSummary');if(prepSave)prepSave.textContent='Per-device assignments loaded from AMA NAS.';
 const discoverySave=document.getElementById('dmDiscoverySaveState');if(discoverySave)discoverySave.textContent='Discovery settings loaded from AMA NAS.'+migrationNote;
}
function persistConsoleSetting(key,value,label){return persistConsoleSettings({[key]:value},label);}
function persistConsoleSettings(changes,label='Console settings'){
 consoleSettingsWriteQueue=consoleSettingsWriteQueue.catch(()=>{}).then(async()=>{
  if(!consoleSettingsReady)throw new Error('NAS settings have not finished loading; change was not saved.');
  const result=await apiRequest('/v1/console/settings',{method:'PATCH',body:JSON.stringify({settings:changes})});
  consoleSettingsDocument={...consoleSettingsDocument,updatedAt:result.updatedAt,settings:(result.settings||{})};
  const policySave=document.getElementById('policySaveState');if(policySave&&Object.prototype.hasOwnProperty.call(changes,SELECTION_REQUIREMENTS_KEY))policySave.textContent='Saved to AMA NAS.';
  const ruleSave=document.getElementById('assignmentRuleSaveState');if(ruleSave&&Object.prototype.hasOwnProperty.call(changes,ASSIGNMENT_RULES_KEY))ruleSave.textContent='Saved to AMA NAS.';
  const classSave=document.getElementById('driverTypeSaveState');if(classSave&&Object.prototype.hasOwnProperty.call(changes,DRIVER_TYPE_MAP_KEY))classSave.textContent='Saved to AMA NAS.';
  const prepSave=document.getElementById('preparationAssignmentSummary');if(prepSave&&Object.prototype.hasOwnProperty.call(changes,DEVICE_ASSIGNMENTS_KEY))prepSave.textContent='Device assignments saved to AMA NAS.';
  const discoveryKeys=[STAGE1_EXCLUSIONS_KEY,STAGE1_CAPABILITIES_KEY,STAGE1_SPECIAL_KEY,SELECTION_REQUIREMENTS_KEY];
  const discoverySave=document.getElementById('dmDiscoverySaveState');if(discoverySave&&discoveryKeys.some(key=>Object.prototype.hasOwnProperty.call(changes,key)))discoverySave.textContent='Discovery settings saved to AMA NAS.';
  return result;
 }).catch(error=>{
  const targets=[[SELECTION_REQUIREMENTS_KEY,'policySaveState'],[ASSIGNMENT_RULES_KEY,'assignmentRuleSaveState'],[DRIVER_TYPE_MAP_KEY,'driverTypeSaveState'],[DEVICE_ASSIGNMENTS_KEY,'preparationAssignmentSummary'],[DEVICE_COMPATIBILITY_REVIEWS_KEY,'preparationCompatibilitySummary'],[DEVICE_EXPOSURE_NAMES_KEY,'exposureNamingSaveState'],[VOICE_NAMING_RULES_KEY,'voiceNamingRulesSaveState']];
  for(const [key,id] of targets){if(Object.prototype.hasOwnProperty.call(changes,key)){const el=document.getElementById(id);if(el)el.textContent='NAS save failed: '+error.message;}}
  const discoveryKeys=[STAGE1_EXCLUSIONS_KEY,STAGE1_CAPABILITIES_KEY,STAGE1_SPECIAL_KEY,SELECTION_REQUIREMENTS_KEY];
  const discoverySave=document.getElementById('dmDiscoverySaveState');if(discoverySave&&discoveryKeys.some(key=>Object.prototype.hasOwnProperty.call(changes,key)))discoverySave.textContent='Discovery settings could not be saved to AMA NAS.';
  console.error('AMA Console settings save failed',label,error);toast(`${label} could not be saved to AMA NAS.`);return false;
 });
 return consoleSettingsWriteQueue;
}
function esc(value){return String(value??'').replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));}
function statusPill(value,kind='neutral'){return `<span class="status ${kind}">${esc(value)}</span>`;}
function formatUsDateTime(value){if(!value)return 'Not recorded';const d=new Date(value);if(Number.isNaN(d.getTime()))return String(value);const opts={};if(savedTimeFormat==='us-long'){Object.assign(opts,{month:'long',day:'numeric',year:'numeric',hour:'numeric',minute:'2-digit'});}else if(savedTimeFormat==='us-24'){Object.assign(opts,{month:'numeric',day:'numeric',year:'numeric',hour:'2-digit',minute:'2-digit',hour12:false});}else if(savedTimeFormat==='date-only'){Object.assign(opts,{month:'numeric',day:'numeric',year:'numeric'});}else if(savedTimeFormat==='time-only'){Object.assign(opts,{hour:'numeric',minute:'2-digit'});}else{Object.assign(opts,{month:'numeric',day:'numeric',year:'numeric',hour:'numeric',minute:'2-digit'});}return d.toLocaleString('en-US',opts);}
function setConnection(ok,message){const pill=document.getElementById('connectionPill');if(pill){pill.textContent=ok?'CONNECTED':'CONNECTION ISSUE';pill.style.borderColor=ok?'#28694f':'#76502b';pill.style.background=ok?'#102b25':'#382d19';pill.style.color=ok?'#7ce0b4':'#f0c477';}}
function toggleSelectionRequirementsEditor(){const el=document.getElementById('selectionRequirementsEditor');if(!el)return;const opening=el.style.display==='none'||!el.style.display;el.style.display=opening?'block':'none';if(opening){renderSelectionRequirements();el.scrollIntoView({behavior:'smooth',block:'nearest'});}}
const STAGE1_EXCLUSIONS_KEY='ama.hubitatDeviceExclusions.v1';
const defaultStage1Exclusions=()=>({excludeEchoDevices:true,excludeTileDevices:true});
let stage1Exclusions=defaultStage1Exclusions();
function loadStage1Exclusions(){return defaultStage1Exclusions();}
function syncStage1ExclusionControls(){
 const controls=[
  ['excludeEchoDevices',['excludeEchoDevices','dmExcludeEcho']],
  ['excludeTileDevices',['excludeTileDevices','dmExcludeTiles']]
 ];
 controls.forEach(([key,ids])=>ids.forEach(id=>{const el=document.getElementById(id);if(el)el.checked=stage1Exclusions[key]!==false;}));
}
function saveStage1Exclusions(){stage1Exclusions={excludeEchoDevices:document.getElementById('excludeEchoDevices').checked,excludeTileDevices:document.getElementById('excludeTileDevices').checked};persistConsoleSetting(STAGE1_EXCLUSIONS_KEY,stage1Exclusions,'Default exclusions');if(consoleSnapshot)renderPotential(consoleSnapshot);}
function isStage1Excluded(item){const d=item?.d||{};const driver=String(d.driverType||'').trim();const deviceName=String(d.hubitatName||'').toLowerCase();if(stage1Exclusions.excludeEchoDevices&&['Echos Speak Device Standard','Echos Speak Device W/Sensors'].includes(driver))return true;if(stage1Exclusions.excludeTileDevices&&(/\btile\b/i.test(deviceName)||/\btile\b/i.test(driver)))return true;return false;}
function openHubitatExclusions(){go('intelligence');document.querySelectorAll('#intelligenceTabs button').forEach(b=>b.classList.toggle('active',b.dataset.panel==='discoveryRules'));document.querySelectorAll('#intelligence > .panel').forEach(p=>p.classList.toggle('active',p.id==='discoveryRules'));document.getElementById('hubitatExclusionsCard')?.scrollIntoView({behavior:'smooth',block:'start'});}
const SELECTION_REQUIREMENTS_KEY='ama.selectionRequirements.v1';
const POLICY_CATEGORIES=[
 {key:'switches',label:'Switches',terms:['switch']},
 {key:'lightDimmable',label:'Light - Dimmable',terms:['light - dimmable','dimmable light','levelcontrol','dimmer']},
 {key:'lightCT',label:'Light - Color Temperature (CT)',terms:['light - color temperature','colortemperature','color temperature','color temp']},
 {key:'lightRGBW',label:'Light - RGBW / Color',terms:['light - rgbw','rgbw','colorcontrol','colormode','hue','saturation']},
 {key:'dimmers',label:'Dimmers',terms:['dimmer','levelcontrol','dimming']},
 {key:'motion',label:'Motion sensors',terms:['motion sensor','motionsensor','motion','occupancy']},
 {key:'contact',label:'Contact sensors',terms:['contact sensor','contactsensor','contact']},
 {key:'presence',label:'Presence sensors',terms:['presence sensor','presence']},
 {key:'temperature',label:'Temperature sensors',terms:['temperature sensor','temperaturemeasurement','temperature','thipl']},
 {key:'humidity',label:'Humidity sensors',terms:['humidity sensor','humiditymeasurement','humidity']},
 {key:'illuminance',label:'Illuminance sensors',terms:['illuminance sensor','illuminance','lux']},
 {key:'otherSensors',label:'Other sensors',terms:['other sensor','smoke / co','water / leak']},
 {key:'thermostats',label:'Thermostats',terms:['thermostat']},
 {key:'locks',label:'Locks',terms:['lock']},
 {key:'fans',label:'Fans',terms:['fan']},
 {key:'covers',label:'Covers / blinds',terms:['window covering','windowshade','windowcovering','blind','shade','cover']},
 {key:'buttons',label:'Buttons',terms:['button','pushable','holdable','rotary']},
 {key:'controllers',label:'Controllers',terms:['controller','remote','gamepad','scene controller']},
 {key:'outlets',label:'Outlets / plugs',terms:['outlet','plug','powermeter','energymeter']},
 {key:'media',label:'Media players',terms:['musicplayer','audio','media','speaker']},
 {key:'switchRelay',label:'Switch - Relay',terms:['switch - relay','relay','switchrelay']},
 {key:'garageDoorOpeners',label:'Garage Door Openers',terms:['garage door opener','garagedoorcontrol','garagedoor']}
];
// Relay-only devices and dashboard tiles are deliberately excluded until the user opts in.
const defaultSelectionRequirements=()=>({schemaVersion:5,categories:POLICY_CATEGORIES.filter(x=>x.key!=='switchRelay').map(x=>x.key),includeVirtual:true,includeUnclassified:true,includeGroups:true,includeAlexaNamed:true,includeModeSwitches:true});
let selectionRequirements=defaultSelectionRequirements();
const STAGE1_CAPABILITIES_KEY='ama.deviceManagement.stage1Capabilities.v1';
let stage1CapabilitySelection=loadStage1CapabilitySelection();
function loadStage1CapabilitySelection(){return null;}
function liveHubitatCapabilities(){const found=new Set();(completeInventoryRows||[]).forEach(item=>(Array.isArray(item?.d?.capabilities)?item.d.capabilities:[]).forEach(c=>found.add(String(c))));return [...found].sort((a,b)=>a.localeCompare(b,undefined,{sensitivity:'base'}));}
function activeStage1Capabilities(){const all=liveHubitatCapabilities();return stage1CapabilitySelection===null?all:all.filter(c=>stage1CapabilitySelection.includes(c));}
function renderStage1CapabilityControls(){const host=document.getElementById('stage1CapabilityList');if(!host)return;const all=liveHubitatCapabilities(),active=activeStage1Capabilities();host.innerHTML=all.length?all.map(c=>`<label class="policy-category"><input type="checkbox" data-stage1-capability="${esc(c)}" ${active.includes(c)?'checked':''} onchange="saveStage1Capabilities()"><span>${esc(c)}</span></label>`).join(''):'<div class="policy-summary">No Hubitat capabilities have been received yet.</div>';const inherited=stage1CapabilitySelection===null;const mode=document.getElementById('stage1CapabilitiesMode');if(mode)mode.textContent=inherited?'ALL CAPABILITIES SELECTED':'DISCOVERY OVERRIDE ACTIVE';const summary=document.getElementById('stage1CapabilitiesSummary');if(summary)summary.textContent=`${active.length} of ${all.length} reported Hubitat capabilities selected · Devices need at least one selected capability.`;const selectAll=document.getElementById('stage1CapabilitySelectAll');if(selectAll)selectAll.checked=active.length===all.length;}
function saveStage1Capabilities(){stage1CapabilitySelection=[...document.querySelectorAll('[data-stage1-capability]')].filter(x=>x.checked).map(x=>x.dataset.stage1Capability);persistConsoleSetting(STAGE1_CAPABILITIES_KEY,stage1CapabilitySelection,'Hubitat capability selection');renderStage1CapabilityControls();if(consoleSnapshot)renderPotential(consoleSnapshot);}
function setAllStage1Capabilities(checked){document.querySelectorAll('[data-stage1-capability]').forEach(x=>x.checked=checked);saveStage1Capabilities();}
function resetStage1Capabilities(){stage1CapabilitySelection=null;persistConsoleSetting(STAGE1_CAPABILITIES_KEY,null,'Hubitat capability selection');renderStage1CapabilityControls();if(consoleSnapshot)renderPotential(consoleSnapshot);toast('All reported Hubitat capabilities are selected.');}
const STAGE1_SPECIAL_KEY='ama.deviceManagement.stage1SpecialCategories.v1';
let stage1SpecialOverride=null; // retained only for compatibility with older saved settings
function activeStage1Special(){return selectionRequirements;}
function renderStage1SpecialControls(){const a=selectionRequirements;[['stage1IncludeGroups','includeGroups'],['stage1IncludeVirtual','includeVirtual'],['stage1IncludeUnclassified','includeUnclassified'],['stage1IncludeAlexaNamed','includeAlexaNamed'],['stage1IncludeModeSwitches','includeModeSwitches']].forEach(([id,key])=>{const el=document.getElementById(id);if(el)el.checked=a[key]===false;});}
function saveStage1SpecialCategories(){
 selectionRequirements={...selectionRequirements,
  includeGroups:!document.getElementById('stage1IncludeGroups').checked,
  includeVirtual:!document.getElementById('stage1IncludeVirtual').checked,
  includeUnclassified:!document.getElementById('stage1IncludeUnclassified').checked,
  includeAlexaNamed:!document.getElementById('stage1IncludeAlexaNamed').checked,
  includeModeSwitches:!document.getElementById('stage1IncludeModeSwitches').checked};
 stage1SpecialOverride=null;
 syncPolicyControls();
 persistConsoleSetting(SELECTION_REQUIREMENTS_KEY,selectionRequirements,'Special category exclusions');
 if(consoleSnapshot)renderPotential(consoleSnapshot);
}
function saveStage1ExclusionsFromManagement(){stage1Exclusions={excludeEchoDevices:document.getElementById('dmExcludeEcho').checked,excludeTileDevices:document.getElementById('dmExcludeTiles').checked};persistConsoleSetting(STAGE1_EXCLUSIONS_KEY,stage1Exclusions,'Default exclusions');syncStage1ExclusionControls();if(consoleSnapshot)renderPotential(consoleSnapshot);}
function applyStage1EligibilityIntelligentDefaults(){
 stage1Exclusions=defaultStage1Exclusions();
 selectionRequirements={...selectionRequirements,includeGroups:true,includeVirtual:true,includeUnclassified:true,includeAlexaNamed:true,includeModeSwitches:true};
 stage1SpecialOverride=null;
 persistConsoleSettings({[STAGE1_EXCLUSIONS_KEY]:stage1Exclusions,[SELECTION_REQUIREMENTS_KEY]:selectionRequirements},'Stage 1A eligibility defaults');
 syncStage1ExclusionControls();syncPolicyControls();renderStage1SpecialControls();
}
function resetStage1EligibilityToIntelligentDefaults(){if(!confirm('Restore Stage 1A to the current Intelligent Defaults for exclusions and Special Categories?'))return;applyStage1EligibilityIntelligentDefaults();if(consoleSnapshot)renderPotential(consoleSnapshot);toast('Stage 1A restored to Intelligent Defaults.');}
function resetDiscoveryToIntelligentDefaults(){if(!confirm('Reset Discovery exclusions, Special Categories, and capability selection to Intelligent Defaults?'))return;applyStage1EligibilityIntelligentDefaults();stage1CapabilitySelection=null;persistConsoleSetting(STAGE1_CAPABILITIES_KEY,null,'Hubitat capability selection');renderStage1CapabilityControls();if(consoleSnapshot)renderPotential(consoleSnapshot);toast('Discovery restored to Intelligent Defaults.');}
function loadSelectionRequirements(){return defaultSelectionRequirements();}
function saveSelectionRequirements(){
 const checked=[...document.querySelectorAll('[data-policy-category]')].filter(x=>x.checked).map(x=>x.dataset.policyCategory);
 selectionRequirements={schemaVersion:5,categories:checked,includeVirtual:!document.getElementById('policyIncludeVirtual').checked,includeUnclassified:!document.getElementById('policyIncludeUnclassified').checked,includeGroups:!document.getElementById('policyIncludeGroups').checked,includeAlexaNamed:!document.getElementById('policyIncludeAlexaNamed').checked,includeModeSwitches:!document.getElementById('policyIncludeModeSwitches').checked};
 persistConsoleSetting(SELECTION_REQUIREMENTS_KEY,selectionRequirements,'Discovery requirements');
 const saveState=document.getElementById('policySaveState');if(saveState)saveState.textContent='Saving to NAS…';
 stage1SpecialOverride=null;syncPolicyControls();renderStage1SpecialControls();if(consoleSnapshot)renderPotential(consoleSnapshot);
}
function syncPolicyControls(){
 document.querySelectorAll('[data-policy-category]').forEach(x=>x.checked=selectionRequirements.categories.includes(x.dataset.policyCategory));
 const all=selectionRequirements.categories.length===POLICY_CATEGORIES.length;const selectAll=document.getElementById('policySelectAll');if(selectAll)selectAll.checked=all;
 const virt=document.getElementById('policyIncludeVirtual'),unknown=document.getElementById('policyIncludeUnclassified'),groups=document.getElementById('policyIncludeGroups'),alexa=document.getElementById('policyIncludeAlexaNamed'),modes=document.getElementById('policyIncludeModeSwitches');if(virt)virt.checked=selectionRequirements.includeVirtual===false;if(unknown)unknown.checked=selectionRequirements.includeUnclassified===false;if(groups)groups.checked=selectionRequirements.includeGroups===false;if(alexa)alexa.checked=selectionRequirements.includeAlexaNamed===false;if(modes)modes.checked=selectionRequirements.includeModeSwitches===false;
}
function renderSelectionRequirements(){
 const host=document.getElementById('policyCategoryList');if(!host)return;
 host.innerHTML=POLICY_CATEGORIES.map(c=>`<label class="policy-category"><input type="checkbox" data-policy-category="${c.key}" ${selectionRequirements.categories.includes(c.key)?'checked':''} onchange="saveSelectionRequirements()"><span>${esc(c.label)}</span></label>`).join('');
 syncPolicyControls();const savedPolicy=consoleSettingsDocument?.settings?.[SELECTION_REQUIREMENTS_KEY];document.getElementById('policySaveState').textContent=savedPolicy?'Shared settings loaded from AMA NAS.':'Default presentation filter';
}
function setAllPolicyCategories(checked){document.querySelectorAll('[data-policy-category]').forEach(x=>x.checked=checked);selectionRequirements.categories=checked?POLICY_CATEGORIES.map(x=>x.key):[];saveSelectionRequirements();}
function resetSelectionRequirements(){selectionRequirements=defaultSelectionRequirements();renderSelectionRequirements();saveSelectionRequirements();toast('Functional classification selection restored to defaults. Exclusions are unchanged.');}
function isVirtualInventoryItem(item){const d=item.d||{};const driver=String(d.driverType||'').toLowerCase(),ns=String(d.driverNamespace||'').toLowerCase();return driver.includes('virtual')||ns.includes('virtual');}
function isEchoInventoryItem(item){const d=item.d||{};const driver=String(d.driverType||'').toLowerCase(),ns=String(d.driverNamespace||'').toLowerCase(),origin=String(d.origin||d.sourceSystem||d.integrationSource||'').toLowerCase();return driver.includes('echos speak')||driver.includes('echo device')||ns.includes('echos speak')||origin.includes('alexa');}
function isTileInventoryItem(item){const d=item.d||{};return String(d.driverType||'').toLowerCase().includes('tile')||primaryDeviceType(item).toLowerCase()==='tile';}
function isGroupInventoryItem(item){const d=item.d||{};const driver=String(d.driverType||'').toLowerCase();return driver.includes('group')||d.isGroupDevice===true;}
function itemPolicyCategories(item){
 // Discovery policy membership is derived ONLY from Intelligence's Primary
 // Device Type Assignment. Capabilities remain available for compatibility
 // checks, but broad capabilities (especially Switch / SwitchLevel) must never
 // reclassify a device or place it in a second Discovery category.
 if(isGroupInventoryItem(item))return [];
 const primary=String(primaryDeviceType(item)||'Unassigned').trim().toLowerCase();
 const primaryCategoryMap={
  'switch':['switches'],
  'switch - relay':['switchRelay'],
  'light - dimmable':['lightDimmable'],
  'light - color temperature (ct)':['lightCT'],
  'light - rgbw / color':['lightRGBW'],
  'dimmer':['dimmers'],
  'motion sensor':['motion'],
  'contact sensor':['contact'],
  'presence sensor':['presence'],
  'temperature sensor':['temperature'],
  'humidity sensor':['humidity'],
  'illuminance sensor':['illuminance'],
  'other sensor':['otherSensors'],
  'smoke / co sensor':['otherSensors'],
  'water / leak sensor':['otherSensors'],
  'thermostat':['thermostats'],
  'lock':['locks'],
  'fan':['fans'],
  'window covering':['covers'],
  'button':['buttons'],
  'controller':['controllers'],
  'remote / controller':['controllers'],
  'outlet / plug':['outlets'],
  'media player':['media'],
  'garage door':['garageDoorOpeners'],
  'garage door opener':['garageDoorOpeners']
 };
 return primaryCategoryMap[primary]||[];
}
function passesSelectionRequirements(item,requirements=activeStage1Special()){
 if(isGroupInventoryItem(item)&&requirements.includeGroups===false)return false;
 if(isVirtualInventoryItem(item)&&!requirements.includeVirtual)return false;
 if(String(item?.d?.hubitatName||'').toLowerCase().includes('alexa')&&!requirements.includeAlexaNamed)return false;
  if(String(item?.d?.hubitatName||'').toLowerCase().startsWith('virtual mode -')&&requirements.includeModeSwitches===false)return false;
 if(!itemPolicyCategories(item).length&&requirements.includeUnclassified===false)return false;
 return true;
}
function passesCapabilitySelection(item){const selected=activeStage1Capabilities();if(!selected.length)return false;const own=Array.isArray(item?.d?.capabilities)?item.d.capabilities.map(String):[];return own.some(c=>selected.includes(c));}
function evaluateSelectionRequirements(allDevices){
 const eligible=allDevices.filter(item=>passesSelectionRequirements(item));
 const passing=eligible.filter(item=>passesCapabilitySelection(item));
 const hidden=allDevices.length-passing.length;
 const available=passing.filter(item=>!isAmaManaged(item));
 const managed=allDevices.filter(item=>isAmaManaged(item)).length;
 const summary=document.getElementById('policyEvaluationSummary');
 if(summary)summary.innerHTML=`<strong>Discovery capability result:</strong> ${passing.length} of ${allDevices.length} devices pass the selected Hubitat capabilities · ${allDevices.length-passing.length} not eligible under Stage 1A or the selected capabilities · ${managed} managed by AMA · ${available.length} available for consideration.`;
 const note=document.getElementById('potentialPolicyNote');
 if(note)note.textContent=`${completeInventoryCount} Hubitat devices found · ${stage1ExcludedCount} excluded · ${allDevices.length} remain after exclusions · ${passing.length} pass the Hubitat capability selection.`;
 const usable=document.getElementById('hubitatUsableSummary');
 if(usable)usable.innerHTML=`${stage1ExcludedCount} excluded of ${completeInventoryCount} found · <a href="#hubitatExclusionsCard" onclick="openHubitatExclusions();return false;" style="color:var(--cyan);text-decoration:underline">see exclusion card</a>`;
 return available;
}

const ASSIGNMENT_RULES_KEY='amaConsole.intelligentAssignmentRules.v1';
let assignmentRules=loadAssignmentRules();
function loadAssignmentRules(){return [];}
function saveAssignmentRules(){persistConsoleSetting(ASSIGNMENT_RULES_KEY,assignmentRules,'Intelligent assignment rules');const el=document.getElementById('assignmentRuleSaveState');if(el)el.textContent='Saving to NAS…';renderAssignmentRules();renderInventoryPage('potential');renderInventoryPage('existing');}
function assignmentRuleMatches(rule,d){const value=String(rule.value||'').toLowerCase();if(!rule.enabled||!value)return false;const caps=(d.capabilities||[]).map(x=>String(x).toLowerCase());if(rule.field==='capability')return caps.some(x=>x===value||x.replace(/[^a-z0-9]/g,'')===value.replace(/[^a-z0-9]/g,''));if(rule.field==='driver')return String(d.driverType||'').toLowerCase().includes(value);if(rule.field==='name')return [d.hubitatName,d.hubitatLabel].some(x=>String(x||'').toLowerCase().includes(value));return false;}
function addAssignmentRule(){const name=document.getElementById('newRuleName').value.trim(),field=document.getElementById('newRuleField').value,value=document.getElementById('newRuleValue').value.trim(),type=document.getElementById('newRuleType').value;if(!value||!type){toast('Enter a match value and choose a primary type.');return;}assignmentRules.push({id:'r'+Date.now(),name:name||`${field}: ${value}`,field,value,type,enabled:true});document.getElementById('newRuleName').value='';document.getElementById('newRuleValue').value='';saveAssignmentRules();toast('Default classification rule added.');}
function renderAssignmentRules(){const body=document.getElementById('assignmentRuleRows');if(!body)return;const summary=document.getElementById('assignmentRuleSummary');if(summary)summary.textContent=`${assignmentRules.length} custom rule${assignmentRules.length===1?'':'s'} · first match wins`;const typeOptions=PRIMARY_DEVICE_TYPES.map(t=>`<option value="${esc(t)}">${esc(t)}</option>`).join('');body.innerHTML=assignmentRules.length?assignmentRules.map((r,i)=>`<tr><td>${i+1}<div class="rule-order"><button class="btn page-btn" ${i===0?'disabled':''} onclick="moveAssignmentRule(${i},-1)">↑</button><button class="btn page-btn" ${i===assignmentRules.length-1?'disabled':''} onclick="moveAssignmentRule(${i},1)">↓</button></div></td><td><strong>${esc(r.name)}</strong></td><td>${esc(({capability:'Capability',driver:'Driver contains',name:'Device name / label contains'})[r.field]||r.field)}: <code>${esc(r.value)}</code></td><td><select class="select" onchange="changeAssignmentRuleType('${esc(r.id)}',this.value)">${typeOptions.replace(`value="${esc(r.type)}"`,`value="${esc(r.type)}" selected`)}</select></td><td><input type="checkbox" ${r.enabled?'checked':''} onchange="toggleAssignmentRule('${esc(r.id)}',this.checked)"></td><td><button class="btn page-btn" onclick="deleteAssignmentRule('${esc(r.id)}')">Delete</button></td></tr>`).join(''):'<tr><td colspan="6" class="type">No custom rules. Built-in suggestions remain active.</td></tr>';}
function moveAssignmentRule(i,delta){const j=i+delta;if(j<0||j>=assignmentRules.length)return;[assignmentRules[i],assignmentRules[j]]=[assignmentRules[j],assignmentRules[i]];saveAssignmentRules();}
function changeAssignmentRuleType(id,type){const r=assignmentRules.find(x=>x.id===id);if(r&&type){r.type=type;saveAssignmentRules();}}
function toggleAssignmentRule(id,enabled){const r=assignmentRules.find(x=>x.id===id);if(r){r.enabled=enabled;saveAssignmentRules();}}
function deleteAssignmentRule(id){assignmentRules=assignmentRules.filter(x=>x.id!==id);saveAssignmentRules();}
function resetAssignmentRules(){if(!confirm('Reset all custom intelligent capability assignment rules?'))return;assignmentRules=[];persistConsoleSetting(ASSIGNMENT_RULES_KEY,null,'Intelligent assignment rules');renderAssignmentRules();renderInventoryPage('potential');renderInventoryPage('existing');toast('Custom assignment rules reset.');}
function ruleBasedPrimaryType(d){const rule=assignmentRules.find(r=>assignmentRuleMatches(r,d));return rule?.type||'';}
function renderRawCapabilityCatalog(){const body=document.getElementById('rawCapabilityRows');if(!body)return;const items=completeInventoryRows||inventoryState.potential.items||[];const groups=new Map();items.forEach(item=>{const d=item.d||{};(Array.isArray(d.capabilities)?d.capabilities:[]).forEach(cap=>{const name=String(cap);if(!groups.has(name))groups.set(name,{name,count:0,drivers:new Set()});const g=groups.get(name);g.count++;g.drivers.add(String(d.driverType||'Unknown driver'));});});const q=(document.getElementById('rawCapabilitySearch')?.value||'').toLowerCase();const list=[...groups.values()].filter(g=>(g.name+' '+[...g.drivers].join(' ')).toLowerCase().includes(q)).sort((a,b)=>a.name.localeCompare(b.name,undefined,{sensitivity:'base'}));body.innerHTML=list.length?list.map(g=>`<tr><td><code>${esc(g.name)}</code></td><td><strong>${g.count}</strong></td><td class="type">${esc([...g.drivers].sort().join(', '))}</td></tr>`).join(''):'<tr><td colspan="3" class="type">No reported capabilities match this search.</td></tr>';const summary=document.getElementById('rawCapabilitySummary');if(summary)summary.textContent=`${groups.size} distinct Hubitat capabilities · ${items.length} devices`;const updated=document.getElementById('rawCapabilityUpdated');if(updated)updated.textContent='Direct Hubitat inventory';}
const DRIVER_TYPE_MAP_KEY='amaConsole.classificationDefaults.v1';
const DEVICE_ASSIGNMENTS_KEY='amaConsole.deviceAssignments.v1';
const CLASSIFICATIONS=['Climate','Detectors','Environmental','Lighting','Other','Power','Security'];
const DEVICE_ASSIGNMENTS=loadDeviceAssignments();
function loadDeviceAssignments(){return {};}
function saveDeviceAssignments(){persistConsoleSetting(DEVICE_ASSIGNMENTS_KEY,DEVICE_ASSIGNMENTS,'Per-device preparation assignments');const el=document.getElementById('preparationAssignmentSummary');if(el)el.textContent='Saving device assignments to NAS…';}
function suggestedClassification(d){const t=inferPrimaryDeviceType(d).toLowerCase(),caps=(d?.capabilities||[]).map(x=>String(x).toLowerCase()),driver=String(d?.driverType||'').toLowerCase(),evidence=t+' '+driver+' '+caps.join(' ');if(/lock|alarm|siren|security/.test(evidence))return 'Security';if(/thermostat|fan|climate|heating|cooling/.test(evidence))return 'Climate';if(/light|bulb|dimmer/.test(evidence))return 'Lighting';if(/outlet|plug|switch|relay|power/.test(evidence))return 'Power';if(/motion|contact|presence|smoke|leak|water|vibration|occupancy|detector/.test(evidence))return 'Detectors';if(/temperature|humidity|illuminance|airquality|air quality|pressure|lux/.test(evidence))return 'Environmental';return 'Other';}
function assignmentFor(item){const d=item.d||{},saved=DEVICE_ASSIGNMENTS[String(item.id)]||{};const primary=saved.primaryDeviceType||inferPrimaryDeviceType(d)||'Other Device';const caps=(d.capabilities||[]).map(x=>String(x).toLowerCase().replace(/[^a-z0-9]/g,''));const isDetector=caps.some(x=>['motionsensor','contactsensor','presence','occupancysensor','smokesensor','watersensor','leaksensor','vibrationsensor'].some(k=>x.includes(k)))||/motion|contact|presence|occupancy|smoke|leak|vibration|detector/.test(String(d.driverType||'').toLowerCase());const classification=saved.classification||(isDetector?'Detectors':driverTypeMappings[String(d.driverType||'')]||suggestedClassification(d));return {classification,primary,saved};}
function setDeviceAssignment(id,field,value){const key=String(id);if(!DEVICE_ASSIGNMENTS[key])DEVICE_ASSIGNMENTS[key]={};if(value)DEVICE_ASSIGNMENTS[key][field]=value;else delete DEVICE_ASSIGNMENTS[key][field];if(!Object.keys(DEVICE_ASSIGNMENTS[key]).length)delete DEVICE_ASSIGNMENTS[key];saveDeviceAssignments();renderLifecycleStage('preparation');}
function resetAllDeviceAssignments(field){const label=field==='classification'?'Classification':'Primary Device Type';if(!confirm(`Reset all individual ${label} overrides? This restores the current automatic defaults and does not change Intelligence defaults.`))return;Object.keys(DEVICE_ASSIGNMENTS).forEach(id=>{if(DEVICE_ASSIGNMENTS[id]){delete DEVICE_ASSIGNMENTS[id][field];if(!Object.keys(DEVICE_ASSIGNMENTS[id]).length)delete DEVICE_ASSIGNMENTS[id];}});saveDeviceAssignments();renderLifecycleStage('preparation');toast(`${label} overrides reset to automatic defaults.`);}
const PRIMARY_DEVICE_TYPES=['Appliance','Button','Contact Sensor','Controller','Dimmer','Fan','Garage Door','Garage Door Opener','Humidity Sensor','Illuminance Sensor','Light - Color Temperature (CT)','Light - Dimmable','Light - RGBW / Color','Lock','Media Player','Motion Sensor','Other','Other Device','Other Sensor','Outlet / Plug','Presence Sensor','Remote / Controller','Smoke / CO Sensor','Switch','Switch - Relay','Temperature Sensor','Thermostat','Tile','Water / Leak Sensor','Window Covering'].sort((a,b)=>a.localeCompare(b,undefined,{sensitivity:'base'}));
let driverTypeMappings=loadDriverTypeMappings();
function loadDriverTypeMappings(){return {};}
function saveDriverTypeMappings(){persistConsoleSetting(DRIVER_TYPE_MAP_KEY,driverTypeMappings,'Driver classification defaults');const state=document.getElementById('driverTypeSaveState');if(state)state.textContent='Saving to NAS…';}
function primaryDeviceType(item){const actual=item?.item||item,d=actual?.d||{},saved=DEVICE_ASSIGNMENTS[String(actual?.id)]||{};return saved.primaryDeviceType||inferPrimaryDeviceType(d)||'Other Device';}
function inferPrimaryDeviceType(d){
 const caps=(d?.capabilities||[]).map(x=>String(x).toLowerCase().replace(/[^a-z0-9]/g,''));
 const driver=String(d?.driverType||'').toLowerCase();
 const driverKey=driver.replace(/[^a-z0-9]/g,'');
 const hasCap=(...terms)=>terms.some(t=>caps.includes(t));
 const driverHas=(...terms)=>terms.some(t=>driver.includes(t));
 // Driver identity is the primary classification signal. Explicit device-family
 // drivers take precedence over broad capabilities such as Switch.
 if(driverHas('thipl'))return 'Temperature Sensor';
 if(driverHas('ct bulb','color temperature bulb','tunable white','cct bulb'))return 'Light - Color Temperature (CT)';
 if(driverHas('reading','torche'))return 'Other';
 if(driverHas('presence'))return 'Presence Sensor';
 if(driverHas('motion'))return 'Motion Sensor';
 if(driverHas('contact'))return 'Contact Sensor';
 if(driverHas('humidity'))return 'Humidity Sensor';
 if(driverHas('temperature','thermometer'))return 'Temperature Sensor';
 if(driverHas('illuminance','lux'))return 'Illuminance Sensor';
 if(driverHas('water sensor','leak','water leak'))return 'Water / Leak Sensor';
 if(driverHas('smoke','carbon monoxide','co detector'))return 'Smoke / CO Sensor';
 if(driverHas('garagedoorcontrol','garagedoor'))return 'Garage Door Opener';
 if(driverHas('thermostat'))return 'Thermostat';
 if(driverHas('lock'))return 'Lock';
 if(driverHas('windowshade','windowcovering'))return 'Window Covering';
 if(driverHas('fancontrol','fan'))return 'Fan';
 if(driverHas('musicplayer','audio','media'))return 'Media Player';
 if(driverHas('button','pushable','holdable','rotary'))return 'Button';
 if(driverHas('controller','remote','gamepad'))return 'Controller';
 if(driverHas('bulb') && (driverHas('ct','color temperature','tunable')||hasCap('colortemperature')))return 'Light - Color Temperature (CT)';
 if(driverHas('bulb','light','lamp') && hasCap('colorcontrol','colormode','hue','saturation'))return 'Light - RGBW / Color';
 if(driverHas('bulb','light','lamp'))return hasCap('switchlevel','levelcontrol')?'Light - Dimmable':'Light - Dimmable';
 // Device name/label evidence is a secondary hint, evaluated only after explicit driver-family checks.
 const deviceName=`${d?.hubitatName||''} ${d?.hubitatLabel||''}`.toLowerCase();
 if(/\b(appliance|coffee maker|dishwasher|refrigerator|fridge|freezer|washer|dryer|vacuum|microwave|oven|toaster)\b/.test(deviceName))return 'Appliance';
 if(/\b(fan|blower|ventilator)\b/.test(deviceName) && hasCap('switch','switchlevel','fancontrol'))return 'Fan';
 if(/\b(ct|cct|tunable white|color temperature)\b/.test(deviceName) && (hasCap('colortemperature')||driverHas('bulb','light')))return 'Light - Color Temperature (CT)';
 if(/\b(bulb|light|lamp)\b/.test(deviceName) && (hasCap('switch','switchlevel','colorcontrol','colortemperature')||driverHas('switch','bulb','light')))return hasCap('colorcontrol')?'Light - RGBW / Color':(hasCap('colortemperature')?'Light - Color Temperature (CT)':'Light - Dimmable');
 // Capability classification is fallback only, after driver identity and explicit name evidence.
 if(hasCap('motionsensor'))return 'Motion Sensor';
 if(hasCap('contactsensor'))return 'Contact Sensor';
 if(hasCap('temperaturemeasurement'))return 'Temperature Sensor';
 if(hasCap('relhumiditymeasurement','humiditymeasurement'))return 'Humidity Sensor';
 if(hasCap('illuminancemeasurement'))return 'Illuminance Sensor';
 if(hasCap('thermostat'))return 'Thermostat';
 if(hasCap('lock'))return 'Lock';
 if(hasCap('windowshade','windowcovering'))return 'Window Covering';
 if(hasCap('fancontrol'))return 'Fan';
 if(hasCap('musicplayer'))return 'Media Player';
 if(hasCap('pushablebutton','holdablebutton','doubletapablebutton','button'))return 'Button';
 if(hasCap('colorcontrol','colormode'))return 'Light - RGBW / Color';
 if(hasCap('colortemperature'))return 'Light - Color Temperature (CT)';
 // Hubitat SwitchLevel is the dimming signal. Under the current AMA policy,
 // a dimmable switch is classified as lighting unless its driver was explicitly
 // assigned another primary type in Intelligence.
 if(hasCap('switchlevel') && hasCap('switch','bulb','light'))return 'Light - Dimmable';
 if(hasCap('bulb','light'))return 'Light - Dimmable';
 if(driverHas('relay'))return 'Switch - Relay';
 if(driverHas('tile'))return 'Tile';
 if(hasCap('switchlevel'))return 'Dimmer';
 if(hasCap('switch'))return 'Switch';
 if(driverHas('outlet','plug')||hasCap('outlet','powermeter','energymeter'))return 'Outlet / Plug';
 if(hasCap('presence'))return 'Presence Sensor';
 if(hasCap('sensor','occupancy'))return 'Other Sensor';
 return 'Other Device';
}
function renderDriverTypeMappings(){const body=document.getElementById('driverTypeRows');if(!body)return;const items=completeInventoryRows||inventoryState.potential.items||[];const groups={};items.forEach(item=>{const d=item.d||{},driver=String(d.driverType||'Unknown driver');if(!groups[driver])groups[driver]={driver,caps:new Set(),count:0};groups[driver].count++;(d.capabilities||[]).forEach(c=>groups[driver].caps.add(String(c)));});const q=(document.getElementById('driverTypeSearch')?.value||'').toLowerCase();const list=Object.values(groups).filter(g=>(g.driver+' '+[...g.caps].join(' ')).toLowerCase().includes(q)).sort((a,b)=>a.driver.localeCompare(b.driver,undefined,{sensitivity:'base'}));const summary=document.getElementById('driverTypeSummary');if(summary)summary.textContent=`${Object.keys(groups).length} drivers · ${items.length} devices`;body.innerHTML=list.length?list.map(g=>{const assigned=driverTypeMappings[g.driver]||'';const suggested=suggestedClassification({driverType:g.driver,capabilities:[...g.caps]});const options=[`<option value="" ${!assigned?'selected':''}>Automatic: ${esc(suggested)}</option>`,...CLASSIFICATIONS.map(t=>`<option value="${esc(t)}" ${assigned===t?'selected':''}>${esc(t)}</option>`)].join('');return `<tr><td><strong>${esc(g.driver)}</strong></td><td class="type">${esc([...g.caps].sort((a,b)=>a.localeCompare(b)).join(', ')||'No capabilities reported')}</td><td><select class="select" aria-label="Classification default for ${esc(g.driver)}" onchange="setDriverPrimaryType('${encodeURIComponent(g.driver)}',this.value)">${options}</select></td><td>${g.count}</td></tr>`;}).join(''):'<tr><td colspan="4" class="type">No matching Hubitat drivers found.</td></tr>';}
function setDriverPrimaryType(encodedDriver,type){const driver=decodeURIComponent(encodedDriver);if(type)driverTypeMappings[driver]=type;else delete driverTypeMappings[driver];saveDriverTypeMappings();renderLifecycleStage('preparation');}
function resetDriverTypeMappings(){if(!confirm('Reset all saved driver classification defaults?'))return;driverTypeMappings={};persistConsoleSetting(DRIVER_TYPE_MAP_KEY,null,'Driver classification defaults');renderDriverTypeMappings();renderLifecycleStage('preparation');toast('Classification defaults restored to automatic.');}
let inventoryState={
 potential:{items:[],page:1,pageSize:10,sortKey:'name',sortDir:'asc'},
 existing:{items:[],page:1,pageSize:10,sortKey:'name',sortDir:'asc'}
};
function inventorySearchChanged(kind){inventoryState[kind].page=1;renderInventoryPage(kind);}
const SHOW_FILTERED_DEVICES_KEY='ama.inventory.showFilteredDevices.v1';
const TYPES_DISCLOSURE_KEY='ama.intelligence.typesExpanded.v1';
let showFilteredDevices=localStorage.getItem(SHOW_FILTERED_DEVICES_KEY)==='true';
function setShowFilteredDevices(checked){showFilteredDevices=checked;try{localStorage.setItem(SHOW_FILTERED_DEVICES_KEY,String(checked));}catch(e){}inventoryState.existing.page=1;renderInventoryPage('existing');}
function setInventoryPageSize(kind,value){inventoryState[kind].pageSize=Number(value)||10;inventoryState[kind].page=1;renderInventoryPage(kind);}
function changeInventoryPage(kind,delta){const state=inventoryState[kind];state.page=Math.max(1,state.page+delta);renderInventoryPage(kind);}
function deviceTypeMatch(item,filter){
 if(filter==='all')return true;
 // Discovery pick-list membership is driven exclusively by the Intelligence
 // Primary Device Type Assignment, including its automatic driver-based fallback.
 const type=String(primaryDeviceType(item)||'Unassigned').toLowerCase();
 const isLight=type.startsWith('light');
 const isDimmer=type.includes('dimmer');
 const isSensor=/sensor/.test(type);
 switch(filter){
  case 'switches':return type==='switch'||type==='switch - relay';
  case 'lights':return isLight;
  case 'dimmers':return isDimmer;
  case 'sensors':return isSensor;
  case 'motion':return type==='motion sensor';
  case 'contact':return type==='contact sensor';
  case 'temperature':return type==='temperature sensor';
  case 'humidity':return type==='humidity sensor';
  case 'thermostats':return type==='thermostat';
  case 'locks':return type==='lock';
  case 'fans':return type==='fan';
  case 'covers':return type==='window covering';
  case 'buttons':return type==='button';
  case 'outlets':return type==='outlet / plug';
  case 'media':return type==='media player';
  default:return true;
 }
}
function capabilityMatches(item,filter){
 const caps=Array.isArray(item.d?.capabilities)?item.d.capabilities:[];
 if(filter==='all')return [];
 const terms={switches:['switch'],lights:['light','colorcontrol','colormode','colortemperature','levelcontrol','dimmer'],dimmers:['levelcontrol','dimmer','dimming'],sensors:['sensor','measurement','contact','motion','presence','temperature','humidity','illuminance','occupancy'],motion:['motionsensor','motion','occupancy'],contact:['contactsensor','contact'],temperature:['temperaturemeasurement','temperature'],humidity:['humiditymeasurement','humidity'],thermostats:['thermostat'],locks:['lock'],fans:['fan'],covers:['windowshade','windowcovering','blind','shade','cover'],buttons:['button','pushable','holdable'],outlets:['outlet','plug','powermeter','energymeter'],media:['musicplayer','audio','media','speaker']}[filter]||[];
 return caps.filter(c=>terms.some(t=>String(c).toLowerCase().includes(t)));
}
function capabilityFilterLabel(filter){const el=document.getElementById('potentialFilter');return el?.selectedOptions?.[0]?.textContent||filter;}
function filteredInventory(kind){
 const state=inventoryState[kind];const q=(document.getElementById(kind==='potential'?'potentialSearch':'existingSearch')?.value||'').trim().toLowerCase();
 const type='all';
 const statusFilter=document.getElementById('inventoryStatusFilter')?.value||'all';
 const rows=state.items.filter(item=>!q||(kind==='potential'?[item.d?.hubitatName,item.d?.hubitatLabel].join(' ').toLowerCase():item.searchText.toLowerCase()).includes(q)).filter(item=>kind!=='potential'||(passesSelectionRequirements(item)&&passesCapabilitySelection(item))).filter(item=>kind!=='existing'||showFilteredDevices||passesSelectionRequirements(item)).filter(item=>kind!=='existing'||statusFilter==='all'||normalizeStatus(primaryStatusForItem(item))===statusFilter||(statusFilter==='unreviewed'&&['not yet evaluated','unreviewed'].includes(normalizeStatus(primaryStatusForItem(item)))));
 const value=(item,key)=>{
  const d=item.d||{},r=item.record||{},e=item.exposure||[];
  if(key==='name')return d.hubitatLabel||d.hubitatName||('Hubitat device '+item.id);
  if(key==='type')return (Array.isArray(item?.d?.capabilities)?item.d.capabilities:[]).map(String).filter(c=>activeStage1Capabilities().includes(c)).join(', ');
  if(key==='status')return primaryStatusForItem(item);
  if(key==='reason')return r.reason||r.statusReason||d.reason||(passesSelectionRequirements(item)?'Hubitat presentation filter passed':'Hidden by Hubitat presentation filter');
  if(key==='lifecycle')return e.length?'Exposed':(Object.keys(r).length?'Preparation':'Discovery');
  if(key==='discovery')return d.verificationStatus||'';
  if(key==='preparation')return r.readinessStatus||r.preparationStatus||(Object.keys(r).length?'RECORDED':'NOT REVIEWED');
  if(key==='exposure')return e.length?'OBSERVED':'NOT OBSERVED';
  return '';
 };
 const dir=state.sortDir==='desc'?-1:1;
 if(state.sortKey==='status'){
  const rank={managed:0,eligible:1,conflict:2,'attention required':3,attention:3,excluded:4,'not yet evaluated':5,unreviewed:5};
  return rows.map((item,index)=>({item,index,status:primaryStatusForItem(item),name:String(value(item,'name'))}))
   .sort((a,b)=>{const ak=normalizeStatus(a.status),bk=normalizeStatus(b.status);const ar=Object.prototype.hasOwnProperty.call(rank,ak)?rank[ak]:6;const br=Object.prototype.hasOwnProperty.call(rank,bk)?rank[bk]:6;return (ar-br)||a.name.localeCompare(b.name,undefined,{numeric:true,sensitivity:'base'})||a.index-b.index;})
   .map(x=>x.item);
 }
 return rows.map((item,index)=>({item,index,v:value(item,state.sortKey)})).sort((a,b)=>String(a.v).localeCompare(String(b.v),undefined,{numeric:true,sensitivity:'base'})*dir||a.index-b.index).map(x=>x.item);
}
function normalizeStatus(v){return String(v||'').trim().toLowerCase().replace(/[_-]+/g,' ').replace(/\s+/g,' ');}
function hasPreparationManagement(item){
 const r=item?.record||{};const explicit=normalizeStatus(r.primaryStatus||r.amaStatus||'');if(explicit==='managed')return true;
 const meaningful=v=>v!==undefined&&v!==null&&String(v).trim()!==''&&!['not reviewed','not started','none','unassigned','discovered','not prepared','not exposed'].includes(normalizeStatus(v));
 const prepFields=['readinessStatus','preparationStatus','preparedAt','preparationCompletedAt','preparationId','preparationVersion','alexaDeviceName','exposedName'];
 return prepFields.some(k=>meaningful(r[k]))||(item?.exposure||[]).length>0;
}
function amaOwnedEndpoints(item){return (Array.isArray(item?.exposure)?item.exposure:[]).filter(endpoint=>String(endpoint?.owner||'').toUpperCase()==='AMA');}
function isAmaManaged(item){return item?.record?.approvedForAmazon===true&&item?.amazonInventoryFresh===true&&amaOwnedEndpoints(item).length>0;}
function primaryStatusForItem(item){const r=item?.record||{},ama=amaOwnedEndpoints(item),approved=r.approvedForAmazon===true,fresh=item?.amazonInventoryFresh===true;const supplied=normalizeStatus(r.primaryStatus||r.amaStatus||'');if(isAmaManaged(item))return 'Managed';if(ama.length&&!approved&&fresh)return 'Conflict';if(approved&&fresh&&!ama.length)return 'Attention Required';if(approved&&!fresh)return 'Not Yet Evaluated';if(['conflict','attention required'].includes(supplied))return supplied==='conflict'?'Conflict':'Attention Required';return passesSelectionRequirements(item)?'Eligible':'Excluded';}
function primaryStatusReason(item){const status=primaryStatusForItem(item);if(status==='Managed')return 'Final AMA approval and matching AMA Alexa endpoint confirmed';if(status==='Conflict')return 'An AMA Alexa endpoint exists without a matching final approval record';if(status==='Attention Required')return 'Final exposure approval exists, but the endpoint is missing from the current Alexa inventory';if(status==='Not Yet Evaluated')return 'Final exposure approval exists, but Alexa inventory is not current enough to confirm the connection';const r=item?.record||{},d=item?.d||{};return r.reason||r.statusReason||d.reason||(status==='Eligible'?'Hubitat presentation filter passed':'Hidden by Hubitat presentation filter');}
function primaryStatusClass(status){const s=normalizeStatus(status);if(s==='managed')return 'managed';if(s==='eligible')return 'eligible';if(s==='excluded')return 'excluded';if(s==='conflict')return 'conflict';if(s==='attention'||s==='attention required')return 'attention';return 'not-evaluated';}
function primaryStatusButton(status){return `<button type="button" class="primary-status ${primaryStatusClass(status)}" title="Primary status: ${esc(status)}">${esc(status)}</button>`;}

function toggleInventorySort(kind,key){const state=inventoryState[kind];if(key==='status'){state.sortKey='status';state.sortDir='asc';}else if(state.sortKey===key)state.sortDir=state.sortDir==='asc'?'desc':'asc';else{state.sortKey=key;state.sortDir='asc';}state.page=1;renderInventoryPage(kind);}
function renderInventoryPage(kind){
 const state=inventoryState[kind], rows=filteredInventory(kind), total=rows.length;
 const pages=Math.max(1,Math.ceil(total/state.pageSize));state.page=Math.min(state.page,pages);
 const from=total?(state.page-1)*state.pageSize:0,to=Math.min(from+state.pageSize,total);
 const slice=rows.slice(from,to);
 const body=document.getElementById(kind==='potential'?'potentialRows':'existingRows');
 if(kind==='potential'){
  body.innerHTML=slice.length?slice.map(({id,d,record,exposure,amazonInventoryFresh})=>{
   const name=d.hubitatLabel||d.hubitatName||('Hubitat device '+id);const typeDisplay=(Array.isArray(d.capabilities)?d.capabilities:[]).map(String).filter(c=>activeStage1Capabilities().includes(c)).join(', ')||'—';
   const discovery=d.verificationStatus==='VERIFIED_PRESENT'?'VERIFIED':(d.verificationStatus||'RECORDED').replaceAll('_',' ');
   const prep=record.readinessStatus||record.preparationStatus||(hasPreparationManagement({id,d,record,exposure})?'RECORDED':'NOT REVIEWED');
   const exposed=exposure.length?'OBSERVED':'NOT OBSERVED';
   return `<tr data-id="${esc(id)}" data-search="${esc((name+' '+d.driverType+' '+(d.capabilities||[]).join(' ')).toLowerCase())}" onclick="selectLiveDevice('${esc(id)}')"><td><div class="device-name">${esc(name)}</div><div class="device-meta">Hubitat ID ${esc(id)} · ${esc(d.driverType||'Unknown driver')}</div></td><td class="type">${esc(typeDisplay)}</td><td>${statusPill(discovery,d.presentInHubitat===false?'warn':'ok')}</td><td>${statusPill(prep,Object.keys(record).length?'ok':'warn')}</td><td>${statusPill(exposed,exposure.length?'ok':'neutral')}</td></tr>`;
  }).join(''):'<tr><td colspan="5" class="type">No matching potential devices.</td></tr>';
 }else{
  body.innerHTML=slice.length?slice.map(({id,d,record,exposure,amazonInventoryFresh})=>{
   const name=d.hubitatLabel||d.hubitatName||('Hubitat device '+id);const item={id,d,record,exposure};const managed=hasPreparationManagement(item);const eligible=passesSelectionRequirements(item);
   const primary=primaryStatusForItem(item);
   const reason=primaryStatusReason(item);
   const type=primaryDeviceType({d});const lifecycle=isAmaManaged({id,d,record,exposure,amazonInventoryFresh})?'Alexa verified':(hasPreparationManagement({id,d,record,exposure})?'In process':'Hubitat inventory');
   const issues=Number(record.issueCount??record.issues?.length??d.issueCount??0);
   return `<tr data-id="${esc(id)}" onclick="selectInventoryDevice('${esc(id)}')"><td><div class="device-name">${esc(name)}</div><div class="device-meta">Hubitat ID ${esc(id)}${d.hubitatName&&d.hubitatLabel&&d.hubitatName!==d.hubitatLabel?' · '+esc(d.hubitatName):''}</div></td><td class="type">${esc(type)}</td><td>${primaryStatusButton(primary)}</td><td><span class="issue-link">${esc(reason)}</span>${issues?`<div class="device-meta">${issues} issue${issues===1?'':'s'} · select for details</div>`:''}</td><td>${statusPill(lifecycle,lifecycle==='Exposed'?'ok':'neutral')}</td></tr>`;
  }).join(''):'<tr><td colspan="5" class="type">No matching devices.</td></tr>';
 }
 const pager=document.getElementById(kind+'Pagination');
 pager.innerHTML=`<div class="pagination-info">Showing ${total?from+1:0}–${to} of ${total}</div><div class="pagination-controls"><label for="${kind}PageSize">Rows per page</label><select class="select page-size" id="${kind}PageSize" onchange="setInventoryPageSize('${kind}',this.value)">${[10,25,50,100].map(n=>`<option value="${n}" ${state.pageSize===n?'selected':''}>${n}</option>`).join('')}</select><button class="btn page-btn" ${state.page<=1?'disabled':''} onclick="changeInventoryPage('${kind}',-1)">Previous</button><span class="page-number">Page ${state.page} of ${pages}</span><button class="btn page-btn" ${state.page>=pages?'disabled':''} onclick="changeInventoryPage('${kind}',1)">Next</button></div>`;
 const tableRoot=kind==='potential'?'#potential':'#existing';document.querySelectorAll(tableRoot+' thead .sort-head').forEach(btn=>{const active=btn.dataset.sort===state.sortKey;btn.querySelector('span').textContent=active?(state.sortDir==='asc'?'↑':'↓'):'↕';btn.setAttribute('aria-sort',active?(state.sortDir==='asc'?'ascending':'descending'):'none');});
}
const SUPPORTED_CAPABILITY_CATALOG = [
 {key:'power',hubitat:'Bulb · Light · Switch',identity:'On / off control; Bulb and Light are identity hints, Switch alone is generic on/off',amazon:'Alexa.PowerController',ama:'Implemented — TurnOn, TurnOff, power state reporting',status:'SUPPORTED',match:['switch'],identityCaps:['bulb','light'],note:'Bulb / Light declarations overlap with Switch; count each Hubitat device once.'},
 {key:'brightness',hubitat:'SwitchLevel',identity:'Dimming / brightness; does not by itself prove the device is a bulb',amazon:'Alexa.BrightnessController',ama:'Not implemented',status:'NOT IMPLEMENTED',match:['switchlevel']},
 {key:'color',hubitat:'ColorControl',identity:'Color control (typically hue / saturation / level)',amazon:'Alexa.ColorController',ama:'Not implemented',status:'NOT IMPLEMENTED',match:['colorcontrol']},
 {key:'colorTemp',hubitat:'ColorTemperature',identity:'Tunable-white color temperature',amazon:'Alexa.ColorTemperatureController',ama:'Not implemented',status:'NOT IMPLEMENTED',match:['colortemperature']},
 {key:'thermostat',hubitat:'Thermostat',identity:'Thermostat modes, setpoints, and operating state',amazon:'Alexa.ThermostatController',ama:'Not implemented',status:'NOT IMPLEMENTED',match:['thermostat']},
 {key:'temperature',hubitat:'TemperatureMeasurement',identity:'Measured ambient / device temperature',amazon:'Alexa.TemperatureSensor',ama:'NOT YET FULLY SUPPORTED — sensor capability implementation is incomplete',status:'NOT YET FULLY SUPPORTED',match:['temperaturemeasurement']},
 {key:'motion',hubitat:'MotionSensor',identity:'Motion detected / clear',amazon:'Alexa.MotionSensor',ama:'NOT YET FULLY SUPPORTED — sensor capability implementation is incomplete',status:'NOT YET FULLY SUPPORTED',match:['motionsensor']},
 {key:'contact',hubitat:'ContactSensor',identity:'Contact open / closed',amazon:'Alexa.ContactSensor',ama:'NOT YET FULLY SUPPORTED — current state can be returned when Alexa asks, but AMA does not yet notify Alexa when the contact changes',status:'NOT YET FULLY SUPPORTED',match:['contactsensor']},
 {key:'lock',hubitat:'Lock',identity:'Lock / unlock state and commands',amazon:'Alexa.LockController',ama:'Not implemented',status:'NOT IMPLEMENTED',match:['lock']},
 {key:'humidity',hubitat:'RelativeHumidityMeasurement',identity:'Relative humidity measurement',amazon:'Alexa.HumiditySensor',ama:'NOT YET FULLY SUPPORTED — sensor capability implementation is incomplete',status:'NOT YET FULLY SUPPORTED',match:['relativehumiditymeasurement']},
 {key:'shade',hubitat:'WindowShade',identity:'Shade / blind position and movement',amazon:'Alexa.RangeController or Alexa.ModeController (device semantics required)',ama:'Not implemented',status:'NOT IMPLEMENTED',match:['windowshade']},
 {key:'fan',hubitat:'FanControl',identity:'Fan speed / mode (mapping depends on exposed commands and ranges)',amazon:'Alexa.RangeController or Alexa.ModeController',ama:'Not implemented',status:'NOT IMPLEMENTED',match:['fancontrol']},
 {key:'button',hubitat:'PushableButton · HoldableButton · DoubleTapableButton',identity:'Button events (stateless event model)',amazon:'Alexa.SimpleEventSource',ama:'Not implemented',status:'NOT IMPLEMENTED',match:['pushablebutton','holdablebutton','doubletapablebutton']}
];
function capSetForItem(item){return new Set((item?.d?.capabilities||[]).map(x=>String(x).toLowerCase().replace(/[^a-z0-9]/g,'')));}
function renderSupportedCapabilityCatalog(){
 const body=document.getElementById('supportedCapabilityRows');if(!body)return;
 const items=inventoryState?.potential?.items||[];
 if(!items.length){body.innerHTML='<tr><td colspan="6" class="type">Waiting for live Hubitat inventory…</td></tr>';const summary=document.getElementById('capabilityCatalogSummary');if(summary)summary.textContent='No live inventory loaded';return;}
 const sets=items.map(capSetForItem);
 const rows=SUPPORTED_CAPABILITY_CATALOG.map(row=>{
  let count=0;
  if(row.key==='power') count=sets.filter(c=>c.has('switch')||c.has('bulb')||c.has('light')).length;
  else count=sets.filter(c=>row.match.some(k=>c.has(k))).length;
  const contactAssessment=row.key==='contact'?contactEventReportingAssessment():null;
  const effectiveStatus=contactAssessment?(contactAssessment.level==='supported'?'SUPPORTED':'NOT YET FULLY SUPPORTED'):row.status;
  const explanation=contactAssessment?contactAssessment.note:row.ama;
  const status=effectiveStatus==='SUPPORTED'?'<span class="status ok">SUPPORTED</span>':'<span class="status warn">NOT YET FULLY SUPPORTED</span>';
  const assessment=effectiveStatus==='SUPPORTED'?'<span class="status ok">SUPPORTED BY AMA</span>':'<span class="status warn">NOT YET READY FOR EXPOSURE</span>';
  return `<tr><td><strong>${esc(row.hubitat)}</strong></td><td>${esc(row.identity)}</td><td><code>${esc(row.amazon)}</code></td><td>${esc(explanation)}</td><td><strong>${count}</strong></td><td>${status}<div style="margin-top:5px">${assessment}</div></td></tr>`;
 }).join('');
 body.innerHTML=rows;
 const summary=document.getElementById('capabilityCatalogSummary');if(summary)summary.textContent=`${items.length} live Hubitat devices assessed`;
 const coverage=document.getElementById('capabilityCatalogCoverage');if(coverage){const power=sets.filter(c=>c.has('switch')||c.has('bulb')||c.has('light')).length;const bulb=sets.filter(c=>c.has('bulb')).length;const light=sets.filter(c=>c.has('light')).length;const sw=sets.filter(c=>c.has('switch')).length;coverage.textContent=`Stage 1 working inventory — on/off evidence: ${power} devices · Bulb marker: ${bulb} · Light marker: ${light} · Switch marker: ${sw} (overlap is expected)`;}
}
function renderPotential(snapshot){
 const parentInventory=snapshot.hubitat?.deviceInventory||{};const direct=snapshot.directHubitatInventory||null;const records=snapshot.hubitat?.managementRecords||{};const amazonByDevice=snapshot.hubitat?.amazonInventory?.byDevice||{};const amazonInventoryFresh=snapshot.hubitat?.amazonInventoryStatus?.fresh===true;
 let inventoryEntries=[];
 if(direct&&direct.devices&&typeof direct.devices==='object'){
  inventoryEntries=Object.entries(direct.devices).map(([id,raw])=>{const parent=parentInventory[id]||{};const d={...parent,hubitatDeviceId:String(id),hubitatLabel:raw.hubitatLabel||parent.hubitatLabel||'',hubitatName:raw.hubitatName??parent.hubitatName??'',driverType:raw.driverType||parent.driverType||'Unknown driver',roomName:raw.roomName??parent.roomName??null,roomId:raw.roomId??parent.roomId??null,parentDeviceId:raw.parentId??null,rawHubitatData:raw.rawData||null};return [String(id),d];});
 }else{inventoryEntries=Object.entries(parentInventory);}
 const allRows=inventoryEntries.map(([id,d])=>({id,d,record:records[id]||{},exposure:amazonByDevice[id]||[],amazonInventoryFresh,searchText:[id,d.hubitatLabel,d.hubitatName,d.driverType,(d.capabilities||[]).join(' '),d.roomName||''].join(' ')}));
 completeInventoryRows=allRows;completeInventoryCount=allRows.length;
 const stage1Excluded=allRows.filter(isStage1Excluded);stage1ExcludedCount=stage1Excluded.length;
 const rows=allRows.filter(item=>!isStage1Excluded(item));
 const managed=rows.filter(x=>isAmaManaged(x));
 const available=evaluateSelectionRequirements(rows);
 inventoryState.potential.items=rows;inventoryState.existing.items=rows;
 syncStage1ExclusionControls();
 renderStage1CapabilityControls();renderStage1SpecialControls();
 const dmEcho=document.getElementById('dmExcludeEcho');if(dmEcho)dmEcho.checked=stage1Exclusions.excludeEchoDevices;const dmTiles=document.getElementById('dmExcludeTiles');if(dmTiles)dmTiles.checked=stage1Exclusions.excludeTileDevices;
 const dmExSummary=document.getElementById('dmExclusionSummary');if(dmExSummary)dmExSummary.innerHTML=`${allRows.length} Hubitat devices found · ${stage1Excluded.length} excluded · ${rows.length} remain after exclusions.`;
 const stage1Summary=document.getElementById('stage1ExclusionSummary');if(stage1Summary)stage1Summary.innerHTML=`<strong>Current Stage 1 result:</strong> ${rows.length} devices remain · ${stage1Excluded.length} uniquely excluded · ${allRows.length} devices found. Excluded devices remain in the complete NAS inventory.`;
 document.getElementById('potentialCount').textContent=rows.length;
 document.getElementById('potentialSource').textContent=`${available.length} of ${allRows.length} pass Discovery · ${stage1Excluded.length} excluded · direct retrieval ${esc(formatUsDateTime(direct?.retrievedAt))}`;
 const nasAlexa=snapshot.nas?.alexaDevices||{};
 document.getElementById('existingCount').textContent=Number(nasAlexa.discoveredCount??0);
 document.getElementById('availableCount').textContent=available.length;
 const scanStamp=formatUsDateTime(direct?.retrievedAt||snapshot.hubitat?.inventoryStatus?.lastScan);
 document.getElementById('hubitatInventoryStamp').textContent=`Direct Hubitat inventory · Last checked: ${scanStamp}`;
 document.getElementById('availableInventoryStamp').textContent=`Last evaluated: ${formatUsDateTime(snapshot.generatedAt||snapshot.hubitat?.inventoryStatus?.lastScan)}`;
 document.getElementById('alexaInventoryStamp').textContent=nasAlexa.lastDiscoveryAt?`Alexa discovery confirmed: ${formatUsDateTime(nasAlexa.lastDiscoveryAt)} · ${Number(nasAlexa.discoveredCount??0)} AMA endpoint${Number(nasAlexa.discoveredCount??0)===1?'':'s'}`:`No AMA endpoints confirmed in Alexa discovery`;
 document.getElementById('existingSource').textContent=`${rows.length} after Stage 1 · ${managed.length} managed by AMA · ${available.length} available after Stage 2`;
 const stageDiscoveryCountEl=document.getElementById('stageDiscoveryCount');if(stageDiscoveryCountEl)stageDiscoveryCountEl.textContent=rows.length;const ds=document.getElementById('dmDiscoverySummary');if(ds)ds.textContent=`${available.length} pass selected capabilities · ${rows.length} remain after exclusions`;const ps=document.getElementById('dmPreparationSummary');if(ps)ps.textContent=`${available.length} Discovery candidates · ${available.filter(x=>hasPreparationManagement(x)).length} reviewed`;const es=document.getElementById('dmExposureSummary');if(es)es.textContent=`${rows.filter(x=>hasPreparationManagement(x)).length} devices with preparation records`;
 const stagePreparationCountEl=document.getElementById('stagePreparationCount');if(stagePreparationCountEl)stagePreparationCountEl.textContent=rows.filter(x=>hasPreparationManagement(x)).length;
 const stageExposureCountEl=document.getElementById('stageExposureCount');if(stageExposureCountEl)stageExposureCountEl.textContent=rows.filter(x=>hasPreparationManagement(x)).length;
 renderInventoryPage('potential');renderInventoryPage('existing');renderDriverTypeMappings();renderRawCapabilityCatalog();renderAssignmentRules();renderSupportedCapabilityCatalog();
 const reportCount=document.getElementById('reportDeviceCount');if(reportCount)reportCount.textContent=allRows.length;const missing=rows.filter(x=>!String(x.d.hubitatName||x.d.hubitatLabel||'').trim()).length;const missingEl=document.getElementById('reportMissingNames');if(missingEl)missingEl.textContent=missing;const voiceEl=document.getElementById('reportVoiceConflicts');if(voiceEl)voiceEl.textContent='—';
 if(document.getElementById('dmStagePreparation')?.open)renderLifecycleStage('preparation');
 if(document.getElementById('dmStageExposure')?.open)renderLifecycleStage('exposure');
 renderHubitatRooms();
}
function selectLiveDevice(id){const item=inventoryState.potential.items.find(x=>String(x.id)===String(id));const d=item?.d||{};const name=d.hubitatLabel||d.hubitatName||('Hubitat device '+id);const row=document.querySelector(`#potentialRows tr[data-id=\"${CSS.escape(id)}\"]`);if(row){document.querySelectorAll('#potentialRows tr').forEach(r=>r.classList.remove('selected'));row.classList.add('selected');}document.getElementById('potentialDetail').style.display='grid';document.getElementById('potentialName').textContent=name;const filter=document.getElementById('potentialFilter')?.value||'all';const matches=capabilityMatches({d},filter);document.getElementById('potentialAction').textContent=filter==='all'?'Select a capability filter to inspect only matching capabilities.':`${capabilityFilterLabel(filter)}: ${matches[0]||'No matching capability reported'}`;}
function renderHealth(snapshot){
 const parent=snapshot.hubitat?.parent||{};const nas=snapshot.nas||{};const amazon=snapshot.amazon||{};const monitoring=snapshot.monitoring||{};
 const hubCount=snapshot.directHubitatInventory?.deviceCount??snapshot.hubitat?.inventoryStatus?.deviceCount??0;
 const apiBase=AMA_API_BASE||'Not configured';const callback=snapshot.alexaCallback||{};
 const hubState=parent.version?'CONNECTED':'CHECK STATUS';
 const nasState=nas.status==='ok'?'CONNECTED':'CHECK STATUS';
 const amazonState=amazon.authenticated?'AUTHENTICATED':'CHECK STATUS';
 const influxHealthy=monitoring.writeStatus==='HEALTHY'&&Boolean(monitoring.lastWriteAt);const influxState=influxHealthy?'WRITE VERIFIED':(monitoring.writeStatus||monitoring.healthStatus||'UNKNOWN');
 const influxKind=influxHealthy?'ok':(influxState==='ERROR'||influxState==='UNHEALTHY'?'warn':'neutral');
 const row=([icon,name,desc,state,kind,details=''],coreRow=false)=>`<div class="health${coreRow?' core-connection-row':''}"><div class="healthicon${coreRow?' core-connection-icon':''}">${esc(icon)}</div><div><strong>${esc(name)}</strong><small>${esc(desc)}${details?`<span class="health-detail">${details}</span>`:''}</small></div>${statusPill(state,kind)}</div>`;
 const group=(title,summary,rows,state,kind,open=false,coreRows=false)=>`<details class="status-group" ${open?'open':''}><summary><span class="status-group-title">${esc(title)}</span><span class="status-group-summary">${esc(summary)}</span>${statusPill(state,kind)}</summary><div class="health-list">${rows.map(item=>row(item,coreRows)).join('')}</div></details>`;
 const core=[
  ['⌂','Hubitat C-7 → AMA NAS',`Hubitat Parent v${parent.version||'unknown'} · ${hubCount} devices`,hubState,parent.version?'ok':'warn',
   `FROM: Hubitat C-7 <code>192.168.1.36</code><br>TO: AMA NAS API <code>${esc(apiBase)}</code> · TCP <code>4100</code><br>Direction: Parent app initiates HTTP requests and telemetry posts; NAS returns responses. No Maker API or inbound Hubitat listener is required for this path.<br>Authentication: Bearer AMA API key (value intentionally not displayed)<br>Credential inventory: Settings → Connections &amp; Security<br>Last known AMA API key change: <code>11/17/2026</code><br>Last Tested: <code>${esc(formatUsDateTime(snapshot.integrationTests?.hubitat?.lastTestAt))}</code> · Result: <code>${esc(snapshot.integrationTests?.hubitat?.lastTestStatus||'Not tested')}</code><br><button class="btn ghost health-test" onclick="runConnectionTest('hubitat')">Test Hubitat connection</button>`],
  ['▣','AMA NAS → Amazon account services',`AMA NAS service v${nas.version||'unknown'} · Amazon session ${amazon.authenticated?'validated':'needs attention'}`,amazonState,amazon.authenticated?'ok':'warn',
   `FROM: AMA NAS <code>192.168.1.23</code><br>TO: <code>https://alexa.amazon.com</code> · TCP <code>443</code><br>Purpose: Amazon authentication and household Smart Home inventory.<br>Login proxy: <code>http://192.168.1.23:3456</code> · TCP <code>3456</code> (temporary login flow only; not a REST API)<br><button class="btn ghost health-test" onclick="runConnectionTest('nas')">Test NAS service</button>`],
  ['⇄','Amazon Alexa App / Smart Home → AMA NAS','Account linking and Smart Home directive delivery',callback.lastSuccessAt?'CALLBACK VERIFIED':'AWAITING CALLBACK',callback.lastSuccessAt?'ok':'warn',
   `FROM: Amazon Alexa Smart Home service / account-linking flow<br>TO: <code>https://alexa.e-wiz.com/oauth/authorize</code> and <code>https://alexa.e-wiz.com/oauth/token</code><br>Directive endpoint: <code>https://alexa.e-wiz.com/api/v1/alexa/directive</code><br>Transport: HTTPS · TCP <code>443</code> via Synology reverse proxy to AMA service port <code>4100</code>.<br>Purpose: Alexa app account linking and Smart Home v3 directive relay.<br>Callbacks received: <code>${Number(callback.count||0)}</code> · Successful responses: <code>${Number(callback.successCount||0)}</code><br>Last callback: <code>${esc(formatUsDateTime(callback.lastReceivedAt))}</code> · Last successful response: <code>${esc(formatUsDateTime(callback.lastSuccessAt))}</code><br>Callback evidence is runtime-local and resets when the NAS service restarts.<br><button class="btn ghost health-test" onclick="runConnectionTest('alexa')">Verify Alexa callback</button> <span class="health-test-result">Checks recorded Alexa callback evidence; Amazon must initiate a callback.</span>`],
  ['◈','AMA NAS → InfluxDB',`InfluxDB · ${monitoring.organization||'DundeeHome'} / ${monitoring.bucket||'HubAlexa'}`,influxState,influxKind,
   `FROM: AMA NAS <code>192.168.1.23</code><br>TO: InfluxDB <code>http://192.168.1.12:8086</code> · TCP <code>8086</code><br>Organization: <code>${esc(monitoring.organization||'DundeeHome')}</code><br>Bucket: <code>${esc(monitoring.bucket||'HubAlexa')}</code><br>Authentication: InfluxDB token · credential name <code>AMA-NAS-Writer</code><br>Token value: not displayed; held in NAS environment<br>Credential inventory: Settings → Connections &amp; Security<br>Environment source: <code>/volume1/docker/alexa-manager-advanced/.env</code> · variable <code>INFLUX_TOKEN</code><br>Application reader: <code>/volume1/docker/alexa-manager-advanced/src/config.js</code> · <code>process.env.INFLUX_TOKEN</code><br>Key established: <code>November 10, 2026</code><br>Health check: ${esc(monitoring.healthStatus||'not reported')} · Write status: ${esc(monitoring.writeStatus||'not reported')}<br>Last successful write: <code>${esc(formatUsDateTime(monitoring.lastWriteAt||monitoring.lastSuccessfulWriteAt))}</code><br>Last verified: <code>${esc(formatUsDateTime(monitoring.lastVerifiedAt))}</code> · Result: <code>${esc(monitoring.lastVerifiedStatus||'Not verified')}</code>${monitoring.lastHealthError?`<br>Last health error: ${esc(monitoring.lastHealthError)}`:''}<br><button class="btn ghost health-test" onclick="runConnectionTest('influx')">Test InfluxDB write</button>`]
 ];
 // Only positively verified endpoint checks count as healthy. The Alexa callback route is configuration-only,
 // and the InfluxDB /health probe does not validate its writer credential.
 const verifiedCount=[Boolean(parent.version&&nas.status==='ok'),Boolean(amazon.authenticated),Boolean(callback.lastSuccessAt),influxHealthy].filter(Boolean).length;
 const summaryState=`${verifiedCount} of 4 Healthy`;
 const summaryButton=document.getElementById('coreConnectionButton');if(summaryButton){summaryButton.classList.toggle('ok',verifiedCount===4);summaryButton.classList.toggle('warn',verifiedCount!==4);}
 const summary=document.getElementById('coreConnectionButton');if(summary)summary.textContent=summaryState;
 const moduleButton=document.getElementById('moduleSummaryButton');if(moduleButton){moduleButton.classList.remove('warn');moduleButton.classList.add('ok');moduleButton.textContent='0 Installed';}
 const summaryDetail=document.getElementById('coreConnectionSummary');if(summaryDetail)summaryDetail.textContent='Connection details and validation status are available on the Health page.';
 const coreHtml=group('Core connections','Hubitat → NAS · NAS → Amazon · Alexa → NAS · NAS → InfluxDB',core,`${verifiedCount} of 4 Healthy`,verifiedCount===4?'ok':'warn',true,true);
 document.getElementById('healthStatusGroups').innerHTML=coreHtml;
}
function renderActivity(snapshot){const inv=snapshot.hubitat?.inventoryStatus||{};const direct=snapshot.directHubitatInventory||{};const events=[['Hubitat inventory',direct.deviceCount!=null?`${direct.deviceCount} devices retrieved directly from Hubitat${direct.stale?' (cached)':''}`:(inv.lastScanResult||(inv.deviceCount!=null?`${inv.deviceCount} Hubitat devices in the Parent inventory`:'No Hubitat inventory scan reported')),formatUsDateTime(direct.retrievedAt||inv.lastScan)],['Amazon inventory',`${snapshot.hubitat?.amazonInventoryStatus?.endpointCount??0} Amazon devices · ${snapshot.hubitat?.amazonInventoryStatus?.fresh?'current':'not confirmed current'}`,formatUsDateTime(snapshot.hubitat?.amazonInventoryStatus?.retrievedAt)],['Console snapshot','Live Parent and NAS data received',formatUsDateTime(snapshot.generatedAt)]];document.querySelectorAll('#activity .activity, #overview .activity').forEach(el=>el.innerHTML=events.map(([h,d,t])=>`<div class="event"><i class="dot"></i><div><strong>${esc(h)}</strong><small>${esc(d)}</small></div><time>${esc(t)}</time></div>`).join(''));}
const connectionTestState={};
function setTestResult(key,ok,message){connectionTestState[key]={ok,message,at:new Date().toISOString()};const el=document.getElementById('connectionTestSummary');if(el)el.textContent=message;}
async function runConnectionTest(which){const buttons=[...document.querySelectorAll(`button[onclick=\"runConnectionTest('${which}')\"]`)];buttons.forEach(b=>{b.disabled=true;b.dataset.oldText=b.textContent;b.textContent='Testing…';});try{let ok=false,msg='';if(which==='hubitat'){const result=await apiRequest('/v1/console/test/hubitat',{method:'POST',body:'{}'});ok=result.success===true;msg=ok?'Hubitat-to-NAS communication test succeeded.':'Hubitat-to-NAS communication test failed.';const data=await apiRequest('/v1/console/snapshot');try{data.directHubitatInventory=await apiRequest('/v1/hubitat/inventory');}catch(inventoryError){data.directHubitatInventory=null;data.directHubitatInventoryError=inventoryError.message;}consoleSnapshot=data;renderPotential(data);renderHealth(data);renderActivity(data);}else if(which==='nas'){const data=await apiRequest('/health');ok=data.status==='ok';msg=ok?`AMA NAS service responded (${data.version||'version unknown'}).`:'AMA NAS health check failed.';}else if(which==='alexa'){const data=await apiRequest('/v1/console/snapshot');const cb=data.alexaCallback||{};ok=Number(cb.successCount||0)>0&&Boolean(cb.lastSuccessAt);msg=ok?`Alexa callback verified from recorded successful directive at ${formatUsDateTime(cb.lastSuccessAt)}.`:'No successful Alexa callback is recorded in this NAS runtime. Amazon must initiate the callback; the Console cannot force Amazon to send one.';if(data.connection?.status==='live'){consoleSnapshot=data;renderHealth(data);}}else if(which==='influx'){const result=await apiRequest('/v1/telemetry/test',{method:'POST',body:'{}'});ok=result.success===true;msg=ok?'InfluxDB test write succeeded; writer credentials and write path verified.':`InfluxDB test write failed: ${result.error||result.message||'No success confirmation returned.'}`;const data=await apiRequest('/v1/console/snapshot');consoleSnapshot=data;renderHealth(data);}setTestResult(which,ok,msg);toast(msg);}catch(e){setTestResult(which,false,`${which.toUpperCase()} test failed: ${e.message}`);toast(`${which.toUpperCase()} test failed: ${e.message}`);if(which==='hubitat'||which==='influx'){try{const data=await apiRequest('/v1/console/snapshot');consoleSnapshot=data;renderHealth(data);}catch(_refreshError){}}}finally{buttons.forEach(b=>{b.disabled=false;b.textContent=b.dataset.oldText||'Test';});}}
async function runAllConnectionTests(){const b=document.getElementById('testAllConnections');if(b){b.disabled=true;b.textContent='Testing…';}const order=['hubitat','nas','alexa','influx'];const results=[];for(const key of order){await runConnectionTest(key);results.push([key,connectionTestState[key]?.ok===true]);}const passed=results.filter(x=>x[1]).length;toast(`Connection tests completed: ${passed} of 4 verified. Alexa callback check uses recorded evidence; Amazon initiates the callback.`);if(b){b.disabled=false;b.textContent='Test All';}await loadConsoleSnapshot();}
async function runInfluxTest(){return runConnectionTest('influx');}

let inventoryDomainData={hubitat:null,amazon:null,amazonGroups:null,ama:null,relationships:[]};
function renderDomainRows(target,rows,columns,emptyText){const body=document.getElementById(target);if(!body)return;if(!Array.isArray(rows)||!rows.length){body.innerHTML=`<tr><td colspan="${columns}" class="type">${esc(emptyText)}</td></tr>`;return;}body.innerHTML=rows.map(cells=>`<tr>${cells.map(v=>`<td>${esc(v??'—')}</td>`).join('')}</tr>`).join('');}
function amazonSourceLabel(d){if(d.source)return d.source;const raw=d.raw||{},legacy=raw.legacyAppliance||{},identity=legacy.driverIdentity||raw.driverIdentity||{},ns=String(identity.namespace||'UNKNOWN'),id=String(identity.identifier||''),m=String(d.manufacturer||legacy.manufacturerName||'').toLowerCase();if(ns==='SKILL'&&id==='eyJza2lsbElkIjoiYW16bjEuYXNrLnNraWxsLmM5MjQ5YTJmLWFjNGYtNDMzZC1iMWQzLWQ0MGRmOWU4NWU1YSIsInN0YWdlIjoiZGV2ZWxvcG1lbnQifQ==')return 'AMA';if(ns==='SKILL'&&m==='hubitat')return 'Legacy Echo Skill';if(ns==='AAA'&&m==='amazon')return 'Amazon native';if(ns==='AlexaBridge')return 'Alexa Bridge';if(ns==='SKILL')return 'Other skill';if(ns==='AAA')return 'Amazon ecosystem';return ns==='UNKNOWN'?'Unknown':ns;}
function shortAmazonEntityId(value){const s=String(value||'');return s.startsWith('amzn1.alexa.endpoint')?s.slice('amzn1.alexa.endpoint'.length).replace(/^[:._-]/,''):s;}
function renderInventoryDomains(){const h=inventoryDomainData.hubitat,a=inventoryDomainData.amazon,m=inventoryDomainData.ama;const hubRows=h?Object.values(h.devices||{}):[];const hubMapped=hubRows.map(d=>[d.hubitatDeviceId||d.id,d.hubitatName||d.name,d.hubitatLabel||d.label,d.driverType||d.driver||'—']);['hubitatDomainRows','hubitatInventoryRows'].forEach(id=>renderDomainRows(id,hubMapped,4,'No Hubitat devices returned.'));['hubitatDomainStatus','hubitatInventoryStatus'].forEach(id=>{const el=document.getElementById(id);if(el)el.textContent=h?`${hubRows.length} discovered`:'Unavailable';});if(a){const records=Array.isArray(a.devices)?a.devices:[];document.getElementById('amazonDomainStatus').textContent=`${records.length} observed`;renderDomainRows('amazonDomainRows',records.map(d=>[d.name||d.raw?.friendlyName||d.raw?.displayName||'Unnamed device',shortAmazonEntityId(d.entityId||''),d.entityType||'—',amazonSourceLabel(d)]),4,'Amazon returned no household devices.');}else{document.getElementById('amazonDomainStatus').textContent='Unavailable';renderDomainRows('amazonDomainRows',[],4,'Amazon household inventory unavailable.');}if(m){const records=Array.isArray(m.devices)?m.devices:[];document.getElementById('amaDomainStatus').textContent=`${records.length} registered`;renderDomainRows('amaDomainRows',records.map(d=>[d.endpointId,d.friendlyName,d.backend,d.hubitatDeviceId||'—',d.enabled===false?'Disabled':(d.lastAlexaDiscoveryAt?'Discovery observed':'Registered')]),5,'No AMA endpoints registered.');}else{document.getElementById('amaDomainStatus').textContent='Unavailable';renderDomainRows('amaDomainRows',[],5,'AMA managed inventory unavailable.');}populateRelationshipSelectors();renderRelationships();renderIntelligenceRoomMappings();if(typeof renderHubitatRooms==='function')renderHubitatRooms();}
function populateRelationshipSelectors(){const sets=[['relHubitat',inventoryDomainData.hubitat?Object.values(inventoryDomainData.hubitat.devices||{}).map(d=>({id:String(d.hubitatDeviceId||d.id||''),label:`${d.hubitatName||d.name||'Unnamed'} [${d.hubitatDeviceId||d.id||''}]`})) : []],['relAmazon',inventoryDomainData.amazon?.devices?.map(d=>({id:String(d.entityId||''),label:`${d.name||'Unnamed'} [${shortAmazonEntityId(d.entityId||'')}]`}))||[]],['relAma',inventoryDomainData.ama?.devices?.map(d=>({id:String(d.endpointId||''),label:`${d.friendlyName||'Unnamed'} [${d.endpointId||''}]`}))||[]]];for(const [id,items] of sets){const el=document.getElementById(id);if(!el)continue;const selected=el.value;el.innerHTML='<option value="">— Not linked —</option>'+items.filter(x=>x.id).map(x=>`<option value="${esc(x.id)}">${esc(x.label)}</option>`).join('');if(items.some(x=>x.id===selected))el.value=selected;}}
function relationshipLabel(type,id){if(!id)return '—';const list=type==='hubitat'?Object.values(inventoryDomainData.hubitat?.devices||{}):type==='amazon'?(inventoryDomainData.amazon?.devices||[]):(inventoryDomainData.ama?.devices||[]);const d=list.find(x=>String(type==='hubitat'?(x.hubitatDeviceId||x.id):type==='amazon'?x.entityId:x.endpointId)===String(id));return d?(type==='hubitat'?(d.hubitatName||d.name||id):type==='amazon'?(d.name||id):(d.friendlyName||id)):id;}
function renderRelationships(){const rows=inventoryDomainData.relationships||[],body=document.getElementById('relationshipRows');if(!body)return;document.getElementById('relationshipStatus').textContent=`${rows.length} recorded`;if(!rows.length){body.innerHTML='<tr><td colspan="6" class="type">No explicit device relationships have been recorded.</td></tr>';return;}body.innerHTML=rows.map(r=>{const n=[r.hubitatDeviceId,r.amazonEntityId,r.amaEndpointId].filter(Boolean).length,status=n===3?'Three-way match':'Partial relationship';return `<tr><td>${esc(relationshipLabel('hubitat',r.hubitatDeviceId))}<small class="sub">${esc(r.hubitatDeviceId||'')}</small></td><td>${esc(relationshipLabel('amazon',r.amazonEntityId))}<small class="sub">${esc(r.amazonEntityId||'')}</small></td><td>${esc(relationshipLabel('ama',r.amaEndpointId))}<small class="sub">${esc(r.amaEndpointId||'')}</small></td><td>${esc(status)}</td><td>${esc(formatUsDateTime(r.updatedAt))}</td><td><button class="btn ghost" onclick="deleteInventoryRelationship('${esc(r.relationshipId)}')">Remove</button></td></tr>`;}).join('');}
async function refreshInventoryDomains(){const started=performance.now();const tasks=[['hubitat','/v1/hubitat/inventory'],['amazon','/v1/amazon/inventory'],['amazonGroups','/v1/amazon/groups'],['ama','/v1/devices'],['relationships','/v1/inventory/relationships']];await Promise.all(tasks.map(async([key,path])=>{try{inventoryDomainData[key]=await apiRequest(path);if(key==='ama'&&!Array.isArray(inventoryDomainData.ama.devices))inventoryDomainData.ama={devices:[]};if(key==='relationships')inventoryDomainData.relationships=inventoryDomainData.relationships.relationships||[];}catch(e){inventoryDomainData[key]=key==='relationships'?[]:null;}}));const renderStarted=performance.now();renderInventoryDomains();startupMark('render-inventory-domains',renderStarted);const stamp=inventoryDomainData.amazon?.retrievedAt;const status=document.getElementById('namingAnalysisDataStatus');if(status)status.textContent=stamp?`Amazon inventory cached ${formatUsDateTime(stamp)}`:'Amazon inventory has not yet been retrieved';startupMark('inventory-domains-total',started);}
async function saveInventoryRelationship(){const hubitatDeviceId=document.getElementById('relHubitat').value||null,amazonEntityId=document.getElementById('relAmazon').value||null,amaEndpointId=document.getElementById('relAma').value||null;if([hubitatDeviceId,amazonEntityId,amaEndpointId].filter(Boolean).length<2){toast('Select at least two inventory records to create a relationship.');return;}try{await apiRequest('/v1/inventory/relationships',{method:'POST',body:JSON.stringify({hubitatDeviceId,amazonEntityId,amaEndpointId})});document.getElementById('relationshipEditorStatus').textContent='Relationship saved to the NAS registry.';await refreshInventoryDomains();document.getElementById('relHubitat').value='';document.getElementById('relAmazon').value='';document.getElementById('relAma').value='';toast('Device relationship saved.');}catch(e){toast('Could not save relationship: '+e.message);}}
async function deleteInventoryRelationship(id){if(!confirm('Remove this explicit device relationship?'))return;try{await apiRequest('/v1/inventory/relationships/'+encodeURIComponent(id),{method:'DELETE'});await refreshInventoryDomains();toast('Device relationship removed.');}catch(e){toast('Could not remove relationship: '+e.message);}}
async function refreshAmazonInventoryView(){const outcomes=await Promise.allSettled([apiRequest('/v1/amazon/inventory/refresh',{method:'POST',body:'{}'}),apiRequest('/v1/amazon/groups/refresh',{method:'POST',body:'{}'})]);await refreshInventoryDomains();if(currentExposureCandidates.length)renderNamingAnalysis(currentExposureCandidates);const failures=outcomes.filter(x=>x.status==='rejected').map(x=>x.reason?.message||String(x.reason));if(failures.length)toast('Amazon refresh partially failed: '+failures.join('; ')+'. Cached data remains available.');else toast('Amazon household inventory and Alexa Groups refreshed; Console comparisons updated.');}

async function loadConsoleSnapshot(options={}){
 const loading=document.getElementById('liveLoading');
 if(loading){loading.classList.remove('done','attention');loading.querySelector('strong').textContent='Loading cached AMA inventories…';loading.querySelector('small').textContent='Inventory and exposure worktables load first. Operational status is retrieved afterward.';}
 // Phase 1: fast NAS-cached domains only. No live Parent snapshot and no Alexa status call.
 try{
  if(!options.inventoryAlreadyLoaded)await refreshInventoryDomains();
  const direct=inventoryDomainData.hubitat||null;
  const initial={generatedAt:direct?.retrievedAt||new Date().toISOString(),directHubitatInventory:direct,
    hubitat:{deviceInventory:{},managementRecords:{},amazonInventory:{byDevice:{}},amazonInventoryStatus:{},inventoryStatus:{}},
    nas:{alexaDevices:{registeredCount:0,discoveredCount:0,lastDiscoveryAt:null}},
    connection:{status:direct?'cached':'partial',source:'nas-cache'}};
  consoleSnapshot=initial;
  const potentialStarted=performance.now();renderPotential(initial);startupMark('render-potential-initial',potentialStarted);
  if(currentExposureCandidates.length){const namingStarted=performance.now();renderNamingAnalysis(currentExposureCandidates);startupMark('render-naming-analysis-initial',namingStarted,`${currentExposureCandidates.length} candidates`);}
  setConnection(Boolean(direct),direct?'Cached Hubitat inventory loaded; operational status is loading in the background.':'Hubitat inventory cache is not available; other cached inventories remain usable.');
  if(loading){loading.querySelector('strong').textContent='AMA inventories loaded';loading.querySelector('small').textContent='Inventory and exposure worktables are available. Loading Health and Activity status in the background…';loading.classList.add('done');}
 }catch(e){
  setConnection(false,e.message);
  if(loading){loading.querySelector('strong').textContent='AMA inventory data is partially unavailable';loading.querySelector('small').textContent=e.message+' The Console remains available; operational status will still be attempted.';loading.classList.add('attention');}
 }
 // Phase 2: NAS-local cached status only. This must never wait for a live Hubitat snapshot.
 try{
  const data=await apiRequest('/v1/console/status');
  data.directHubitatInventory=inventoryDomainData.hubitat||null;
  consoleSnapshot=data;
  const statusRenderStarted=performance.now();renderPotential(data);renderHealth(data);renderActivity(data);startupMark('render-status-and-overview',statusRenderStarted);
  refreshAlexaEventGatewayStatus().then(status=>{alexaEventGatewayStatus=status;}).catch(()=>{});
  const stale=!data.directHubitatInventory||data.directHubitatInventory.stale===true||data.connection?.status==='partial';
  const message=!data.directHubitatInventory?'Hubitat inventory cache unavailable.':data.directHubitatInventory.stale?'Showing the last successfully retrieved Hubitat inventory.':'Cached inventory and NAS operational status loaded.';
  setConnection(!stale,message);
  if(loading){loading.querySelector('strong').textContent=stale?'Showing saved or partial data — review status':'AMA Console ready';loading.querySelector('small').textContent=message;loading.classList.toggle('attention',stale);loading.classList.toggle('done',!stale);}
  return data;
 }catch(e){
  setConnection(false,'Inventory loaded, but background operational status is unavailable: '+e.message);
  if(loading){loading.querySelector('strong').textContent='AMA inventories ready; status unavailable';loading.querySelector('small').textContent='Inventory and exposure worktables remain usable. '+e.message;loading.classList.add('attention');}
  return consoleSnapshot;
 }
}
async function refreshHubitatInventory(){try{await apiRequest('/v1/hubitat/inventory/refresh',{method:'POST',body:'{}'});await loadConsoleSnapshot();toast('Complete Hubitat inventory refreshed directly by the NAS.');}catch(e){toast('Hubitat inventory refresh failed: '+e.message);}}
// Apply saved display preferences before loading live data.
loadDisplayMode();
const showFilteredControl=document.getElementById('showFilteredDevices');if(showFilteredControl)showFilteredControl.checked=showFilteredDevices;
// Restore the user's Types disclosure preference.
const typesDisclosure=document.getElementById('policyTypesDisclosure');if(typesDisclosure){typesDisclosure.open=localStorage.getItem(TYPES_DISCLOSURE_KEY)!=='false';typesDisclosure.addEventListener('toggle',()=>{try{localStorage.setItem(TYPES_DISCLOSURE_KEY,String(typesDisclosure.open));}catch(e){}});}
// Refresh Stage 2/3 whenever the user opens a native collapsible section.
// The scripted Save & Continue path also renders explicitly, but a direct click
// on the <summary> element must perform the same handoff.
[['dmStagePreparation','preparation'],['dmStageExposure','exposure']].forEach(([id,stage])=>{
 const section=document.getElementById(id);
 if(section) section.addEventListener('toggle',()=>{if(section.open)renderLifecycleStage(stage);});
});

// Load operational configuration from NAS before the first inventory render.
// This prevents browser-local stale settings from overriding shared AMA policy.
async function initializeConsole(){
 startupDiagnostics.startedAt=performance.now();startupDiagnostics.active=true;
 const initStarted=performance.now();
 const ruleTypeSelect=document.getElementById('newRuleType');if(ruleTypeSelect)ruleTypeSelect.innerHTML='<option value="">Choose primary type…</option>'+PRIMARY_DEVICE_TYPES.map(t=>`<option value="${esc(t)}">${esc(t)}</option>`).join('');
 // Start the independent NAS settings and cached-inventory requests together.
 const settingsStarted=performance.now(),inventoryStarted=performance.now();
 const settingsTask=loadPersistentConsoleSettings().then(v=>{startupMark('settings-load-total',settingsStarted);return v;});
 const inventoryTask=refreshInventoryDomains().then(v=>{startupMark('inventory-fetch-and-render-total',inventoryStarted);return v;});
 const outcomes=await Promise.allSettled([settingsTask,inventoryTask]);
 const settingsResult=outcomes[0];
 if(settingsResult.status==='rejected'){
  const error=settingsResult.reason;consoleSettingsReady=false;
  const policySave=document.getElementById('policySaveState');if(policySave)policySave.textContent='NAS settings unavailable; shared changes cannot be saved.';
  const discoverySave=document.getElementById('dmDiscoverySaveState');if(discoverySave)discoverySave.textContent='Could not load Discovery settings from AMA NAS: '+error.message;
  console.error('Could not load AMA NAS Console settings',error);
 }
 // Settings and inventory are now both ready; render the worktables without refetching inventory.
 const snapshotStarted=performance.now();await loadConsoleSnapshot({inventoryAlreadyLoaded:true});startupMark('console-snapshot-and-background-status',snapshotStarted);
 startupMark('INITIALIZE-CONSOLE-TOTAL',initStarted);
 startupDiagnostics.active=false;
 const total=Number((performance.now()-startupDiagnostics.startedAt).toFixed(1));
 console.info(`[AMA startup] COMPLETE: ${total} ms. Timings above separate API waits, settings migration, inventory rendering, and status rendering.`);
 console.table(startupDiagnostics.events);
}

initializeConsole().catch(error=>{console.error('AMA Console initialization failed',error);});

