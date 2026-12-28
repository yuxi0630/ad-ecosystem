import { useCallback, useEffect, useRef, useState } from 'react';

export function isPublisherApprovalError(error) {
  const message = typeof error === 'string' ? error : error?.message;
  return ['媒体尚无站点标识', '媒体站点须审核通过并启用凭证'].includes(message);
}

export function useApprovalNotice() {
  const [notice, setNotice] = useState('');
  const timer = useRef(null);
  useEffect(() => () => clearTimeout(timer.current), []);
  const showApprovalNotice = useCallback(() => {
    clearTimeout(timer.current);
    setNotice('请等待管理员审核');
    timer.current = setTimeout(() => setNotice(''), 1000);
  }, []);
  return { notice, showApprovalNotice };
}
