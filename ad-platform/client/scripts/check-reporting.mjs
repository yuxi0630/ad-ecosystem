import assert from 'node:assert/strict';
import { businessDate, businessDateTime } from '../src/utils.js';
import { total, rate, cost, groupReports, dailyReports, validRange, money, reportRange, matchesFilters, reportGroups, financeLink } from '../src/features/reporting/reporting.js';

const rows = [
  { date: '2026-12-01', adId: 1, mediaSiteId: 'news', slotId: 10, title: '广告一', slotTitle: '信息流', websiteName: '新闻网站', impressions: '100', clicks: '1', spend: '1.0001', revenue: '.70007' },
  { date: '2026-12-02', adId: 1, mediaSiteId: 'social', slotId: 20, title: '广告一', slotTitle: '信息流', websiteName: '社媒网站', impressions: 1, clicks: 1, spend: 2, revenue: 1.4 },
  { date: '2026-12-02', adId: 2, mediaSiteId: 'social', slotId: 20, title: '广告二', slotTitle: '信息流', websiteName: '社媒网站', impressions: 9, clicks: 0, spend: 0, revenue: 0 },
];
assert.equal(rate(total(rows)), '1.82%'); // Weighted totals, rather than averaging row CTRs.
assert.equal(rate(total([])), '—');
assert.equal(cost(total([])), '—');
assert.equal(groupReports(rows, 'ad').length, 2);
assert.equal(groupReports(rows, 'slot').length, 2); // Same display name across sites must not merge slots.
assert.equal(groupReports(rows, 'website').find(row => row.id === 'social').impressions, 10);
assert.equal(groupReports(rows, 'date')[0].impressions, 10);
assert.equal(total(rows.filter(row => row.mediaSiteId === 'news')).spend, 1.0001);
const days = dailyReports(rows, '2026-12-01', '2026-12-03');
assert.deepEqual(days.map(row => row.impressions), [100, 10, 0]);
assert.equal(businessDate('2026-12-26T16:00:00.000Z'), '2026-12-27');
assert.equal(businessDate('2026-12-27'), '2026-12-27');
assert.equal(businessDateTime('2026-12-26T16:00:00.000Z'), '2026-12-27 00:00:00');
assert.equal(businessDateTime(null), '—');
assert.equal(groupReports([{ ...rows[0], date: '2026-12-26T16:00:00.000Z' }], 'date')[0].id, '2026-12-27');
assert.equal(dailyReports([{ ...rows[0], date: '2026-12-26T16:00:00.000Z' }], '2026-12-27', '2026-12-27')[0].impressions, 100);
assert.equal(money(.00000007), '¥0.00000007');
assert.equal(money(.00000000003), '¥0.00000000003');
assert.equal(validRange({ from: '2026-12-02', to: '2026-12-01' }), false);
assert.equal(validRange({ from: '', to: '2026-12-01' }), false);
assert.equal(validRange({ from: '2025-01-01', to: '2026-01-02' }), false);
assert.equal(validRange({ from: '2026-01-01', to: '2026-12-31' }), true);
assert.equal(validRange({ from: '2026-02-30', to: '2026-03-01' }), false);
assert.equal(validRange({ from: '2024-02-29', to: '2025-03-01' }), false);
assert.equal(validRange({ from: '2024-02-29', to: '2025-02-28' }), true);
const merchants = rows.map((row, index) => ({ ...row, advertiserId: index === 2 ? 2 : 1, advertiserName: index === 2 ? '商家二' : '商家一' }));
assert.equal(groupReports(merchants, 'advertiser').length, 2);
assert.equal(matchesFilters(merchants[0], { advertiserId: '2' }), false);
assert.equal(matchesFilters(merchants[0], { advertiserId: '1', adId: '1' }), true);
const withZero = reportGroups(rows, 'ad', { ads: [{ id: 3, title: '未投放广告' }] }, {});
assert.equal(withZero.find(row => row.id === '3').impressions, 0);
assert.equal(reportGroups(rows, 'ad', { ads: [{ id: 3, title: '未投放广告' }] }, { adId: '1' }).some(row => row.id === '3'), false);
const link = new URLSearchParams(financeLink({ from: '2026-12-01', to: '2026-12-02', advertiserId: '1' }, 'slot', { id: '10' }, {}));
assert.equal(link.get('advertiserId'), '1');
assert.equal(link.get('slotId'), '10');
assert.equal(link.get('tab'), 'records');
for (const [dimension, key] of Object.entries({ ad: 'adId', advertiser: 'advertiserId', website: 'mediaSiteId', slot: 'slotId' })) {
  const target = new URLSearchParams(financeLink({ from: '2026-12-01', to: '2026-12-02', mediaSiteId: 'news' }, dimension, { id: '10' }, {}));
  assert.equal(target.get(key), '10');
  assert.equal(target.get('from'), '2026-12-01');
  assert.equal(target.get('to'), '2026-12-02');
  assert.equal(target.get('tab'), 'records');
  if (dimension !== 'website') assert.equal(target.get('mediaSiteId'), 'news');
}
const dailyLink = new URLSearchParams(financeLink({ from: '2026-12-01', to: '2026-12-02', adId: '1' }, 'date', { id: '2026-12-02' }, {}));
assert.equal(dailyLink.get('from'), '2026-12-02');
assert.equal(dailyLink.get('to'), '2026-12-02');
assert.equal(dailyLink.get('adId'), '1');
const range = reportRange(7);
assert.equal((Date.parse(range.to) - Date.parse(range.from)) / 86400000, 6);
console.log('Reporting checks passed: weighted metrics, grouping, filters, empty dates, small charges and date ranges.');
