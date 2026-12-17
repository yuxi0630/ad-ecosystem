import { labels } from "../constants.js";
export default function Badge({
  value,
  label = labels[value] || value,
}) {
  return <span className={"badge " + value}>{label}</span>;
}
