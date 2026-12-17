import { Link } from 'react-router-dom';
import Icon from './Icon.jsx';

export default function BackLink() {
  return <Link className="back-link" to="/"><Icon name="arrow" size={16} />返回首页</Link>;
}
