import { businessDate } from '../../utils.js';

export const number = value => Number(value || 0).toLocaleString('zh-CN');
export const money = value => '¥' + Number(value || 0).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 11 });
export const rate = row => Number(row.impressions) ? (100 * Number(row.clicks) / Number(row.impressions)).toFixed(2) + '%' : '—';
export const cost = row => Number(row.clicks) ? '¥' + (Number(row.spend) / Number(row.clicks)).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 4 }) : '—';
const measures = ['impressions', 'clicks', 'spend', 'revenue', 'platformRevenue'];

export function total(rows) {
  return rows.reduce((sum, row) => {
    measures.forEach(key => { sum[key] += Number(row[key] || 0); });
    return sum;
  }, Object.fromEntries(measures.map(key => [key, 0])));
}

export function groupReports(rows, dimension) {
  const groups = new Map();
  for (const row of rows) {
    const id = String(dimension === 'date' ? businessDate(row.date) : dimension === 'ad' ? row.adId : dimension === 'advertiser' ? row.advertiserId : dimension === 'website' ? row.mediaSiteId : row.slotId);
    if (!groups.has(id)) {
      const title = dimension === 'date' ? businessDate(row.date) : dimension === 'ad' ? row.title || `广告 #${row.adId}`
        : dimension === 'advertiser' ? row.advertiserName || `商家 #${row.advertiserId}`
        : dimension === 'website' ? row.websiteName || '未命名网站' : row.slotTitle || `广告位 #${row.slotId}`;
      groups.set(id, { id, title, advertiserName: row.advertiserName, websiteName: row.websiteName, slotFormat: row.slotFormat, rows: [] });
    }
    groups.get(id).rows.push(row);
  }
  return [...groups.values()].map(group => ({ ...group, ...total(group.rows) }))
    .sort((a, b) => dimension === 'date' ? b.id.localeCompare(a.id) : b.impressions - a.impressions || a.id.localeCompare(b.id));
}

export function reportRange(days = 30) {
  const to = new Date().toLocaleDateString('en-CA', { timeZone: 'Asia/Shanghai' });
  const start = new Date(to + 'T00:00:00Z');
  start.setUTCDate(start.getUTCDate() - days + 1);
  return { from: start.toISOString().slice(0, 10), to };
}

export function dailyReports(rows, from, to) {
  const byDay = new Map(groupReports(rows, 'date').map(row => [row.id, row]));
  const days = [];
  for (let day = new Date(from + 'T00:00:00Z'); day.toISOString().slice(0, 10) <= to; day.setUTCDate(day.getUTCDate() + 1)) {
    const date = day.toISOString().slice(0, 10);
    days.push({ ...total([]), ...byDay.get(date), date });
  }
  return days;
}

export function validRange(range) {
  if (!range.from || !range.to) return false;
  const from = new Date(range.from + 'T00:00:00Z');
  const to = new Date(range.to + 'T00:00:00Z');
  const limit = new Date(from);
  limit.setUTCFullYear(limit.getUTCFullYear() + 1);
  if (limit.getUTCMonth() !== from.getUTCMonth()) limit.setUTCDate(0);
  return Number.isFinite(+from) && Number.isFinite(+to) && from.toISOString().slice(0, 10) === range.from
    && to.toISOString().slice(0, 10) === range.to && from <= to && to <= limit;
}

export function matchesFilters(row, filters) {
  return ['adId', 'advertiserId', 'mediaSiteId', 'slotId'].every(key => !filters[key] || String(row[key]) === String(filters[key]));
}

export function reportGroups(rows, dimension, directory, filters) {
  const groups = groupReports(rows, dimension);
  const ids = new Set(groups.map(group => group.id));
  // Include visible ads/positions with no activity so a zero-delivery campaign remains inspectable.
  const options = dimension === 'ad' ? directory.ads : dimension === 'slot' ? directory.slots : [];
  for (const option of options || []) {
    const row = dimension === 'ad' ? { ...option, adId: option.id } : { ...option, slotId: option.id };
    if (!matchesFilters(row, filters) || ids.has(String(option.id))) continue;
    groups.push({ ...option, id: String(option.id), rows: [], ...total([]) });
  }
  return groups;
}

export function financeLink(range, dimension, group, filters) {
  const query = { ...filters, ...range, tab: 'records' };
  const keys = { ad: 'adId', advertiser: 'advertiserId', website: 'mediaSiteId', slot: 'slotId' };
  if (keys[dimension]) query[keys[dimension]] = group.id;
  if (dimension === 'date') query.from = query.to = group.id;
  return new URLSearchParams(Object.entries(query).filter(([, value]) => value !== '' && value != null)).toString();
}
