import { Link } from 'react-router-dom';
import { formatDateTime } from '../../utils.js';
import Badge from '../../components/Badge.jsx';

const money = new Intl.NumberFormat('zh-CN', { style: 'currency', currency: 'CNY' });
const unitPrice = new Intl.NumberFormat('zh-CN', {
  style: 'currency', currency: 'CNY', maximumFractionDigits: 4,
});

function Field({ label, children }) {
  return <div className="dl-row"><dt>{label}</dt><dd>{children}</dd></div>;
}

function webAddress(value) {
  try {
    const url = new URL(value);
    return ['http:', 'https:'].includes(url.protocol) && !url.username && !url.password ? url.href : null;
  } catch {
    return null;
  }
}

function WebLink({ address }) {
  return address ? <a href={address} target="_blank" rel="noreferrer">{address}</a> : '—';
}

export default function AdDetails({ ad, admin, auditLabel, deliveryLabel }) {
  const image = webAddress(ad.imageUrl);
  const target = webAddress(ad.targetUrl);
  const preview = image && target && new URL(image).origin === new URL(target).origin;
  return (
    <div className="ad-details">
      <dl className="ad-detail-summary">
        <Field label="广告编号">#{ad.id}</Field>
        <Field label="审核状态"><Badge plain value={ad.auditStatus} label={auditLabel} /></Field>
        <Field label="投放状态"><Badge plain value={ad.deliveryStatus} label={deliveryLabel} /></Field>
        {ad.reason && <Field label="驳回原因">{ad.reason}</Field>}
      </dl>
      {admin && <section>
        <h3>申请信息</h3>
        <dl>
          <Field label="申请网站">
            {ad.advertiserId ? <Link to={'/admin/members/' + ad.advertiserId}>{ad.applicantWebsite || '会员 #' + ad.advertiserId}</Link> : ad.applicantWebsite || '—'}
          </Field>
          <Field label="投放商账号">{ad.advertiserUsername || '—'}</Field>
          {typeof ad.submittedFromWebsite === 'boolean' && (
            <Field label="提交渠道">{ad.submittedFromWebsite ? '商城后台' : '广告平台'}</Field>
          )}
        </dl>
      </section>}
      <section>
        <h3>广告内容</h3>
        {preview && <img className="ad-material-preview" src={image} alt="广告素材预览" referrerPolicy="no-referrer"
          onError={event => { event.currentTarget.hidden = true; }} />}
        <dl>
          <Field label="广告文案">{ad.description}</Field>
          <Field label="关联商品">#{ad.productId}{ad.category && ' · ' + ad.category}</Field>
          {ad.tags?.length > 0 && <Field label="商品标签">{ad.tags.join('、')}</Field>}
          <Field label="跳转地址"><WebLink address={target} /></Field>
          <Field label="素材地址"><WebLink address={image} /></Field>
          {ad.slotFormat && <Field label="广告位形式">{ad.slotFormat}</Field>}
          {ad.creativeSize && <Field label="素材尺寸">{ad.creativeSize}</Field>}
        </dl>
      </section>
      <section>
        <h3>计费与投放</h3>
        <dl>
          <Field label="计费方式">{ad.billingType === 'CPM' ? 'CPM · 按千次曝光' : 'CPC · 按点击'}</Field>
          <Field label="计费单价">{unitPrice.format(ad.unitPrice)}{ad.billingType === 'CPM' ? ' / 千次曝光' : ' / 点击'}</Field>
          <Field label="总预算">{money.format(ad.totalBudget)}</Field>
          <Field label="已消耗">{money.format(ad.spentAmount)}</Field>
          <Field label="开始时间">{formatDateTime(ad.startTime)}</Field>
          <Field label="结束时间">{formatDateTime(ad.endTime)}</Field>
        </dl>
      </section>
    </div>
  );
}
