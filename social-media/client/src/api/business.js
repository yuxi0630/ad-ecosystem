import { request } from './request.js';
export const getData = path => request('/' + path);
export const mutate = (path, body, method = 'POST') => request('/' + path, {
  method,
  body
});
