import { Link } from 'react-router-dom';
import { businessDateTime } from '../../utils.js';
import Badge from '../../components/Badge.jsx';
import { DetailFields, DetailSection } from '../../components/DetailFields.jsx';

const money = new Intl.NumberFormat('zh-CN', { style: 'currency', currency: 'CNY' });
const unitPrice = new Intl.NumberFormat('zh-CN', { style: 'currency', currency: 'CNY', maximumFractionDigits: 4 });
const spentMoney = new Intl.NumberFormat('zh-CN', { style: 'currency', currency: 'CNY', maximumFractionDigits: 7 });
const formats = { responsive: '自适应', banner: '横幅', sidebar: '侧边栏', feed: '信息流' };

function webAddress(value) {
  try {
    const url = new URL(value);
    return ['http:', 'https:'].includes(url.protocol) && !url.username && !url.password ? url.href : null;
  } catch { return null; }
}
function WebLink({ address, label }) {
  return address ? <a href={address} title={address} target="_blank" rel="noreferrer">{label}</a> : '—';
}

export default function AdDetails({ ad, admin, auditLabel, deliveryLabel }) {
  const image = webAddress(ad.imageUrl), target = webAddress(ad.targetUrl);
  const preview = image && target && new URL(image).origin === new URL(target).origin;
  return <>
    <DetailSection title="广告信息"><DetailFields fields={[
      ['广告名称', ad.title, true], ['广告编号', `#${ad.id}`], ['关联商品', `#${ad.productId}${ad.category ? ' · ' + ad.category : ''}`],
      ['审核状态', <Badge plain value={ad.auditStatus} label={auditLabel} />], ['投放状态', <Badge plain value={ad.deliveryStatus} label={deliveryLabel} />],
      ...(ad.reason ? [['驳回原因', ad.reason, true]] : []),
      ...(admin ? [['申请网站', ad.advertiserId ? <Link to={'/admin/members/' + ad.advertiserId}>{ad.applicantWebsite || '会员 #' + ad.advertiserId}</Link> : ad.applicantWebsite], ['投放商账号', ad.advertiserUsername]] : []),
    ]} /></DetailSection>
    <DetailSection title="素材信息"><DetailFields fields={[
      ['广告文案', ad.description, true],
      ...(preview ? [['广告素材', <img className="detail-material" src={image} alt="广告素材" referrerPolicy="no-referrer" onError={event => { event.currentTarget.hidden = true; }} />, true]] : []),
      ['跳转地址', <WebLink address={target} label="打开商品页面" />], ['素材地址', <WebLink address={image} label="查看原图" />],
      ...(ad.tags?.length ? [['商品标签', ad.tags.join('、'), true]] : []),
      ['广告形式', formats[ad.slotFormat] || ad.slotFormat], ['素材尺寸', ad.creativeSize || '自适应'],
    ]} /></DetailSection>
    <DetailSection title="计费与投放"><DetailFields fields={[
      ['计费方式', ad.billingType === 'CPM' ? 'CPM（千次曝光）' : 'CPC（点击）'], ['计费单价', unitPrice.format(ad.unitPrice)],
      ['总预算', money.format(ad.totalBudget)], ['已消耗', spentMoney.format(ad.spentAmount)],
      ['开始时间', businessDateTime(ad.startTime)], ['结束时间', businessDateTime(ad.endTime)],
    ]} /></DetailSection>
  </>;
}
