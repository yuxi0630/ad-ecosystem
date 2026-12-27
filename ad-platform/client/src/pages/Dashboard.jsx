import { Link } from 'react-router-dom';
import { useAuth } from '../hooks/useAuth.js';
import { roleHome } from '../constants.js';
import { useBusiness } from '../hooks/useBusiness.js';
import Badge from '../components/Badge.jsx';
import Icon from '../components/Icon.jsx';
import AdminDashboard from './AdminDashboard.jsx';

export default function Dashboard() {
  const { user } = useAuth();
  return user.role === 'ADMIN' ? <AdminDashboard /> : <MemberDashboard />;
}

function MemberDashboard() {
  const { user } = useAuth();
  const publisher = user.role === 'PUBLISHER';
  const kind = publisher ? 'slots' : 'ads';
  const { rows, error, visibleError, loading } = useBusiness(kind, user.role);
  const pending = rows.filter(row => row.auditStatus === 'PENDING');
  const active = rows.filter(row => publisher ? row.status === 'ACTIVE' : row.deliveryStatus === 'ACTIVE');
  const metrics = publisher
    ? [
      { label: '广告位总数', icon: 'slots', tone: 'blue', value: rows.length },
      { label: '已启用', icon: 'check', tone: 'green', value: active.length },
      { label: '已停用', icon: 'pause', tone: 'amber', value: rows.filter(row => row.status === 'DISABLED').length },
    ]
    : [
      { label: '广告总数', icon: 'ads', tone: 'blue', value: rows.length },
      { label: '待审核', icon: 'clock', tone: 'amber', value: pending.length },
      { label: '投放中', icon: 'play', tone: 'green', value: active.length },
    ];

  return (
    <>
      <div className="page-heading"><h1>工作台</h1></div>
      {visibleError && <p className="error" role="alert">{visibleError}</p>}
      <dl className="dashboard-metrics" aria-label="工作台指标" aria-busy={loading}>
        {metrics.map(metric => <div className="dashboard-metric" key={metric.label}>
          <dt><span className={'metric-icon ' + metric.tone}><Icon name={metric.icon} size={20} /></span>{metric.label}</dt>
          <dd className="metric-value">{loading || error ? '—' : metric.value}</dd>
        </div>)}
      </dl>
      <section className="card dashboard-overview" aria-labelledby="overview-title" aria-busy={loading}>
        <div className="overview-header">
          <h2 id="overview-title">{publisher ? '广告位概览' : '广告概览'}</h2>
          <Link to={roleHome[user.role] + '/' + kind}>{publisher ? '查看广告位' : '查看全部广告'}<Icon name="arrow" size={16} /></Link>
        </div>
        {rows.length ? (
          <div className="table-wrap">
            <table className="overview-table">
              <thead><tr><th scope="col">{publisher ? '广告位名称' : '广告名称'}</th><th scope="col">{publisher ? '广告位形式' : '计费方式'}</th><th scope="col">{publisher ? '启用状态' : '审核状态'}</th></tr></thead>
              <tbody>{rows.slice(0, 4).map(row => <tr key={row.id}>
                <td><strong>{row.title}</strong></td>
                <td>{publisher ? row.format : row.billingType}</td>
                <td><Badge value={publisher ? row.status : row.auditStatus} /></td>
              </tr>)}</tbody>
            </table>
          </div>
        ) : <p className="empty">{loading ? '正在加载…' : error ? '暂时无法加载业务记录' : '暂无业务记录'}</p>}
      </section>
    </>
  );
}
