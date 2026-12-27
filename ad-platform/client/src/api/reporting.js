import { request } from './request.js';
import { businessDate } from '../utils.js';
import { getMember } from './member.js';

export const getReports = range => request('/statistics?' + query(range)).then(rows => rows.map(row => ({ ...row, date: businessDate(row.date) })));
export const getReportOptions = () => request('/reporting/options');
const query = params => new URLSearchParams(Object.entries(params).filter(([, value]) => value !== '' && value != null));
export const getBillingRecords = params => request('/billing/records?' + query(params));
export async function getStatementHistory(params, admin = false) {
  const data = await request('/settlements/history?' + query(params));
  const missing = [...new Set(data.items.filter(row => !row.websiteUrl && row.memberId != null).map(row => row.memberId))];
  const websites = new Map();
  if (missing.length) {
    const members = admin ? await Promise.allSettled(missing.map(id => getMember(true, id)))
      : await Promise.allSettled([getMember(false)]);
    for (const result of members) {
      if (result.status === 'fulfilled') websites.set(String(result.value.id), result.value.website_url);
    }
  }
  return { ...data, items: data.items.map(row => ({ ...row, period: businessDate(row.period),
    websiteUrl: row.websiteUrl || websites.get(String(row.memberId)) })) };
}
export const getStatementRecords = (id, page = 1) => request(`/settlements/${encodeURIComponent(id)}/records?` + query({ page, pageSize: 10 }));
