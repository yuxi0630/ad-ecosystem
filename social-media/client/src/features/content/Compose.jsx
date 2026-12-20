import { useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useResource } from '../../hooks/useResource.js';
import Icon from '../../components/Icon.jsx';
import BackLink from '../../components/BackLink.jsx';

const imageTypes = ['image/jpeg', 'image/png', 'image/webp', 'image/gif'];

export default function Compose({ activity }) {
  const { data: categories, error } = useResource('content-categories');
  const [text, setText] = useState('');
  const [image, setImage] = useState('');
  const [reading, setReading] = useState(false);
  const [message, setMessage] = useState('');
  const fileInput = useRef(null);
  const navigate = useNavigate();

  function selectImage(event) {
    const file = event.currentTarget.files[0];
    setMessage('');
    setImage('');
    if (!file) return;
    if (!imageTypes.includes(file.type) || file.size > 1024 * 1024) {
      event.currentTarget.value = '';
      setMessage('请选择不超过 1 MB 的 JPG、PNG、WebP 或 GIF 图片。');
      return;
    }
    const reader = new FileReader();
    setReading(true);
    reader.onload = () => { setImage(reader.result); setReading(false); };
    reader.onerror = () => { setMessage('图片读取失败，请重新选择。'); setReading(false); };
    reader.readAsDataURL(file);
  }

  async function submit(event) {
    event.preventDefault();
    const category = new FormData(event.currentTarget).get('category');
    if (reading || !categories?.includes(category)) return;
    let id;
    try {
      id = await activity.publishPost(text, category, image);
    } catch (error) {
      setMessage(error.message);
      return;
    }
    if (!id) {
      setMessage('动态保存失败，请重试。');
      return;
    }
    setText('');
    setImage('');
    setMessage('');
    if (fileInput.current) fileInput.current.value = '';
    navigate('/posts/' + id);
  }

  return (
    <section className="compose-page">
      <BackLink />
      <form className="compose-form" onSubmit={submit} aria-label="发布动态">
        <h1>发布动态</h1>
        <p className="compose-author">以 {activity.profile.name} 的身份发布</p>
        <div className="compose-entry">
          <span className="avatar account-avatar" aria-hidden="true">{Array.from(activity.profile.name)[0]}</span>
          <textarea aria-label="正文" value={text} onChange={e => setText(e.target.value)} rows={6} maxLength={500} required placeholder="有什么新鲜事？" />
        </div>
        {image && <div className="compose-attachment"><img className="compose-preview" src={image} alt="待发布的配图" /><button className="activity-text" type="button" onClick={() => { setImage(''); fileInput.current.value = ''; }}>移除图片</button></div>}
        {(message || error) && <p className="error" role="alert">{message || error}</p>}
        <div className="compose-controls">
          <input hidden ref={fileInput} type="file" accept={imageTypes.join(',')} onChange={selectImage} disabled={reading} />
          <button className="compose-add-image" type="button" onClick={() => fileInput.current.click()} disabled={reading}><Icon name="image" size={19} />{reading ? '读取中' : '图片'}</button>
          <select name="category" aria-label="频道" required defaultValue="">
            <option value="" disabled>选择频道</option>
            {categories?.map(category => <option key={category}>{category}</option>)}
          </select>
          <small>{text.length}/500</small>
          <button className="activity-primary" disabled={!text.trim() || !categories?.length || reading}>发布</button>
        </div>
      </form>
    </section>
  );
}
