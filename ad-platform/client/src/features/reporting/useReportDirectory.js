import { useEffect, useState } from 'react';
import { getReportOptions } from '../../api/reporting.js';
import { isPublisherApprovalError } from '../../hooks/useApprovalNotice.js';

export function useReportDirectory() {
  const [revision, setRevision] = useState(0);
  const [state, setState] = useState({ ads: [], media: [], slots: [], advertisers: [], error: '' });
  useEffect(() => {
    let active = true;
    getReportOptions().then(value => { if (active) setState({ ...value, error: '' }); })
      .catch(error => { if (active) setState(previous => ({ ...previous, pending: isPublisherApprovalError(error), error: isPublisherApprovalError(error) ? '' : error.message })); });
    return () => { active = false; };
  }, [revision]);
  return { ...state, reload: () => setRevision(value => value + 1) };
}
