function weights(value) {
  try {
    const parsed = typeof value === 'string' ? JSON.parse(value) : value;
    if (!parsed || typeof parsed !== 'object' || Array.isArray(parsed)) return [];
    return Object.entries(parsed)
      .map(([title, weight]) => [title, Number(weight)])
      .filter(([, weight]) => Number.isFinite(weight) && weight > 0)
      .sort((a, b) => b[1] - a[1]);
  } catch {
    return [];
  }
}

export default function InterestSummary({ item }) {
  const tags = weights(item.tags), categories = weights(item.categories);
  const primary = tags.length ? tags : categories;
  if (!primary.length) return <span className="interest-summary-empty">暂无兴趣记录</span>;
  return <div className="interest-summary">
    <div className="interest-summary-tags">{primary.slice(0, 3).map(([title, weight]) =>
      <span key={title}>{title}<em>{(weight * 100).toFixed(1)}%</em></span>)}</div>
    <small>{categories.length > 0 && <>主要分类：{categories.slice(0, 2).map(([title]) => title).join('、')} · </>}共 {tags.length} 个标签</small>
  </div>;
}
