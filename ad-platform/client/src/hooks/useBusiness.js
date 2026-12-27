import { useEffect, useState } from 'react';
import { listBusiness, saveBusiness, deleteBusiness } from '../api/business.js';
export const publisherApprovalError = '媒体站点须审核通过并启用凭证';
export const publisherConnectionErrors = ['请先连接广告平台', '请先由管理员核验并绑定网站管理权', '凭证正在自动连接，请稍后重试'];
export function useBusiness(kind, role) {
  const [rows, setRows] = useState([]),
    [error, setError] = useState(''),
    [loading, setLoading] = useState(true);
  useEffect(() => {
    if (!kind) return;
    let active = true;
    listBusiness(kind, role).then(r => {
      if (active) setRows(r);
    }).catch(e => {
      if (active) setError(e.message);
    }).finally(() => {
      if (active) setLoading(false);
    });
    return () => {
      active = false;
    };
  }, [kind, role]);
  async function act(body, remove = false, action) {
    setError('');
    try {
      if (remove) await deleteBusiness(body.id, kind);else await saveBusiness(kind, body, role, action);
      if (remove) setRows(previous => previous.filter(row => row.id !== body.id));
      else setRows(await listBusiness(kind, role));
      return true;
    } catch (e) {
      setError(e.message);
      return false;
    }
  }
  return {
    rows,
    error,
    visibleError: (kind === 'ads' && role === 'ADVERTISER' && error === '广告投放商须审核通过并启用')
      || (role === 'PUBLISHER' && error === '媒体尚无站点标识')
      || (role === 'PUBLISHER' && publisherConnectionErrors.includes(error))
      || (role === 'PUBLISHER' && kind === 'slots' && error === publisherApprovalError) ? '' : error,
    loading,
    act
  };
}
