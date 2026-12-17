export const toSnakeCase = value => value.replace(/[A-Z]/g, c => "_" + c.toLowerCase());
export const formatDateTime = value => value ? new Date(value).toLocaleString("zh-CN") : "尚未审核";
