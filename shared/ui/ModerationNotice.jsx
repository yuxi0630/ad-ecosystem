import './moderation-notice.css';

export default function ModerationNotice({ kind = '帖子' }) {
  return <p className="moderation-notice" role="status">该{kind}因违反社区规定已被隐藏</p>;
}
