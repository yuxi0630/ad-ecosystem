import { useId, useState } from 'react';
import { Link } from 'react-router-dom';
import Icon from './Icon.jsx';
import { MediaAccountEntry } from '../../../../shared/ui/MediaPositions.jsx';
import { request } from '../api/request.js';

const channelPreviewCount = 5;

export default function SideNav({ categories, current, user }) {
  const [expanded, setExpanded] = useState(false);
  const overflowId = useId();
  const selected = key => current === key ? 'page' : undefined;
  const channels = categories ?? [];
  const preview = channels.slice(0, channelPreviewCount);
  if (channels.includes(current) && !preview.includes(current)) {
    preview[channelPreviewCount - 1] = current;
  }
  const remaining = channels.filter(category => !preview.includes(category));
  const channelLink = category => (
    <Link aria-current={selected(category)} key={category} to={'/?category=' + encodeURIComponent(category)}>
      {category}
    </Link>
  );

  return (
    <aside className={expanded ? 'left-rail channels-expanded' : 'left-rail'}>
      <nav aria-label="图文导航">
        <Link aria-current={selected('home')} to="/"><Icon name="home" />首页</Link>
        <MediaAccountEntry request={request} user={user}>
          <Link aria-current={selected('profile')} to="/profile"><Icon name="user" />个人中心</Link>
        </MediaAccountEntry>
        <div className="channel-heading">
          <span>兴趣频道</span>
          {remaining.length > 0 && <button className="channel-toggle" type="button" aria-expanded={expanded}
            aria-controls={overflowId} aria-label={expanded ? '收起频道' : '展开频道'}
            onClick={() => setExpanded(open => !open)}>
            {expanded ? '收起' : '展开'}
            <span className="channel-chevron" aria-hidden="true" />
          </button>}
        </div>
        {preview.map(channelLink)}
        {remaining.length > 0 &&
          <div className="channel-overflow" id={overflowId} hidden={!expanded}>
            {remaining.map(channelLink)}
          </div>
        }
      </nav>
    </aside>
  );
}
