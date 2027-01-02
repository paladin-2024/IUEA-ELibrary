import { Area, AreaChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';
import { axisTicks, number, plural } from '../lib/format';

const LIGHT = { line: '#4B2FE0', grid: '#E8E6F0', text: '#6B6785', ring: '#FFFFFF' };
const ON_VIOLET = { line: '#FFC145', grid: '#6349E8', text: '#E4DEFF', ring: '#4B2FE0' };

function DayTip({ active, payload, noun }) {
  if (!active || !payload?.length) return null;
  const { label, count } = payload[0].payload;
  return (
    <div className="rounded-xl bg-ink-900 px-3 py-2 text-sm text-white">
      <strong>{plural(count, noun)}</strong> <span className="text-[#C9C5DB]">{label}</span>
    </div>
  );
}

/** One line over the last 30 days, with the same numbers as a table underneath. */
export function DayChart({ days, noun, onViolet = false, height = 220 }) {
  const c = onViolet ? ON_VIOLET : LIGHT;
  const ticks = axisTicks(Math.max(...days.map((d) => d.count)));
  const tick = { fontSize: 13, fill: c.text };
  return (
    <>
      <div aria-hidden="true">
        <ResponsiveContainer width="100%" height={height}>
          <AreaChart data={days} margin={{ top: 8, right: 8, left: -20, bottom: 0 }}>
            <CartesianGrid stroke={c.grid} vertical={false} />
            <XAxis dataKey="label" tick={tick} axisLine={false} tickLine={false} minTickGap={48} />
            <YAxis tick={tick} axisLine={false} tickLine={false} ticks={ticks} domain={[0, ticks.at(-1)]} interval={0} />
            <Tooltip content={<DayTip noun={noun} />} cursor={{ stroke: c.text }} />
            <Area dataKey="count" type="linear" stroke={c.line} strokeWidth={2} fill={c.line} fillOpacity={0.1} dot={false}
              activeDot={{ r: 5, fill: c.line, stroke: c.ring, strokeWidth: 2 }} isAnimationActive={false} />
          </AreaChart>
        </ResponsiveContainer>
      </div>
      <details className="mt-3 text-sm">
        <summary className="inline-block py-1 font-medium underline underline-offset-4">Show as a table</summary>
        <div className="mt-2 max-h-56 overflow-y-auto">
          <table className="w-full max-w-xs text-left tabular-nums">
            <thead><tr><th className="py-1 font-medium">Day</th><th className="py-1 text-right font-medium">Count</th></tr></thead>
            <tbody>{[...days].reverse().map((d) => <tr key={d.label}><td className="py-1">{d.label}</td><td className="py-1 text-right">{d.count}</td></tr>)}</tbody>
          </table>
        </div>
      </details>
    </>
  );
}

/** Ranked bars. Every value is printed, so there is nothing to hover for. */
export function RankedBars({ rows, unit }) {
  const max = Math.max(1, ...rows.map((r) => r.value));
  return (
    <ol className="space-y-4">
      {rows.map((r) => (
        <li key={r.id}>
          <div className="flex items-baseline justify-between gap-4">
            <span className="min-w-0 truncate"><span className="font-semibold">{r.name}</span>{r.detail && <span className="text-ink-500"> {r.detail}</span>}</span>
            <span className="shrink-0 text-sm tabular-nums text-ink-700">{unit ? plural(r.value, unit) : number(r.value)}</span>
          </div>
          <div className="mt-1.5 h-2" aria-hidden="true"><div className="h-full rounded-r bg-violet-700" style={{ width: `${(r.value / max) * 100}%` }} /></div>
        </li>
      ))}
    </ol>
  );
}

const DAYS = ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun'];
const STEPS = ['#F3F1FA', '#CFC5FF', '#9F8BFA', '#6D50EE', '#4B2FE0'];
const hourName = (h) => `${h % 12 || 12}${h < 12 ? 'am' : 'pm'}`;

/** When people read, by day and hour, as a real table so it can be read aloud. */
export function WeekHeatmap({ grid }) {
  const max = Math.max(1, ...grid.flat());
  return (
    <div className="relative overflow-x-auto pb-2">
      <table className="w-full min-w-[640px] table-fixed border-separate border-spacing-0.5 text-sm text-ink-500">
        <thead>
          <tr>
            <th className="w-11"><span className="sr-only">Day</span></th>
            {grid[0].map((_, h) => <th key={h} className="overflow-visible whitespace-nowrap text-left font-normal"><span className={h % 4 ? 'sr-only' : ''}>{hourName(h)}</span></th>)}
          </tr>
        </thead>
        <tbody>
          {grid.map((row, d) => (
            <tr key={DAYS[d]}>
              <th className="text-left font-normal">{DAYS[d]}</th>
              {row.map((n, h) => (
                <td key={h} title={`${DAYS[d]} ${hourName(h)}: ${plural(n, 'read')}`} className="h-7 rounded p-0 hover:outline-2 hover:outline-ink-900"
                  style={{ background: STEPS[n ? Math.ceil((n / max) * 4) : 0] }}><span className="sr-only">{n}</span></td>
              ))}
            </tr>
          ))}
        </tbody>
      </table>
      <p className="mt-3 flex items-center gap-2 text-sm text-ink-500">Quiet {STEPS.map((s) => <span key={s} className="size-4 rounded" style={{ background: s }} />)} Busy</p>
    </div>
  );
}
