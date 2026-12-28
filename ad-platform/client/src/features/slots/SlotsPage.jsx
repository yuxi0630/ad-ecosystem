import { useEffect, useRef, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { listBusiness } from '../../api/business.js';
import { useAuth } from '../../hooks/useAuth.js';
import { publisherConnectionErrors, useBusiness } from '../../hooks/useBusiness.js';
import { useBusinessFilters } from '../../hooks/useBusinessFilters.js';
import { BusinessFilters, BusinessList } from '../../components/BusinessList.jsx';
import Badge from '../../components/Badge.jsx';
import Icon from '../../components/Icon.jsx';
import { labels } from '../../constants.js';
import SlotEditor from './SlotEditor.jsx';
import { isPublisherApprovalError } from '../../hooks/useApprovalNotice.js';

const columns = [{ key: 'status', title: '启用状态', options: { ACTIVE: labels.ACTIVE, DISABLED: labels.DISABLED } }];
const positionNames = { feed: '信息流', sidebar: '侧边栏', banner: '横幅', 'article-comments': '文章评论区' };

export default function SlotsPage() {
  const { user } = useAuth();
  const [params, setParams] = useSearchParams();
  const filters = useBusinessFilters();
  const canManageSlots = user.role === 'PUBLISHER';
  const { rows, visibleError, loading, act } = useBusiness('slots', user.role);
  const listing = filters.filter(rows, columns, row => (row.date || row.time || '').slice(0, 10),
    row => [row.id, row.title, row.positionCode, row.websiteName, row.websiteUrl, row.publisherUsername].filter(value => value != null).join(' '));
  const [edit, setEdit] = useState(null);
  const [deletingId, setDeletingId] = useState(null);
  const deleting = useRef(false);
  const [detailError, setDetailError] = useState('');
  const [notice, setNotice] = useState('');
  const noticeTimer = useRef(null);
  useEffect(() => () => clearTimeout(noticeTimer.current), []);
  const resumeCreate = canManageSlots && params.get('create') === '1';
  useEffect(() => {
    if (!resumeCreate) return;
    let active = true;
    listBusiness('slots', user.role).then(() => {
      if (!active) return;
      setEdit({ title: '', siteId: '', positionCode: '', status: 'ACTIVE' });
      setParams(previous => { const next = new URLSearchParams(previous); next.delete('create'); return next; }, { replace: true });
    }).catch(error => { if (active && !isPublisherApprovalError(error)) setDetailError(error.message); });
    return () => { active = false; };
  }, [resumeCreate, user.role, setParams]);

  async function createSlot() {
    setDetailError('');
    if (user.role === 'PUBLISHER') {
      try {
        await listBusiness('slots', user.role);
      } catch (error) {
        if (error.message === '请先连接广告平台') {
          setDetailError('请先完成入驻时的网站授权；审核通过后系统将自动连接');
          return;
        }
        if (isPublisherApprovalError(error) || publisherConnectionErrors.includes(error.message)) {
          clearTimeout(noticeTimer.current);
          setNotice(isPublisherApprovalError(error) ? '请等待管理员审核' : error.message);
          noticeTimer.current = setTimeout(() => setNotice(''), 1000);
        } else {
          setDetailError(error.message);
        }
        return;
      }
    }
    clearTimeout(noticeTimer.current);
    setNotice('');
    setEdit({ title: '', siteId: '', positionCode: '', status: 'ACTIVE' });
  }

  async function remove(row) {
    if (deleting.current) return;
    deleting.current = true; setDeletingId(row.id);
    try { await act(row, true); }
    finally { deleting.current = false; setDeletingId(null); }
  }

  async function run(row) {
    if (await act(row)) setEdit(null);
  }


  return <>
    <div className="page-heading"><h1>广告位管理</h1>{canManageSlots && <button onClick={createSlot}>＋ 新建广告位</button>}</div>
    {notice && <div className="business-toast" role="status"><Icon name="info" size={17} /><span>{notice}</span></div>}
    {(visibleError || detailError) && <p className="error" role="alert">{visibleError || detailError}</p>}
    <BusinessFilters filters={filters} columns={columns} rows={rows} placeholder="搜索名称、标识或所属网站" />
    <BusinessList listing={listing} loading={loading}>
      <table className={'business-table business-table--slots' + (!canManageSlots ? ' business-table--readonly' : '')}>
        <thead><tr><th scope="col">名称 / 标识</th><th scope="col" className="business-website">所属网站</th><th scope="col" className="business-information">业务信息</th><th scope="col" className="business-status">启用状态</th>{canManageSlots && <th scope="col" className="business-operations">操作</th>}</tr></thead>
        <tbody>{listing.visibleRows.map(row => <tr key={row.id}>
          <td><strong>{row.title}</strong><small>#{row.id}</small></td>
          <td className="business-website"><strong>{row.websiteName || '—'}</strong><small>账号：{row.publisherUsername || '—'}</small><small>{row.websiteUrl || '—'}</small></td>
          <td>{row.format + ' · ' + row.size}<small>位置：{row.positionName || positionNames[row.positionCode] || row.positionCode}</small>{row.positionStatus !== 'ACTIVE' && <small>媒体位置已停用或尚未同步</small>}</td>
          <td className="business-status">{row.status ? <Badge value={row.status} label={labels[row.status] || row.status} /> : '—'}</td>
          {canManageSlots && <td className="business-operations"><div className="actions">
            <button className="secondary" disabled={deletingId !== null} onClick={() => setEdit(row)}>编辑</button>
            <button disabled={deletingId !== null} onClick={() => run({ ...row, status: row.status === 'ACTIVE' ? 'DISABLED' : 'ACTIVE' })}>{row.status === 'ACTIVE' ? '停用' : '启用'}</button>
            <button className="danger" disabled={deletingId !== null} onClick={() => remove(row)}>{deletingId === row.id ? '删除中…' : '删除'}</button>
          </div></td>}
        </tr>)}</tbody>
      </table>
    </BusinessList>
    {edit && canManageSlots && <SlotEditor slot={edit} rows={rows} error={visibleError} save={run} close={() => setEdit(null)} />}

  </>;
}
