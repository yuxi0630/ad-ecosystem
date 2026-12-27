import { useState } from 'react';

const pageSize = 6;

export function useBusinessFilters(initial = {}) {
  const [query, setQuery] = useState(initial.query || '');
  const [statuses, setStatuses] = useState(initial.statuses || {});
  const [from, setFrom] = useState('');
  const [to, setTo] = useState('');
  const [page, setPage] = useState(1);

  function filter(rows, columns, dateOf, searchText = JSON.stringify) {
    const search = query.trim().toLowerCase();
    const matches = rows.filter(row => {
      const date = dateOf(row);
      return searchText(row).toLowerCase().includes(search)
        && columns.every(({ key }) => !statuses[key] || row[key] === statuses[key])
        && (!from || date >= from)
        && (!to || date <= to);
    });
    const pages = Math.max(1, Math.ceil(matches.length / pageSize));
    const current = Math.min(page, pages);
    return { matches, pages, current, setPage, visibleRows: matches.slice((current - 1) * pageSize, current * pageSize) };
  }

  return {
    query, statuses, from, to, filter,
    changeQuery(value) { setQuery(value); setPage(1); },
    changeStatus(key, value) { setStatuses(previous => ({ ...previous, [key]: value })); setPage(1); },
    changeFrom(value) { setFrom(value); setPage(1); },
    changeTo(value) { setTo(value); setPage(1); },
  };
}
