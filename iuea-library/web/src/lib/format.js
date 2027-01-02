export const TOPICS = ['Fiction', 'Science', 'History', 'Business', 'Philosophy', 'Technology', 'Arts', 'Health', 'Law', 'Education'];

export const number = (n) => (n ?? 0).toLocaleString('en');
export const plural = (n, one, many = `${one}s`) => `${number(n)} ${n === 1 ? one : many}`;
export const shortDate = (d) => (d ? new Date(d).toLocaleDateString('en-GB', { day: 'numeric', month: 'short', year: 'numeric' }) : 'Never');

export const clock = (s) => { const t = Math.floor(s || 0), h = Math.floor(t / 3600), p = (n) => String(n).padStart(2, '0'); return h ? `${h}:${p(Math.floor(t / 60) % 60)}:${p(t % 60)}` : `${Math.floor(t / 60)}:${p(t % 60)}`; };
export const minutes = (s) => (s ? `${Math.max(1, Math.round(s / 60))} min` : '');

/** The server skips days with nobody; a chart must show them as zero. Days are UTC, like the server's. */
export function fillDays(rows = [], days = 30, now = new Date()) {
  const counts = new Map(rows.map((r) => [r.date, r.count]));
  return Array.from({ length: days }, (_, i) => {
    const d = new Date(Date.UTC(now.getUTCFullYear(), now.getUTCMonth(), now.getUTCDate() - (days - 1 - i)));
    const key = `${String(d.getUTCMonth() + 1).padStart(2, '0')}/${String(d.getUTCDate()).padStart(2, '0')}`;
    return { label: d.toLocaleDateString('en-GB', { day: 'numeric', month: 'short', timeZone: 'UTC' }), count: counts.get(key) ?? 0 };
  });
}

/** 7 days (Monday first) by 24 hours, moved from the server's UTC to the viewer's clock. */
export function weekGrid(rows = [], offsetMinutes = -new Date().getTimezoneOffset()) {
  const grid = Array.from({ length: 7 }, () => new Array(24).fill(0));
  for (const { day, hour, count } of rows) {
    const h = (((day * 24 + hour + Math.floor(offsetMinutes / 60)) % 168) + 168) % 168;
    grid[(Math.floor(h / 24) + 6) % 7][h % 24] += count;
  }
  return grid;
}

/** Axis steps people can read at a glance (0, 5, 10), never 0, 15, 44. */
export function axisTicks(max) {
  const raw = Math.max(4, max) / 4;
  const size = 10 ** Math.floor(Math.log10(raw));
  const step = [1, 2, 5, 10].find((n) => n * size >= raw) * size;
  return Array.from({ length: Math.ceil(Math.max(4, max) / step) + 1 }, (_, i) => i * step);
}

export function errorText(err, fallback) {
  const { message, errors } = err?.response?.data ?? {};
  return Object.values(errors ?? {}).flat()[0] ?? message ?? fallback;
}
