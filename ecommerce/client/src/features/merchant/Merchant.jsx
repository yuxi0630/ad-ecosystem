import { useState } from 'react';
import { useShopSession } from '../../hooks/useShopSession.js';
import { useResource } from '../../hooks/useResource.js';
export default function Merchant() {
  const {
    user
  } = useShopSession();
  const {
    data,
    act,
    error
  } = useResource('products');
  const categories = useResource('categories'),
    tags = useResource('tags'),
    submissions = useResource('submissions');
  const [tab, T] = useState('products'),
    [edit, E] = useState(null),
    [ad, A] = useState(null),
    [q, Q] = useState(''),
    [status, S] = useState(''),
    [page, P] = useState(1),
    [notice, N] = useState(''),
    [remove, R] = useState(null);
  const mine = (data || []).filter(p => p.merchantId === user.id && p.name.includes(q) && (!status || p.status === status));
  const current = Math.min(page, Math.max(1, Math.ceil(mine.length / 6)));
  return <><div className="section-title"><div><small>MERCHANT STUDIO</small><h1>商家工作室</h1><p>管理商品，向更多人介绍你的好设计。</p></div><button onClick={() => E({
        name: '',
        price: 0,
        category: categories.data?.[0] || '',
        tags: [],
        description: '',
        imageUrl: '/visuals/product.svg',
        status: 'ON_SHELF'
      })}>＋ 新增商品</button></div><div className="tabs">{[['products', '商品管理'], ['taxonomy', '分类与标签'], ['ads', '广告提交记录']].map(([k, v]) => <button key={k} className={tab === k ? 'active' : 'secondary'} onClick={() => T(k)}>{v}</button>)}</div>{[error, categories.error, tags.error, submissions.error].filter(Boolean).map((e, i) => <p key={i} role="alert">{e}</p>)}{notice && <p role="status">{notice}</p>}{tab === 'products' && <section className="panel"><div className="filters"><input aria-label="搜索自己的商品" placeholder="搜索商品" value={q} onChange={e => {
          Q(e.target.value);
          P(1);
        }} /><select aria-label="商品状态" value={status} onChange={e => {
          S(e.target.value);
          P(1);
        }}><option value="">全部状态</option><option value="ON_SHELF">已上架</option><option value="OFF_SHELF">已下架</option></select></div><div className="table-wrap"><table><thead><tr><th>商品</th><th>价格 / 分类</th><th>状态</th><th>操作</th></tr></thead><tbody>{mine.slice((current - 1) * 6, current * 6).map(p => <tr key={p.id}><td>{p.name}</td><td>¥{p.price} / {p.category}</td><td>{p.status === 'ON_SHELF' ? '已上架' : '已下架'}</td><td><div className="actions"><button onClick={() => E({
                    ...p
                  })}>编辑</button><button className="secondary" onClick={() => act({
                    ...p,
                    status: p.status === 'ON_SHELF' ? 'OFF_SHELF' : 'ON_SHELF'
                  })}>{p.status === 'ON_SHELF' ? '下架' : '上架'}</button><button disabled={p.status !== 'ON_SHELF'} onClick={() => A({
                    productId: p.id,
                    title: p.name,
                    description: p.description,
                    imageUrl: p.imageUrl,
                    totalBudget: 1000,
                    billingType: 'CPC',
                    unitPrice: 1
                  })}>创建广告</button><button className="secondary" onClick={() => R(p)}>删除</button></div></td></tr>)}</tbody></table></div>{!mine.length && <p>暂无商品</p>}<div className="pagination"><button disabled={current === 1} onClick={() => P(current - 1)}>上一页</button>{current}<button disabled={current * 6 >= mine.length} onClick={() => P(current + 1)}>下一页</button></div><small>下架 / 删除仅演示本地状态；正式停止推广通知待后端联调。</small></section>}{tab === 'taxonomy' && <div className="two-col">{[[categories, '商品分类'], [tags, '统一标签']].map(([resource, label]) => <section className="panel" key={label}><h2>{label}</h2><p>{resource.data?.join(' / ')}</p><form onSubmit={async e => {
          e.preventDefault();
          const form = e.currentTarget;
          if (await resource.act({
            name: new FormData(form).get('name')
          })) form.reset();
        }}><input name="name" required placeholder="添加名称（自动去除首尾空格）" /><button>添加</button></form></section>)}</div>}{tab === 'ads' && <section className="panel">{submissions.data?.filter(s => s.merchantId === user.id).map(s => <p key={s.id}><strong>{s.title}</strong> · {s.platformAdId} · {s.auditStatus}<small>{s.reason} / 预算 ¥{s.totalBudget}</small></p>)}{!submissions.data?.some(s => s.merchantId === user.id) && <p>暂无提交记录，请从已上架商品创建广告。</p>}</section>}{(edit || ad) && <div className="overlay"><section className="modal" role="dialog" aria-modal="true" aria-label={edit ? '商品编辑' : '创建广告'}><h2>{edit ? '编辑商品' : '创建推广广告'}</h2><form onSubmit={async e => {
          e.preventDefault();
          if (edit) {
            if (await act(edit)) {
              E(null);
              N('商品已保存（Mock）');
            }
          } else if (await submissions.act(ad)) {
            A(null);
            T('ads');
            N('已生成演示提交记录，尚未请求真实广告平台');
          }
        }}>{Object.entries(edit ? {
            name: '商品名称',
            price: '价格',
            imageUrl: '图片地址',
            description: '描述'
          } : {
            title: '广告标题',
            description: '文案',
            imageUrl: '素材地址',
            totalBudget: '预算',
            unitPrice: '单价'
          }).map(([k, label]) => <label key={k}>{label}<input required type={['price', 'totalBudget', 'unitPrice'].includes(k) ? 'number' : 'text'} min={k === 'price' ? 0 : 0.01} step="any" value={(edit || ad)[k]} onChange={e => edit ? E({
              ...edit,
              [k]: e.target.value
            }) : A({
              ...ad,
              [k]: e.target.value
            })} /></label>)}{edit ? <><label>分类<select value={edit.category} onChange={e => E({
                ...edit,
                category: e.target.value
              })}>{categories.data?.map(c => <option key={c}>{c}</option>)}</select></label><label>标签（按住 Ctrl 多选）<select multiple value={edit.tags} onChange={e => E({
                ...edit,
                tags: Array.from(e.target.selectedOptions, o => o.value)
              })}>{tags.data?.map(t => <option key={t}>{t}</option>)}</select></label></> : <label>计费方式<select value={ad.billingType} onChange={e => A({
              ...ad,
              billingType: e.target.value
            })}><option>CPC</option><option>CPM</option></select></label>}{(error || submissions.error) && <p role="alert">{error || submissions.error}</p>}<div className="actions"><button>保存{ad ? '并模拟提交' : ''}</button><button type="button" className="secondary" onClick={() => {
              E(null);
              A(null);
            }}>取消</button></div></form></section></div>}{remove && <div className="overlay"><section className="modal" role="dialog" aria-modal="true" aria-label="删除确认"><h2>删除 {remove.name}？</h2><button onClick={async () => {
          if (await act(remove, 'DELETE')) R(null);
        }}>确认删除</button><button className="secondary" onClick={() => R(null)}>取消</button></section></div>}</>;
}
