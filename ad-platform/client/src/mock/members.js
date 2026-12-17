export const members = Array.from({
  length: 14
}, (_, i) => ({
  id: i + 1,
  account_id: i + 2,
  member_name: ['栖物商店', '澄明新闻', '拾光图文'][i % 3] + (i > 2 ? ' · ' + i : ''),
  member_type: i % 3 ? 'PUBLISHER' : 'ADVERTISER',
  website_name: ['栖物商店', '澄明新闻', '拾光图文'][i % 3],
  website_url: 'http://localhost:' + [3001, 3003, 3004][i % 3],
  contact_name: '演示联系人',
  contact_info: 'demo@example.test',
  review_status: i === 0 || i % 4 ? 'APPROVED' : 'PENDING',
  status: 'ACTIVE',
  reviews: [],
  account: {
    status: 'ACTIVE'
  },
  credential: null
}));
