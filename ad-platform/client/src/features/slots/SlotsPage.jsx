import { useEffect, useRef, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { getMember } from '../../api/member.js';
import { listBusiness } from '../../api/business.js';
import { useAuth } from '../../hooks/useAuth.js';
import { publisherApprovalError, publisherConnectionErrors, useBusiness } from '../../hooks/useBusiness.js';
import { useBusinessFilters } from '../../hooks/useBusinessFilters.js';
import { BusinessDialog } from '../../components/BusinessDialog.jsx';
import { BusinessFilters, BusinessList } from '../../components/BusinessList.jsx';
import Badge from '../../components/Badge.jsx';
import Icon from '../../components/Icon.jsx';
import { labels } from '../../constants.js';
import SlotEditor from './SlotEditor.jsx';
import SlotDetails from './SlotDetails.jsx';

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
  const [detail, setDetail] = useState(null);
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
    }).catch(error => { if (active) setDetailError(error.message); });
    return () => { active = false; };
  }, [resumeCreate, user.role, setParams]);

  async function createSlot() {
    setDetailError('');
    if (user.role === 'PUBLISHER') {
      try {
        await listBusiness('slots', user.role);
      } catch (error) {
        if (error.message === '请先连接广告平台') {
          try {
            const member = await getMember(false);
            window.location.assign(new URL('/ad-platform?intent=create-slot', member.website_url).href);
          } catch (failure) { setDetailError(failure.message); }
          return;
        }
        if (error.message === publisherApprovalError || publisherConnectionErrors.includes(error.message)) {
          clearTimeout(noticeTimer.current);
          setNotice(error.message === publisherApprovalError ? '请等待管理员审核' : error.message);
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
          <td>{row.format + ' · ' + row.size}<small>位置：{positionNames[row.positionCode] || row.positionCode}</small></td>
          <td className="business-status">{row.status ? <Badge value={row.status} label={labels[row.status] || row.status} /> : '—'}</td>
          {canManageSlots && <td className="business-operations"><div className="actions">
            <button className="secondary" onClick={() => setEdit(row)}>编辑</button>
            <button onClick={() => run({ ...row, status: row.status === 'ACTIVE' ? 'DISABLED' : 'ACTIVE' })}>{row.status === 'ACTIVE' ? '停用' : '启用'}</button>
            <button className="danger" onClick={() => setDetail({ item: row })}>删除</button>
          </div></td>}
        </tr>)}</tbody>
      </table>
    </BusinessList>
    {edit && canManageSlots && <SlotEditor slot={edit} rows={rows} error={visibleError} save={run} close={() => setEdit(null)} />}
    {detail && <BusinessDialog detail label="业务详情" title="广告位信息" close={() => setDetail(null)}>
      <p>确认删除此广告位？删除后该位置停止投放，可重新创建。</p>
      {visibleError && <p className="error" role="alert">{visibleError}</p>}
      <SlotDetails slot={detail.item} />
      <button className="danger" onClick={async () => { if (await act(detail.item, true)) setDetail(null); }}>确认删除</button>
    </BusinessDialog>}
  </>;
}
