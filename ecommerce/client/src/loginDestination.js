export function loginDestination(target, role) {
  if (typeof target === 'string' && target.startsWith('/') &&
      !target.startsWith('//') && !target.includes('\\') &&
      !Array.from(target).some(char => char.charCodeAt(0) <= 32 || char.charCodeAt(0) === 127) &&
      !/^\/(login|register)(?:[/?#]|$)/.test(target)) {
    return target;
  }
  return role === 'MERCHANT' ? '/merchant' : '/';
}
