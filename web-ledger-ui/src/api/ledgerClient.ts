// Live REST bridge client for the embedded Realmforge WebGUI 2 Ledger.
// Falls back cleanly to standalone mock mode when no session hash token is present.

export function getSessionToken(): string {
  if (typeof window === 'undefined') return '';
  return window.location.hash ? window.location.hash.slice(1).trim() : '';
}

export function isEmbeddedLedger(): boolean {
  return getSessionToken().length > 0;
}

async function apiRequest<T = any>(path: string, options: RequestInit = {}): Promise<T> {
  const token = getSessionToken();
  const headers: Record<string, string> = {
    'Content-Type': 'application/json',
    ...(options.headers as Record<string, string> | undefined),
  };
  if (token) {
    headers['X-BC-Token'] = token;
    headers['X-Ledger-Token'] = token;
  }
  const res = await fetch(path, { ...options, headers });
  const text = await res.text();
  let data: any = {};
  try {
    data = text ? JSON.parse(text) : {};
  } catch {
    data = { raw: text };
  }
  if (!res.ok) {
    throw new Error(data?.error || data?.message || `HTTP ${res.status}`);
  }
  return data as T;
}

export async function ackReady(): Promise<void> {
  if (!isEmbeddedLedger()) return;
  try {
    await apiRequest('/api/ready', { method: 'POST', body: '{}' });
  } catch {
    // Ignore readiness retry noise
  }
}

export function fetchSnapshot(): Promise<any> {
  return apiRequest('/api/ledger/snapshot', { method: 'GET' });
}

export function fetchGearCatalog(): Promise<{ items: Array<{ id: string; name: string; mod: string; category: string }> }> {
  return apiRequest('/api/catalog/gear', { method: 'GET' });
}

// Realm & Holdings
export function saveHeraldry(heraldry: any): Promise<any> {
  return apiRequest('/api/realm/heraldry', { method: 'POST', body: JSON.stringify(heraldry) });
}

export function saveHoldBlueprint(holdId: string, blueprint: any): Promise<any> {
  return apiRequest(`/api/holds/${encodeURIComponent(holdId)}/blueprint`, {
    method: 'POST',
    body: JSON.stringify(blueprint),
  });
}

export function buildInfra(holdId: string, category: string): Promise<any> {
  return apiRequest(`/api/holds/${encodeURIComponent(holdId)}/infra/build`, {
    method: 'POST',
    body: JSON.stringify({ category }),
  });
}

export function chooseInfraCharter(holdId: string, infraId: string, charterId: string): Promise<any> {
  return apiRequest(`/api/holds/${encodeURIComponent(holdId)}/infra/${encodeURIComponent(infraId)}/charter`, {
    method: 'POST',
    body: JSON.stringify({ charterId }),
  });
}

export function upgradeInfra(holdId: string, infraId: string): Promise<any> {
  return apiRequest(`/api/holds/${encodeURIComponent(holdId)}/infra/${encodeURIComponent(infraId)}/upgrade`, {
    method: 'POST',
    body: '{}',
  });
}

export function deconstructInfra(holdId: string, infraId: string): Promise<any> {
  return apiRequest(`/api/holds/${encodeURIComponent(holdId)}/infra/${encodeURIComponent(infraId)}`, {
    method: 'DELETE',
  });
}

export function setGarrisonTemplate(holdId: string, templateId: string): Promise<any> {
  return apiRequest(`/api/holds/${encodeURIComponent(holdId)}/garrison/template`, {
    method: 'POST',
    body: JSON.stringify({ templateId }),
  });
}

export function reinforceGarrison(holdId: string): Promise<any> {
  return apiRequest(`/api/holds/${encodeURIComponent(holdId)}/garrison/reinforce`, {
    method: 'POST',
    body: '{}',
  });
}

export function musterFromGarrison(holdId: string): Promise<any> {
  return apiRequest(`/api/holds/${encodeURIComponent(holdId)}/garrison/muster-regiment`, {
    method: 'POST',
    body: '{}',
  });
}

// Templates
export function saveRegimentTemplate(template: any): Promise<any> {
  return apiRequest('/api/templates/regiment', { method: 'POST', body: JSON.stringify(template) });
}

export function deleteRegimentTemplate(id: string): Promise<any> {
  return apiRequest(`/api/templates/regiment/${encodeURIComponent(id)}`, { method: 'DELETE' });
}

export function saveGarrisonTemplate(template: any): Promise<any> {
  return apiRequest('/api/templates/garrison', { method: 'POST', body: JSON.stringify(template) });
}

