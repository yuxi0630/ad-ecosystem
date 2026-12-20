import { request } from './request.js';

export function listBusiness(kind, role, from, to) {
  if (kind === 'ads') return request(role === 'ADMIN' ? '/admin/ads' : '/ads');
  if (kind === 'slots') return request('/ad-slots');
  if (kind === 'interests') return request('/admin/interests').then(rows => rows.map(row => ({
    ...row, title: '访客兴趣档案', time: String(row.time),
  })));
  if (kind === 'settlements') return request('/settlements').then(rows => rows.map(row => ({
    ...row, title: row.kind === 'PUBLISHER' ? '媒体收益账单' : '投放商账单', date: row.period,
  })));
  const params = new URLSearchParams();
  if (kind === 'trend') params.set('daily', 'true');
  if (from) params.set('from', from);
  if (to) params.set('to', to);
  return request('/statistics?' + params).then(rows => rows.map(row => ({
    ...row, id: [row.date, row.adId, row.mediaSiteId, row.slotId].join(':'), ctr: row.ctr + '%',
  })));
}

export function saveBusiness(kind, body, role, action) {
  if (kind === 'slots') {
    const { siteId, title, format, size, status } = body;
    const path = '/ad-slots' + (body.id ? '/' + encodeURIComponent(body.id) : '');
    return request(path, { method: body.id ? 'PUT' : 'POST', body: { siteId: siteId || null, title, format, size, status } });
  }
  if (kind === 'interests') return request('/admin/interests/' + encodeURIComponent(body.id) + '/rebuild', { method: 'POST' });
  const path = '/ads' + (body.id ? '/' + encodeURIComponent(body.id) : '');
  if (role === 'ADMIN') {
    return request('/admin' + path + '/audit', { method: 'POST', body: { result: body.auditStatus, reason: body.reason } });
  }
  if (action === 'delivery') return request(path + '/status', { method: 'PUT', body: { status: body.deliveryStatus } });
  if (action === 'submit') return request(path + '/submit', { method: 'POST' });
  const { productId, title, description, imageUrl, billingType, unitPrice, totalBudget, startTime, endTime, slotFormat, creativeSize } = body;
  return request(path, {
    method: body.id ? 'PUT' : 'POST',
    body: {
      productId, title, description, imageUrl, billingType, unitPrice, totalBudget, slotFormat, creativeSize,
      startTime: startTime ? new Date(startTime + 'T00:00:00').toISOString() : null,
      endTime: endTime ? new Date(endTime + 'T00:00:00').toISOString() : null,
    }
  });
}

export const deleteBusiness = id => request('/admin/interests/' + encodeURIComponent(id), { method: 'DELETE' });

export const interestDetail = id => request('/admin/interests/' + encodeURIComponent(id));

export function chargeDetails(report) {
  const params = new URLSearchParams({
    from: report.date, to: report.date, adId: report.adId, mediaSiteId: report.mediaSiteId, slotId: report.slotId,
  });
  return request('/statistics/charges?' + params);
}
