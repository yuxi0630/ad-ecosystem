import { request } from './request.js';
export const listBusiness = k => request('/console/' + k);
export const saveBusiness = (k, body) => request('/console/' + k, {
  method: 'POST',
  body
});
export const deleteBusiness = (k, id) => request('/console/' + k, {
  method: 'DELETE',
  body: {
    id
  }
});
