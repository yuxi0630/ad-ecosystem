import { request } from './request.js';
export const getData = path => request('/' + path);
