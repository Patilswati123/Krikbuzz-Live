import axios from 'axios';

const rawApiBase = (import.meta.env.VITE_API_BASE_URL || '').trim().replace(/\/+$/, '');

const apiClient = axios.create({
  baseURL: rawApiBase,
  headers: {
    'Content-Type': 'application/json',
  },
  timeout: 15000,
});

apiClient.interceptors.request.use((config) => {
  const token = localStorage.getItem('krikbuzz_token');
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

export function getWebSocketUrl(matchId, since = 0) {
  const rawWsBase = (import.meta.env.VITE_WS_BASE_URL || '').trim().replace(/\/+$/, '');
  if (rawWsBase) {
    return `${rawWsBase}/ws?matchId=${encodeURIComponent(matchId)}&since=${since}`;
  }
  if (rawApiBase) {
    const converted = rawApiBase.replace(/^http/i, (m) => (m.toLowerCase() === 'https' ? 'wss' : 'ws'));
    return `${converted}/ws?matchId=${encodeURIComponent(matchId)}&since=${since}`;
  }
  const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
  return `${protocol}//${window.location.host}/ws?matchId=${encodeURIComponent(matchId)}&since=${since}`;
}

export function extractErrorMessage(error, fallback = 'Something went wrong. Please try again.') {
  const data = error?.response?.data;
  if (data?.message) {
    return data.message;
  }
  if (data?.details && typeof data.details === 'object') {
    const first = Object.values(data.details)[0];
    if (first) return String(first);
  }
  if (error?.message) {
    return error.message;
  }
  return fallback;
}

export default apiClient;
