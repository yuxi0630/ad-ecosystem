function localDate(date) {
  const pad = value => String(value).padStart(2, '0');
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`;
}

export function defaultAdSchedule(now = new Date()) {
  const end = new Date(now);
  end.setDate(end.getDate() + 30);
  return { startDate: localDate(now), endDate: localDate(end) };
}

export function adSchedulePayload(startDate, endDate) {
  const start = new Date(startDate + 'T00:00:00');
  const end = new Date(endDate + 'T23:59:59.999');
  if (!Number.isFinite(start.getTime()) || localDate(start) !== startDate ||
      !Number.isFinite(end.getTime()) || localDate(end) !== endDate) {
    throw new Error('请选择有效的投放开始日期和结束日期。');
  }
  if (end <= start) throw new Error('结束日期不能早于开始日期。');
  return { startTime: start.toISOString(), endTime: end.toISOString() };
}
