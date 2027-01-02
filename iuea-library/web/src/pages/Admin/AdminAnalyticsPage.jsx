import { useQuery } from '@tanstack/react-query';
import api from '../../services/api';
import { DayChart, RankedBars, WeekHeatmap } from '../../components/charts';
import { Empty, ListState, PageHeader } from '../../components/ui';
import { fillDays, weekGrid } from '../../lib/format';

function Panel({ title, note, className = '', children }) {
  return (
    <section className={`panel min-w-0 p-6 ${className}`}>
      <h2 className="section-title">{title}</h2>
      <p className="mb-5 mt-1 text-sm text-ink-500">{note}</p>
      {children}
    </section>
  );
}

const total = (rows) => rows?.reduce((n, r) => n + r.count, 0);

export default function AdminAnalyticsPage() {
  const query = useQuery({ queryKey: ['analytics'], queryFn: () => api.get('/admin/analytics').then((r) => r.data) });
  const d = query.data ?? {};
  return (
    <>
      <PageHeader title="Reading" />
      <ListState query={query} count={1}>
        <div className="grid grid-cols-1 gap-6 xl:grid-cols-3">
          <Panel className="xl:col-span-2" title="Books opened each day" note="Last 30 days. A reader opening two books counts twice.">
            {total(d.dailyReads) ? <DayChart days={fillDays(d.dailyReads)} noun="book" height={280} /> : <Empty art="chart" title="No reading in the last 30 days" />}
          </Panel>
          <Panel title="New readers" note="Accounts made each day, last 30 days">
            {total(d.dailySignups) ? <DayChart days={fillDays(d.dailySignups)} noun="new reader" height={280} /> : <Empty art="mail" title="No new accounts in the last 30 days" />}
          </Panel>
          <Panel className="xl:col-span-3" title="When people read" note="Last 7 days, in your local time">
            {total(d.hourlyActivity) ? <WeekHeatmap grid={weekGrid(d.hourlyActivity)} /> : <Empty art="chart" title="No reading in the last 7 days" />}
          </Panel>
          <Panel className="xl:col-span-2" title="Most read books" note="Since the start">
            {d.topBooks?.length ? <RankedBars unit="reader" rows={d.topBooks.map((b) => ({ id: b.bookId, name: b.title, detail: b.author, value: b.sessions }))} /> : <Empty art="notebook" title="Nobody has opened a book yet" />}
          </Panel>
          <Panel title="Languages on the shelf" note="Books readers can open">
            {d.langDist?.length ? <RankedBars rows={d.langDist.slice(0, 8).map((l) => ({ id: l.name, name: l.name, value: l.value }))} /> : <Empty art="notebook" title="No books yet" />}
          </Panel>
        </div>
      </ListState>
    </>
  );
}
