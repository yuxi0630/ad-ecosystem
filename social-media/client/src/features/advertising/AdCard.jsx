import MediaAdCard from '../../../../../shared/ui/MediaAdCard.jsx';
import { advertising } from '../../api/advertising.js';
import './ad-card.css';
export default function AdCard({ slot = 'feed', category = '' }) {
  return <MediaAdCard advertising={advertising} slot={slot} category={category} />;
}
