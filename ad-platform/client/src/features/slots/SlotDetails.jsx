import { DetailFields, DetailSection } from '../../components/DetailFields.jsx';
import Badge from '../../components/Badge.jsx';
import { labels } from '../../constants.js';

export default function SlotDetails({ slot }) {
  const positionNames = { feed: '信息流', sidebar: '侧边栏', banner: '横幅', 'article-comments': '文章评论区' };
  const groups = [
    ['广告位信息', [
      ['广告位名称', slot.title, true],
      ['广告位编号', `#${slot.id}`],
      ['启用状态', <Badge plain value={slot.status} label={labels[slot.status] || slot.status} />],
      ['展示位置', positionNames[slot.positionCode] || slot.positionCode],
      ['广告形式', slot.format],
      ['广告尺寸', slot.size ? `${slot.size} px` : null],
    ]],
    ['所属网站', [
      ['网站名称', slot.websiteName],
      ['所属账号', slot.publisherUsername],
      ['网站地址', slot.websiteUrl],
    ]],
  ];
  return <>{groups.map(([heading, fields]) => <DetailSection key={heading} title={heading}><DetailFields fields={fields} /></DetailSection>)}</>;
}
