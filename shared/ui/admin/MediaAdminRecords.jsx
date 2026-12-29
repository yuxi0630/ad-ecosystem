import MediaAdminConfirmation from './MediaAdminConfirmation.jsx';
import MediaAdminDetail from './MediaAdminDetail.jsx';
import { useEffect, useRef, useState } from 'react';

const definitions = {
  users: { title: '用户', columns: ['用户名', '昵称', '身份', '状态', '操作'] },
  content: { title: '内容', columns: ['标题', '栏目', '作者', '发布时间', '状态', '操作'] },
  comments: { title: '评论', columns: ['评论内容', '作者', '所属内容', '发表时间', '状态', '操作'] },
};
const PAGE_SIZE = 15;

export default function MediaAdminRecords({ request, section, theme }) {
  const [rows, setRows] = useState(null);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [revision, setRevision] = useState(0);
  const [query, setQuery] = useState('');
  const [status, setStatus] = useState('');
  const [page, setPage] = useState(1);
  const [pending, setPending] = useState(false);
  const [confirmation, setConfirmation] = useState(null);
  const [detailId, setDetailId] = useState(null);
  const changing = useRef(false);
  const definition = definitions[section];

  useEffect(() => {
    let active = true;
    request('/admin/' + section).then(value => {
      if (active) setRows(value);
    }).catch(failure => { if (active) setError(failure.message); });
    return () => { active = false; };
  }, [request, section, revision]);

  async function change() {
    if (changing.current || !confirmation) return;
    changing.current = true;
    setPending(true); setError(''); setNotice('');
    const row = confirmation.row;
    try {
      const path = '/admin/' + section + '/' + row.id;
      await request(path + '/status', {
        method: 'PUT',
        body: section === 'users' ? { enabled: !row.enabled } : { hidden: !row.hidden },
      });
      setRows(current => current.map(item => item.id !== row.id ? item
        : section === 'users' ? { ...item, enabled: !item.enabled } : { ...item, hidden: !item.hidden }));
      setNotice('操作已完成');
      setConfirmation(null);
    } catch (failure) { setConfirmation(null); setError(failure.message); }
    finally { changing.current = false; setPending(false); }
  }

  const filtered = (rows || []).filter(row => {
    const text = section === 'users' ? [row.username, row.name] : section === 'content' ? [row.title, row.category, row.author] : [row.body, row.author, row.title];
    const matches = text.join(' ').toLowerCase().includes(query.trim().toLowerCase());
    const active = section === 'users' ? row.enabled : !row.hidden;
    return matches && (!status || String(active) === status);
  });
  const pages = Math.max(1, Math.ceil(filtered.length / PAGE_SIZE));
  const currentPage = Math.min(page, pages);
  const visible = filtered.slice((currentPage - 1) * PAGE_SIZE, currentPage * PAGE_SIZE);
  function action(row) {
    const label = section === 'users' ? row.enabled ? '停用' : '启用' : row.hidden ? '恢复' : '隐藏';
    return <button className="mp-edit" disabled={pending} onClick={() => setConfirmation({ row, label })}>{label}</button>;
  }

  return <>
    {error && <p className="media-position-error" role="alert">{error} <button type="button" disabled={pending} onClick={() => { setError(''); setRevision(value => value + 1); }}>刷新数据</button></p>}
    {notice && <p role="status">{notice}</p>}
    <section className="mp-inventory" aria-label={definition.title + '管理'} aria-busy={pending || rows === null && !error}>
      <div className="mp-toolbar"><label className="mp-record-search"><span className="mp-sr-only">搜索{definition.title}</span>
        <input placeholder={'搜索' + definition.title} value={query} onChange={event => { setQuery(event.target.value); setPage(1); }} /></label>
        <select aria-label="筛选状态" value={status} onChange={event => { setStatus(event.target.value); setPage(1); }}>
          <option value="">全部状态</option><option value="true">{section === 'users' ? '正常' : '显示中'}</option><option value="false">{section === 'users' ? '已停用' : '已隐藏'}</option>
        </select>
      </div>
      <div className="mp-table-scroll"><table className={section === 'content' ? 'mp-content-table' : undefined}><thead><tr>{definition.columns.map(column => <th key={column}>{column}</th>)}</tr></thead>
        <tbody>{visible.map(row => <tr key={row.id}>
          {section === 'users' ? <><td><strong>{row.username}</strong></td><td>{row.name}</td><td>{row.administrator ? '管理员' : '普通用户'}</td><td><span className="mp-status" data-state={row.enabled ? 'ACTIVE' : 'DISABLED'}>{row.enabled ? '正常' : '已停用'}</span></td><td>{row.administrator ? <span className="mp-protected">受保护</span> : action(row)}</td></>
            : section === 'content' ? <><td className="mp-record-text"><span className="mp-content-title">{row.title}</span></td><td>{row.category}</td><td>{row.author}</td><td className="mp-record-time">{row.published}</td><td><span className="mp-status" data-state={row.hidden ? 'DISABLED' : 'ACTIVE'}>{row.hidden ? '已隐藏' : '显示中'}</span></td><td><div className="mp-record-actions"><button className="mp-edit" onClick={() => setDetailId(row.id)}>查看内容</button>{action(row)}</div></td></>
              : <><td className="mp-record-text">{row.body}</td><td>{row.author}</td><td className="mp-record-text">{row.title}</td><td className="mp-record-time">{row.published}</td><td><span className="mp-status" data-state={row.hidden ? 'DISABLED' : 'ACTIVE'}>{row.hidden ? '已隐藏' : '显示中'}</span></td><td>{action(row)}</td></>}
        </tr>)}</tbody></table></div>
      {!visible.length && <p className="mp-empty">{rows === null ? error ? '数据加载失败' : '正在加载…' : '暂无符合条件的' + definition.title}</p>}
      <footer className="mp-inventory-footer"><span>共 {filtered.length} 条</span><div className="mp-pagination"><button disabled={currentPage <= 1 || pending} onClick={() => setPage(currentPage - 1)}>上一页</button><span>{currentPage} / {pages}</span><button disabled={currentPage >= pages || pending} onClick={() => setPage(currentPage + 1)}>下一页</button></div></footer>
    </section>
    {detailId !== null && <MediaAdminDetail request={request} id={detailId} theme={theme} onClose={() => setDetailId(null)} />}
    {confirmation && <MediaAdminConfirmation confirmation={confirmation} section={section} definition={definition} pending={pending} onCancel={() => setConfirmation(null)} onConfirm={change} />}
  </>;
}
