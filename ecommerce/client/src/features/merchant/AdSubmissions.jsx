const auditLabels = { DRAFT: '草稿', PENDING: '待审核', APPROVED: '审核通过', REJECTED: '已驳回' };
const money = new Intl.NumberFormat('zh-CN', { style: 'currency', currency: 'CNY' });

export default function AdSubmissions({ resource, withdrawing, onWithdraw }) {
  const ads = resource.data ?? [];
  const canWithdrawAds = ads.some(ad => ad.auditStatus === 'PENDING');
  return <>
    {resource.error && <p className="ops-feedback" role="alert">{resource.error}</p>}
    <section className="ops-card" aria-label="广告提交记录">
      {ads.length > 0 ? <div className="ops-table-scroll"><table className="ops-table ops-ads">
        <thead><tr><th scope="col">广告</th><th scope="col">预算</th><th scope="col">审核状态</th><th scope="col">审核说明</th>{canWithdrawAds && <th scope="col">操作</th>}</tr></thead>
        <tbody>{ads.map(ad => <tr key={ad.id}>
          <td><strong>{ad.title}</strong><small>广告 #{ad.platformAdId}</small></td>
          <td className="ops-price">{money.format(ad.totalBudget)}</td>
          <td><span className="ops-status" data-state={ad.auditStatus}>{auditLabels[ad.auditStatus] || ad.auditStatus}</span></td>
          <td>{ad.reason || '—'}</td>
          {canWithdrawAds && <td><div className="ops-actions">
            {ad.auditStatus === 'PENDING' && (
              <button type="button" disabled={withdrawing} onClick={() => onWithdraw(ad)}>撤回</button>
            )}
          </div></td>}
        </tr>)}</tbody>
      </table></div> : <p className="ops-empty">{resource.data ? '暂无提交记录，可为已上架商品创建广告。' :
        resource.error ? '提交记录暂时无法加载。' : '正在加载提交记录…'}</p>}
    </section>
  </>;
}