export function deleteGarrisonTemplate(id: string): Promise<any> {
  return apiRequest(`/api/templates/garrison/${encodeURIComponent(id)}`, { method: 'DELETE' });
}

// Military & Battalions
export function setDirective(directive: string): Promise<any> {
  return apiRequest('/api/military/directive', { method: 'POST', body: JSON.stringify({ directive }) });
}

export function musterRegiment(payload: any): Promise<any> {
  return apiRequest('/api/military/muster', { method: 'POST', body: JSON.stringify(payload) });
}

export function replenishRegiment(id: string): Promise<any> {
  return apiRequest(`/api/military/regiments/${encodeURIComponent(id)}/replenish`, {
    method: 'POST',
    body: '{}',
  });
}

export function createBattalion(payload: any): Promise<any> {
  return apiRequest('/api/military/battalions', { method: 'POST', body: JSON.stringify(payload) });
}

export function setBattalionSpec(id: string, specialization: string): Promise<any> {
  return apiRequest(`/api/military/battalions/${encodeURIComponent(id)}/spec`, {
    method: 'POST',
    body: JSON.stringify({ specialization }),
  });
}

export function updateBattalionMembers(id: string, regimentIds: string[]): Promise<any> {
  return apiRequest(`/api/military/battalions/${encodeURIComponent(id)}/members`, {
    method: 'POST',
    body: JSON.stringify({ regimentIds }),
  });
}

export function saveBattalionFormation(id: string, formationPreset: string, placements: any[]): Promise<any> {
  return apiRequest(`/api/military/battalions/${encodeURIComponent(id)}/formation`, {
    method: 'POST',
    body: JSON.stringify({ formationPreset, placements }),
  });
}

export function issueBattalionOrder(id: string, order: string): Promise<any> {
  return apiRequest(`/api/military/battalions/${encodeURIComponent(id)}/order`, {
    method: 'POST',
    body: JSON.stringify({ order }),
  });
}

// Economy & Convoys
export function dispatchConvoy(payload: any): Promise<any> {
  return apiRequest('/api/economy/convoys/dispatch', { method: 'POST', body: JSON.stringify(payload) });
}

export function updateConvoyEscorts(id: string, escortRegimentIds: string[]): Promise<any> {
  return apiRequest(`/api/economy/convoys/${encodeURIComponent(id)}/escorts`, {
    method: 'POST',
    body: JSON.stringify({ escortRegimentIds }),
  });
}

export function updateConvoyWaypoints(id: string, payload: any): Promise<any> {
  return apiRequest(`/api/economy/convoys/${encodeURIComponent(id)}/waypoints`, {
    method: 'POST',
    body: JSON.stringify(payload),
  });
}

export function buyMarketCommodity(commodityId: string, qty: number): Promise<any> {
  return apiRequest('/api/economy/market/buy', {
    method: 'POST',
    body: JSON.stringify({ commodityId, qty }),
  });
}

// Diplomacy & Covert Ops
export function executeDecree(realmId: string, payload: any): Promise<any> {
  return apiRequest(`/api/diplomacy/${encodeURIComponent(realmId)}/decree`, {
    method: 'POST',
    body: JSON.stringify(payload),
  });
}

// Personal Journey
export function pledgeFaith(faithId: string): Promise<any> {
  return apiRequest('/api/personal/faith/pledge', { method: 'POST', body: JSON.stringify({ faithId }) });
}

export function toggleAscendancyRune(nodeId: string, action: 'unlock' | 'refund' | 'reset'): Promise<any> {
  return apiRequest('/api/personal/ascendancy/rune', {
    method: 'POST',
    body: JSON.stringify({ nodeId, action }),
  });
}

export function bindCalling(payload: any): Promise<any> {
  return apiRequest('/api/personal/ascendancy/calling', {
    method: 'POST',
    body: JSON.stringify(payload),
  });
}

export function equipTitle(title: string): Promise<any> {
  return apiRequest('/api/personal/title', { method: 'POST', body: JSON.stringify({ title }) });
}

// Xaero Map & Cycle
export function openXaeroMap(payload: any = {}): Promise<any> {
  return apiRequest('/api/xaero/focus', { method: 'POST', body: JSON.stringify(payload) });
}

export function postLegacyAction(payload: any): Promise<any> {
  return apiRequest('/api/action', { method: 'POST', body: JSON.stringify(payload) });
}

export function fetchDoctrineWorkshopUrl(): Promise<{ url: string }> {
  return apiRequest('/api/doctrine/workshop', { method: 'GET' });
}

export function advanceCycle(): Promise<any> {
  return apiRequest('/api/cycle/advance', { method: 'POST', body: '{}' });
}
