export default function Icon({ name, size = 20 }) {
  const paths = {
    home: <><path d="m3 10 9-7 9 7" /><path d="M5 9v12h5v-7h4v7h5V9" /></>,
    bookmark: <path d="M6 3h12v18l-6-4-6 4V3Z" />,
    topic: <><path d="M10 3 8 21M16 3l-2 18M4 9h17M3 15h17" /></>,
    search: <><circle cx="10.5" cy="10.5" r="6.5" /><path d="m16 16 5 5" /></>,
    share: <><path d="M14 3h7v7M21 3 10 14" /><path d="M10 5H4v16h16v-6" /></>,
    comment: <path d="M4 4h16v12H9l-5 4V4Z" />,
    user: <><circle cx="12" cy="8" r="4" /><path d="M5 21v-2a7 7 0 0 1 14 0v2" /></>,
    heart: <path d="M20.8 4.7a5.5 5.5 0 0 0-7.8 0L12 5.8l-1.1-1.1a5.5 5.5 0 0 0-7.8 7.8L12 21l8.8-8.5a5.5 5.5 0 0 0 0-7.8Z" />,
    arrow: <><path d="M19 12H5m6-6-6 6 6 6" /></>,
    chevron: <path d="m9 5 7 7-7 7" />,
    edit: <path d="m13 5 6 6M4 20l1-5L16 4a2 2 0 0 1 3 0l1 1a2 2 0 0 1 0 3L9 19Z" />,
    logout: <><path d="M11 4H5v16h6m-1-8h11m-4-4 4 4-4 4" /></>,
    image: <><rect x="3" y="4" width="18" height="16" rx="2" /><circle cx="8.5" cy="9" r="1.5" /><path d="m3 17 5-4 3 2 5-5 5 5" /></>,
    sun: <><circle cx="12" cy="12" r="4" /><path d="M12 2v2m0 16v2M2 12h2m16 0h2M5 5l1.5 1.5m11 11L19 19M5 19l1.5-1.5m11-11L19 5" /></>
  };
  return <svg width={size} height={size} viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.65" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">{paths[name] || paths.topic}</svg>;
}
