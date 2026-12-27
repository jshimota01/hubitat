import { getAmazonRemote, amazonStatus } from './amazon-auth.js';

/**
 * Explicit, read-only retrieval of Amazon voice history using the authenticated
 * alexa-remote2 session. The library's historical v2 method is intentionally
 * bypassed because Amazon replaced that endpoint with the GET customer-history
 * endpoint. No persistence, filtering, deduplication, or Hubitat forwarding occurs.
 */
function remoteGet(remote, url, flags = {}) {
  return new Promise((resolve, reject) => {
    remote.httpsGet(url, (error, result) => error ? reject(error) : resolve(result), flags);
  });
}

export async function refreshAmazonVoiceHistory() {
  const remote = getAmazonRemote();
  if (!remote || !amazonStatus().authenticated) {
    throw new Error('Amazon account is not authenticated. Complete Amazon login first.');
  }
  if (typeof remote.httpsGet !== 'function' || !remote.csrf) {
    throw new Error('The authenticated Amazon client is missing the required HTTP session or CSRF token.');
  }

  const startedAt = Date.now();
  const activityPageUrl = 'https://www.amazon.com/alexa-privacy/apd/activity?disableGlobalNav=true&ref=activityHistory';
  const activityPage = await remoteGet(remote, activityPageUrl, { handleAsText: true });
  const csrfMatch = /meta name="csrf-token" content="([^"]+)"/.exec(String(activityPage || ''));
  if (!csrfMatch?.[1]) throw new Error('Amazon activity page did not provide a voice-history CSRF token.');

  const startTime = 0;
  const endTime = 2147483647000;
  const query = new URLSearchParams({
    startTime: String(startTime),
    endTime: String(endTime),
    recordType: 'VOICE_HISTORY',
    maxRecordSize: '50'
  });
  const historyUrl = `https://www.amazon.com/alexa-privacy/apd/rvh/customer-history-records?${query}`;
  const history = await remoteGet(remote, historyUrl, {
    method: 'GET',
    headers: {
      authority: 'www.amazon.com',
      'anti-csrftoken-a2z': csrfMatch[1],
      csrf: remote.csrf,
      referer: activityPageUrl
    }
  });

  const records = Array.isArray(history?.customerHistoryRecords) ? history.customerHistoryRecords : [];
  return {
    source: 'amazon:customer-history-records',
    retrievedAt: new Date().toISOString(),
    durationMs: Date.now() - startedAt,
    requestedRange: { startTime, endTime },
    recordType: 'VOICE_HISTORY',
    maxRecordSize: 50,
    count: records.length,
    records,
    responseKeys: history && typeof history === 'object' ? Object.keys(history) : []
  };
}
