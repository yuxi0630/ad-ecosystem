import { useEffect, useRef, useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import Icon from '../../components/Icon.jsx';

export default function AccountMenu({ auth, profile }) {
  const [open, setOpen] = useState(false);
  const [signingOut, setSigningOut] = useState(false);
  const menu = useRef(null);
  const trigger = useRef(null);
  const location = useLocation();
  const navigate = useNavigate();
  const profileActive = location.pathname === '/profile';

  useEffect(() => {
    if (!open) return;
    function dismissOutside(event) {
      if (!menu.current?.contains(event.target)) setOpen(false);
    }
    document.addEventListener('pointerdown', dismissOutside);
    return () => document.removeEventListener('pointerdown', dismissOutside);
  }, [open]);

  function closeOnEscape(event) {
    if (event.key !== 'Escape' || !open) return;
    event.stopPropagation();
    setOpen(false);
    trigger.current?.focus();
  }

  async function signOut() {
    if (signingOut) return;
    setSigningOut(true);
    if (await auth.logout()) navigate('/', { replace: true });
    else setSigningOut(false);
  }

  return (
    <div className="account-menu" ref={menu} onKeyDown={closeOnEscape} onBlur={event => {
      if (!event.currentTarget.contains(event.relatedTarget)) setOpen(false);
    }}>
      <button ref={trigger} className="profile-link account-trigger" type="button" aria-expanded={open}
        aria-controls="account-actions" onClick={() => setOpen(value => !value)}>
        <span className="avatar account-avatar" aria-hidden="true">{Array.from(profile.name)[0]}</span>
        个人中心
        <Icon name="chevron" size={12} />
      </button>
      <div className="account-menu-panel" id="account-actions" hidden={!open}>
        <Link to="/profile" aria-current={profileActive ? 'page' : undefined} onClick={() => {
          setOpen(false);
          trigger.current?.focus();
        }}><Icon name="user" size={16} />个人中心</Link>
        <button type="button" onClick={signOut} aria-disabled={signingOut}><Icon name="logout" size={16} />{signingOut ? '正在退出…' : '退出登录'}</button>
        {auth.error && <p role="alert">{auth.error}</p>}
      </div>
    </div>
  );
}
