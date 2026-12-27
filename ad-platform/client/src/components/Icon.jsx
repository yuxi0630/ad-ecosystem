const paths = {
  refresh: "M20 7v5h-5M4 17v-5h5m-4.5-3a8 8 0 0 1 13-4L20 8M4 16l2.5 3a8 8 0 0 0 13-4",
  products: "M3 7l9-4 9 4v10l-9 4-9-4V7Zm0 0 9 4 9-4m-9 4v10",
  brand: "M3 19h18M6 15v-4m6 4V5m6 10V8",
  dashboard: "M3 3h7v7H3zM14 3h7v7h-7zM3 14h7v7H3zM14 14h7v7h-7z",
  members: "M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2M16 7a4 4 0 1 1-8 0 4 4 0 0 1 8 0Z",
  ads: "M4 10v4h4l10 4V6L8 10H4Zm4 4 2 6m11-11v6",
  slots: "M3 5h18v14H3zm0 5h18m-7 3h4v3h-4z",
  interests: "M12 2v4m0 12v4M2 12h4m12 0h4m-3 0a7 7 0 1 1-14 0 7 7 0 0 1 14 0Z",
  reports: "M4 3v17h17M8 15l4-5 4 2 5-6",
  settlements: "M5 3h14v18l-3-2-4 2-4-2-3 2Zm4 5h6m-6 4h6",
  logs: "M5 3h14v18H5zm4 5h6m-6 4h6m-6 4h4",
  logout: "M11 4H5v16h6m-1-8h11m-4-4 4 4-4 4",
  arrow: "M5 12h14m-5-5 5 5-5 5",
  clock: "M21 12a9 9 0 1 1-18 0 9 9 0 0 1 18 0Zm-9-5v5l3 2",
  play: "m9 5 11 7-11 7Z",
  check: "m5 12 4 4 10-10",
  pause: "M9 5v14m6-14v14",
  info: "M21 12a9 9 0 1 1-18 0 9 9 0 0 1 18 0ZM12 11v5m0-9v.01",
};

export default function Icon({ name, size = 18 }) {
  return <svg width={size} height={size} viewBox="0 0 24 24" fill="none" stroke="currentColor"
    strokeWidth="1.7" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
    <path d={paths[name]} />
  </svg>;
}
