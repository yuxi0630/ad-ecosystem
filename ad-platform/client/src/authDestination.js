import { roleHome } from './constants.js';

// Accept only internal destinations and avoid returning to an authentication page.
export function authDestination(value, fallback = '/') {
  if (typeof value !== 'string' || !value.startsWith('/') || value.startsWith('//')) return fallback;
  try {
    const url = new URL(value, 'https://platform.invalid');
    if (url.origin !== 'https://platform.invalid' || ['/login', '/register'].includes(url.pathname.replace(/\/$/, ''))) return fallback;
    return url.pathname + url.search + url.hash;
  } catch { return fallback; }
}

export function loginDestination(value, role) {
  const home = roleHome[role] || '/';
  const destination = authDestination(value, home);
  const pathname = new URL(destination, 'https://platform.invalid').pathname;
  const section = pathname.split('/')[1];
  const requiredRole = { admin: 'ADMIN', advertiser: 'ADVERTISER', publisher: 'PUBLISHER' }[section];
  if (requiredRole && requiredRole !== role) return home;
  if (pathname === '/membership' && !['ADVERTISER', 'PUBLISHER'].includes(role)) return home;
  if (pathname === '/forbidden') return home;
  return destination;
}
