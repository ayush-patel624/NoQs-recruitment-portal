import { handleMockRequest } from '../mocks/mockApi';

export const USE_MOCKS = import.meta.env.DEV && import.meta.env.VITE_USE_MOCKS !== 'false';

type TokenRefresher = () => Promise<string | null>;

let refreshHandler: TokenRefresher | null = null;
let inFlightRefresh: Promise<string | null> | null = null;

export function registerTokenRefresher(fn: TokenRefresher | null) {
  refreshHandler = fn;
}

async function runSingleFlightRefresh(): Promise<string | null> {
  if (!refreshHandler) return null;
  if (!inFlightRefresh) {
    inFlightRefresh = refreshHandler().finally(() => {
      inFlightRefresh = null;
    });
  }
  return inFlightRefresh;
}

async function fetchWithRefresh(path: string, init: RequestInit, token?: string): Promise<Response> {
  const send = (authToken?: string) => {
    const headers = new Headers(init.headers);
    if (authToken) headers.set('Authorization', `Bearer ${authToken}`);
    if (typeof init.body === 'string' && !headers.has('Content-Type')) {
      headers.set('Content-Type', 'application/json');
    }
    return fetch(`/api${path}`, { ...init, headers });
  };

  let res = await send(token);
  if (res.status === 401 && !path.startsWith('/auth/')) {
    const nextToken = await runSingleFlightRefresh();
    if (nextToken) {
      res = await send(nextToken);
    }
  }
  return res;
}

export async function api<T>(path: string, init: RequestInit = {}, token?: string): Promise<T> {
  if (USE_MOCKS) {
    return handleMockRequest<T>(path, init, token);
  }

  const res = await fetchWithRefresh(path, init, token);
  if (!res.ok) throw await res.json().catch(() => ({ status: res.status }));
  return (res.status === 204 ? undefined : await res.json()) as T;
}

export async function apiBlob(path: string, token?: string): Promise<{ blob: Blob; fileName?: string }> {
  if (USE_MOCKS) {
    const blob = await handleMockRequest<Blob>(path, { method: 'GET' }, token);
    return { blob };
  }

  const res = await fetchWithRefresh(path, { method: 'GET' }, token);
  if (!res.ok) throw await res.json().catch(() => ({ status: res.status }));
  const disposition = res.headers.get('Content-Disposition') ?? '';
  const match = disposition.match(/filename="?([^"]+)"?/i);
  return { blob: await res.blob(), fileName: match?.[1] };
}
