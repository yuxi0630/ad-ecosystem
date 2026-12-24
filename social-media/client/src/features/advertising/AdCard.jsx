import MediaAdCard from '../../../../../shared/ui/MediaAdCard.jsx';
import { advertising } from '../../api/advertising.js';
export default function AdCard({ slot = 'feed', category = '' }) {
  return <MediaAdCard advertising={advertising} slot={slot} category={category} />;
}
