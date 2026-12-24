import { request } from './request.js';
import { getMember } from './member.js';
import { dateInputValue } from '../utils.js';

function adTimestamp(value, label, endOfDay = false) {
  if (!value) return null;
  const dateOnly = /^\d{4}-\d{2}-\d{2}$/.test(value);
  const timestamp = dateOnly ? value + (endOfDay ? 'T23:59:59.999' : 'T00:00:00') : value;
  if (!Number.isFinite(Date.parse(timestamp)) || (dateOnly && dateInputValue(timestamp) !== value)) {
    throw new Error(label + '无效，请重新选择。');
  }
  return dateOnly ? new Date(timestamp).toISOString() : value;
}

async function listAdminAds() {
  const rows = visibleAds(await request('/admin/ads'));
  const missing = row => !row.applicantWebsite || !row.advertiserUsername;
  const memberIds = [...new Set(rows.filter(missing).map(row => row.advertiserId).filter(Boolean))];
  if (!memberIds.length) return rows;

  const applicants = new Map();
  // Older platform versions return the member ID but omit the display fields.
  const members = await Promise.allSettled(memberIds.map(id => getMember(true, id)));
  members.forEach((result, index) => {
    if (result.status === 'fulfilled') applicants.set(memberIds[index], result.value);
  });
  return rows.map(row => {
    const applicant = missing(row) && applicants.get(row.advertiserId);
    return applicant ? {
      ...row,
      applicantWebsite: row.applicantWebsite || applicant.website_name,
      advertiserUsername: row.advertiserUsername || applicant.account?.username,
    } : row;
  });
}

function visibleAds(rows) {
  return rows.filter(row => !['WITHDRAWN', 'DELETED'].includes(row.auditStatus));
}

export function listBusiness(kind, role, from, to) {
  if (kind === 'ads') return role === 'ADMIN' ? listAdminAds() : request('/ads').then(visibleAds);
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
    const { siteId, title, status } = body;
    const positionCode = body.positionCode || body.code;
    const path = '/ad-slots' + (body.id ? '/' + encodeURIComponent(body.id) : '');
    return request(path, { method: body.id ? 'PUT' : 'POST', body: { siteId: siteId || null, title, positionCode, status } });
  }
  if (kind === 'interests') return request('/admin/interests/' + encodeURIComponent(body.id) + '/rebuild', { method: 'POST' });
  const path = '/ads' + (body.id ? '/' + encodeURIComponent(body.id) : '');
  if (role === 'ADMIN') {
    return request('/admin' + path + '/audit', { method: 'POST', body: { result: body.auditStatus, reason: body.reason } });
  }
  if (action === 'delivery') return request(path + '/status', { method: 'PUT', body: { status: body.deliveryStatus } });
  if (action === 'submit') return request(path + '/submit', { method: 'POST' });
  const { productId, title, description, imageUrl, billingType, unitPrice, totalBudget, startTime, endTime, slotFormat, creativeSize } = body;
  const start = adTimestamp(startTime, '开始日期');
  const end = adTimestamp(endTime, '结束日期', true);
  if (start && end && Date.parse(end) <= Date.parse(start)) {
    throw new Error('结束时间须晚于开始时间。');
  }
  return request(path, {
    method: body.id ? 'PUT' : 'POST',
    body: {
      productId, title, description, imageUrl, billingType, unitPrice, totalBudget, slotFormat, creativeSize,
      startTime: start,
      endTime: end,
    }
  });
}

export const deleteBusiness = (id, kind) => request((kind === 'slots' ? '/ad-slots/' : '/admin/interests/') + encodeURIComponent(id), { method: 'DELETE' });

export const interestDetail = id => request('/admin/interests/' + encodeURIComponent(id));

export function chargeDetails(report) {
  const params = new URLSearchParams({
    from: report.date, to: report.date, adId: report.adId, mediaSiteId: report.mediaSiteId, slotId: report.slotId,
  });
  return request('/statistics/charges?' + params);
}
