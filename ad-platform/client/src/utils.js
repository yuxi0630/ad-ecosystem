export const toSnakeCase = value => value.replace(/[A-Z]/g, c => "_" + c.toLowerCase());
const businessDayFormat = new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Shanghai', year: 'numeric', month: '2-digit', day: '2-digit' });
const businessTimeFormat = new Intl.DateTimeFormat('zh-CN', { timeZone: 'Asia/Shanghai', hour: '2-digit', minute: '2-digit', second: '2-digit', hourCycle: 'h23' });

export function businessDate(value) {
  if (value == null || value === '') return '';
  if (/^\d{4}-\d{2}-\d{2}$/.test(String(value))) return String(value);
  const date = new Date(value);
  if (!Number.isFinite(+date)) return '';
  const parts = Object.fromEntries(businessDayFormat.formatToParts(date).map(part => [part.type, part.value]));
  return `${parts.year}-${parts.month}-${parts.day}`;
}

export function businessDateTime(value) {
  const date = value == null || value === '' ? null : new Date(value);
  return date && Number.isFinite(+date) ? `${businessDate(date)} ${businessTimeFormat.format(date)}` : '—';
}
const dateFormat = new Intl.DateTimeFormat("zh-CN", {
  year: "numeric", month: "long", day: "numeric",
});
const timeFormat = new Intl.DateTimeFormat("zh-CN", {
  hour: "2-digit", minute: "2-digit", second: "2-digit", hourCycle: "h23",
});

export function formatDate(value) {
  const parts = /^(\d{4})-(\d{2})-(\d{2})$/.exec(value);
  if (parts) return `${parts[1]}年${Number(parts[2])}月${Number(parts[3])}日`;
  return dateFormat.format(new Date(value));
}

export const formatDateTime = value => value
  ? `${formatDate(value)} ${timeFormat.format(new Date(value))}`
  : "尚未审核";

export function dateInputValue(value) {
  if (!value) return "";
  if (/^\d{4}-\d{2}-\d{2}$/.test(value)) return value;
  const date = new Date(value);
  if (!Number.isFinite(date.getTime())) return "";
  return [String(date.getFullYear()).padStart(4, "0"), date.getMonth() + 1, date.getDate()]
    .map(part => String(part).padStart(2, "0")).join("-");
}

export function newAd(product) {
  const start = new Date();
  const end = new Date(start);
  end.setDate(end.getDate() + 30);
  return {
    productId: product.productId, title: product.name || '', description: product.description || '',
    imageUrl: product.imageUrl || '', billingType: 'CPC', unitPrice: '1', totalBudget: '1000',
    startTime: dateInputValue(start), endTime: dateInputValue(end), slotFormat: 'responsive', creativeSize: '',
  };
}
