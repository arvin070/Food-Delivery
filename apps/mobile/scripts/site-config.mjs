import { readFileSync } from 'node:fs';

export function validateSiteUrl(value, { allowDevelopment = false, allowEmpty = false } = {}) {
  if (value === '' && allowEmpty) return '';
  let url;
  try { url = new URL(value); } catch { throw new Error('Enter the complete HTTPS website address.'); }
  if (url.username || url.password || url.search || url.hash || url.pathname !== '/') {
    throw new Error('Use the website origin only, without credentials, a path, query, or fragment.');
  }
  const local = /^(localhost|127\.0\.0\.1|10(?:\.\d{1,3}){3}|192\.168(?:\.\d{1,3}){2}|172\.(?:1[6-9]|2\d|3[01])(?:\.\d{1,3}){2})$/.test(url.hostname);
  if (url.protocol !== 'https:' && !(allowDevelopment && local && url.protocol === 'http:')) {
    throw new Error('Use HTTPS. Only debug builds may use HTTP on a private development network.');
  }
  if (!allowDevelopment && (local || url.hostname === '[::1]' || url.hostname.endsWith('.local'))) {
    throw new Error('Release builds need a public HTTPS website address.');
  }
  return url.origin;
}

export function readSiteConfig(path, { debug = false } = {}) {
  const data = JSON.parse(readFileSync(path, 'utf8'));
  return { url: validateSiteUrl(data.url, { allowDevelopment: debug, allowEmpty: debug }) };
}
