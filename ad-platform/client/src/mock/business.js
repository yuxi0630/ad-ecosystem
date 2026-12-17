export const seed = {
  ads: Array.from({
    length: 12
  }, (_, i) => ({
    id: i + 1,
    title: ['轻盈生活 · 无线耳机', '向自然出发 · 城市背包', '让桌面留一点空白'][i % 3],
    advertiserId: i % 2 ? 3 : 2,
    siteId: 'SHOP_DEMO',
    productId: i % 3 + 1,
    description: '发现日常生活中的好设计',
    imageUrl: '/visuals/product.svg',
    targetUrl: 'http://localhost:3001/products/' + (i % 3 + 1),
    category: '数码',
    tags: '设计,生活',
    billingType: i % 2 ? 'CPC' : 'CPM',
    unitPrice: 1.5,
    totalBudget: 3000,
    spentAmount: 120,
    startTime: '2026-12-01',
    endTime: '2027-12-31',
    auditStatus: i % 3 ? 'APPROVED' : 'PENDING',
    deliveryStatus: i % 3 ? 'PAUSED' : 'INACTIVE',
    reason: ''
  })),
  slots: [{
    id: 1,
    title: '新闻首页横幅',
    publisherId: 3,
    siteId: 'NEWS_DEMO',
    format: '横幅',
    size: '1200×240',
    status: 'ACTIVE'
  }, {
    id: 2,
    title: '拾光信息流',
    publisherId: 4,
    siteId: 'SOCIAL_DEMO',
    format: '信息流',
    size: '600×400',
    status: 'ACTIVE'
  }],
  interests: [{
    id: 1,
    title: 'VISITOR_DEMO_001',
    sites: 'SHOP_DEMO / NEWS_DEMO',
    history: '无线耳机 · 2026-12-16',
    category: '数码',
    tags: '无线 0.6 / 设计 0.4',
    updatedAt: '2026-12-16 14:00'
  }],
  logs: [{
    id: 1,
    title: '示例：会员审核',
    operator: 'demo_admin',
    role: 'ADMIN',
    module: '会员',
    result: '成功',
    object: '会员 DEMO',
    time: '2026-12-16 14:00',
    traceId: 'demo-trace-001'
  }],
  reports: [{
    id: 1,
    title: '演示广告 / 澄明新闻 / 首页横幅',
    advertiserId: 2,
    publisherId: 3,
    date: '2026-12-16',
    adId: 1,
    media: '澄明新闻',
    slot: '首页横幅',
    impressions: 12000,
    clicks: 240,
    ctr: '2.00%',
    spend: 120,
    revenue: 84,
    platformRevenue: 36
  }],
  trend: [{
    date: '12-12',
    impressions: 5200
  }, {
    date: '12-13',
    impressions: 8400
  }, {
    date: '12-14',
    impressions: 7100
  }, {
    date: '12-15',
    impressions: 10000
  }, {
    date: '12-16',
    impressions: 12000
  }],
  settlements: [{
    id: 1,
    title: '2026年12月 · 澄明新闻',
    publisherId: 3,
    advertiserId: 2,
    period: '2026-12',
    amount: 84,
    status: '待结算'
  }]
};
