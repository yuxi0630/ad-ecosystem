import { Link } from 'react-router-dom';
import Icon from './Icon.jsx';

export default function SideNav({ categories, current }) {
  const selected = key => current === key ? 'page' : undefined;
  return (
    <aside className="left-rail">
      <nav aria-label="图文导航">
        <Link aria-current={selected('home')} to="/"><Icon name="home" />首页</Link>
        <Link aria-current={selected('profile')} to="/profile"><Icon name="user" />个人中心</Link>
        <div className="channel-label">兴趣频道</div>
        {categories?.map(category => (
          <Link aria-current={selected(category)} key={category} to={'/?category=' + encodeURIComponent(category)}>
            <Icon name="topic" size={18} />{category}
          </Link>
        ))}
      </nav>
    </aside>
  );
}
