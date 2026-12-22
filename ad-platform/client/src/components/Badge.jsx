import { labels } from "../constants.js";
export default function Badge({
  value,
  label = labels[value] || value,
  plain = false,
}) {
  return <span className={`badge ${value}${plain ? " badge-plain" : ""}`}>{label}</span>;
}
