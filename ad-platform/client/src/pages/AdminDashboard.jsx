import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { listMembers } from '../api/member.js';
import { listBusiness } from '../api/business.js';
import { labels } from '../constants.js';
import Icon from '../components/Icon.jsx';
import Badge from '../components/Badge.jsx';

export default function AdminDashboard() {
  const [state, setState] = useState({ members: null, slots: null, ads: null, errors: [], loading: true });
  const [revision, setRevision] = useState(0);
  useEffect(() => {
    let active = true;
    Promise.allSettled([listMembers(), listBusiness('slots', 'ADMIN'), listBusiness('ads', 'ADMIN')]).then(results => {
      if (!active) return;
      const next = { errors: [], loading: false };
      ['members', 'slots', 'ads'].forEach((key, index) => {
        const result = results[index];
        next[key] = result.status === 'fulfilled' ? result.value : null;
        if (result.status === 'rejected') next.errors.push(`${['会员', '广告位', '广告'][index]}：${result.reason.message}`);
      });
      setState(next);
    });
    return () => { active = false; };
  }, [revision]);
  const members = state.members?.filter(row => row.review_status === 'PENDING');
  const ads = state.ads?.filter(row => row.auditStatus === 'PENDING');
  const metrics = [
    { key: 'members', label: '会员总数', icon: 'members', tone: 'blue' },
    { key: 'slots', label: '广告位总数', icon: 'slots', tone: 'green' },
    { key: 'ads', label: '广告总数', icon: 'ads', tone: 'amber' },
  ];
  return <>
    <div className="page-heading"><h1>工作台</h1><button className="secondary" disabled={state.loading} onClick={() => {
      setState(previous => ({ ...previous, loading: true })); setRevision(value => value + 1);
    }}>刷新数据</button></div>
    {state.errors.length > 0 && <p className="error" role="alert">{state.errors.join('；')}</p>}
    <dl className="dashboard-metrics" aria-label="平台概览" aria-busy={state.loading}>{metrics.map(metric => <div className="dashboard-metric" key={metric.key}>
      <dt><span className={'metric-icon ' + metric.tone}><Icon name={metric.icon} size={20} /></span>{metric.label}</dt>
      <dd className="metric-value">{state.loading || state[metric.key] == null ? '—' : state[metric.key].length.toLocaleString()}</dd>
    </div>)}</dl>
    <div className="admin-review-heading"><h2>待审核事项</h2></div>
    <section className="card dashboard-overview" aria-labelledby="pending-members-title" aria-busy={state.loading}>
      <div className="overview-header"><h2 id="pending-members-title">会员入驻审核 <span className="badge PENDING">{state.loading || !members ? '—' : members.length}</span></h2>
        <Link to="/admin/members?state=PENDING">查看全部<Icon name="arrow" size={16} /></Link></div>
      {!state.loading && members?.length > 0 && <div className="table-wrap"><table className="admin-review-table admin-review-table--members"><thead><tr><th>会员 / 网站</th><th>会员类型</th><th>审核状态</th><th>操作</th></tr></thead>
        <tbody>{members.slice(0, 5).map(row => <tr key={row.id}><td><strong>{row.member_name}</strong><small>{row.website_name}</small></td>
          <td>{labels[row.member_type] || row.member_type}</td><td><Badge value="PENDING" /></td><td><Link to={'/admin/members/' + row.id}>去审核 →</Link></td></tr>)}</tbody></table></div>}
      {(state.loading || !members?.length) && <p className="empty">{state.loading ? '正在加载会员申请…' : members ? '暂无待审核会员' : '会员申请加载失败，请刷新重试'}</p>}
    </section>
    <section className="card dashboard-overview" aria-labelledby="pending-ads-title" aria-busy={state.loading}>
      <div className="overview-header"><h2 id="pending-ads-title">广告投放审核 <span className="badge PENDING">{state.loading || !ads ? '—' : ads.length}</span></h2>
        <Link to="/admin/ads?auditStatus=PENDING">查看全部<Icon name="arrow" size={16} /></Link></div>
      {!state.loading && ads?.length > 0 && <div className="table-wrap"><table className="admin-review-table"><thead><tr><th>广告名称</th><th>申请网站 / 账号</th><th>审核状态</th><th>操作</th></tr></thead>
        <tbody>{ads.slice(0, 5).map(row => <tr key={row.id}><td><strong>{row.title}</strong><small>#{row.id}</small></td>
          <td><strong>{row.applicantWebsite || '—'}</strong><small>{row.advertiserUsername || '—'}</small></td><td><Badge value="PENDING" /></td>
          <td><Link to={'/admin/ads?auditStatus=PENDING&adId=' + row.id}>去审核 →</Link></td></tr>)}</tbody></table></div>}
      {(state.loading || !ads?.length) && <p className="empty">{state.loading ? '正在加载广告申请…' : ads ? '暂无待审核广告' : '广告申请加载失败，请刷新重试'}</p>}
    </section>
  </>;
}
