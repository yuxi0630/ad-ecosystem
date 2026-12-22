import { useState } from 'react';

export default function TaxonomyCard({ resource, title }) {
  const [saving, setSaving] = useState(false);

  async function add(event) {
    event.preventDefault();
    const form = event.currentTarget;
    const name = new FormData(form).get('name').trim();
    if (!name) return;
    setSaving(true);
    try {
      if (await resource.act({ name })) form.reset();
    } finally {
      setSaving(false);
    }
  }

  return (
    <section className="ops-card ops-taxonomy">
      <h2>{title}</h2>
      <form onSubmit={add}>
        <input name="name" aria-label={'新增' + title} placeholder={'输入' + title + '名称'} required maxLength={60} />
        <button className="ops-primary" disabled={saving} type="submit">{saving ? '添加中…' : '添加'}</button>
      </form>
      {resource.error && <p className="ops-feedback" role="alert">{resource.error}</p>}
      <div className="ops-chips" aria-label={title}>
        {resource.data?.map(name => <span key={name}>{name}</span>)}
        {resource.data?.length === 0 && <p>暂无{title}</p>}
      </div>
    </section>
  );
}
