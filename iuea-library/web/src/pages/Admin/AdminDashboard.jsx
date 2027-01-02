import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useMutation, useQuery } from '@tanstack/react-query';
import toast from 'react-hot-toast';
import { Megaphone01Icon } from '@hugeicons/core-free-icons';
import api from '../../services/api';
import { DayChart } from '../../components/charts';
import { Art, Avatar, Empty, Field, FormError, Icon, ListState, PageHeader, Sheet } from '../../components/ui';
import { BookCard } from '../../components/site/books';
import { errorText, fillDays, number, plural, shortDate } from '../../lib/format';

function MessageSheet({ onClose }) {
  const [form, setForm] = useState({ title: '', body: '' });
  const status = useQuery({ queryKey: ['status'], queryFn: () => api.get('/admin/status').then((r) => r.data) });
  const send = useMutation({
    mutationFn: () => api.post('/admin/notifications/push', form).then((r) => r.data),
    onSuccess: ({ sent }) => { toast.success(`Sent to ${plural(sent, 'phone')}`); onClose(); },
  });
  const set = (key) => (e) => setForm({ ...form, [key]: e.target.value });

  if (status.data?.notifications === false) {
    return (
      <Sheet title="Message readers" onClose={onClose}>
        <Empty art="megaphone" title="Notifications are not set up yet">
          Add the Firebase keys to the server first. <Link to="/admin/settings" className="font-semibold text-violet-700 underline underline-offset-4">See what is missing</Link>
        </Empty>
      </Sheet>
    );
  }
  return (
    <Sheet title="Message readers" onClose={onClose}>
      <form className="space-y-5" onSubmit={(e) => { e.preventDefault(); send.mutate(); }}>
        <p className="text-ink-700">This appears on the phone of every reader who allows announcements. It can't be taken back.</p>
        <Field label="Title"><input className="input" required maxLength={60} value={form.title} onChange={set('title')} /></Field>
        <Field label="Message"><textarea className="input" required maxLength={180} rows={4} value={form.body} onChange={set('body')} /></Field>
        <FormError>{send.isError && errorText(send.error, 'The message was not sent. Try again.')}</FormError>
        <button className="btn btn-primary w-full" disabled={send.isPending}>{send.isPending ? 'Sending' : 'Send to readers'}</button>
      </form>
    </Sheet>
  );
}

function ReadersPanel({ days }) {
  const today = days.at(-1).count;
  const best = days.reduce((a, b) => (b.count > a.count ? b : a));
  return (
    <section aria-labelledby="readers-title" className="relative overflow-hidden rounded-[32px] bg-violet-700 p-6 text-white sm:rounded-[48px] sm:p-12">
      <span className="absolute right-8 top-0 h-14 w-9 bg-orange-500 [clip-path:polygon(0_0,100%_0,100%_100%,50%_74%,0_100%)]" aria-hidden="true" />
      <h2 id="readers-title" className="pr-16 text-lg font-semibold">Readers in the last 30 days</h2>
      <div className="mt-2 flex flex-wrap items-baseline gap-x-4 gap-y-1">
        <p className="font-display text-7xl font-bold tracking-tight sm:text-8xl">{number(today)}</p>
        <p className="text-[#E4DEFF]">reading today{best.count > today && `. The busiest day was ${best.label}, with ${best.count}`}</p>
      </div>
      <div className="mt-6"><DayChart days={days} noun="reader" onViolet height={240} /></div>
    </section>
  );
}

export default function AdminDashboard() {
  const [messaging, setMessaging] = useState(false);
  const stats = useQuery({ queryKey: ['stats'], queryFn: () => api.get('/admin/stats').then((r) => r.data) });
  const analytics = useQuery({ queryKey: ['analytics'], queryFn: () => api.get('/admin/analytics').then((r) => r.data) });
  const s = stats.data?.stats ?? {};
  const top = (analytics.data?.topBooks ?? []).slice(0, 6);

  return (
    <>
      <PageHeader title="Overview">
        <button className="btn btn-quiet" onClick={() => setMessaging(true)}><Icon icon={Megaphone01Icon} /> Message readers</button>
        <Link to="/admin/books?add" className="btn btn-primary">Add books</Link>
      </PageHeader>

      <ListState query={stats} count={1}>
        <ReadersPanel days={fillDays(stats.data?.dailyReaders)} />
        <dl className="mt-4 grid grid-cols-2 gap-3 sm:gap-4 lg:grid-cols-4">
          {[['Readers', s.users, '#FFC145', 'star'], ['Books on the shelf', s.books, '#FF6A3D', 'notebook'], ['Books finished', s.completedBooks, '#12B5A5', 'trophy'], ['Downloads today', s.downloadsToday, '#EDE8FF', 'folder']].map(([label, value, color, art]) => (
            <div key={label} className="topic-tile !flex flex-col" style={{ background: color }}>
              <dt className="order-last font-sans text-base font-semibold tracking-normal">{label}</dt>
              <dd className="text-4xl sm:text-6xl">{number(value)}</dd>
              <img src={`/art/${art}.webp`} alt="" width="150" height="150" className="max-sm:!size-[76px]" />
            </div>
          ))}
        </dl>
      </ListState>

      <section className="mt-16">
          <h2 className="site-title mb-4">Most read</h2>
          <ListState query={analytics} count={top.length} empty={<Empty art="notebook" title="Nobody has opened a book yet">Books appear here once people start reading.</Empty>}>
            <ol className="ranked">
              {top.map((b, i) => (
                <li key={b.bookId} className="!h-[262px]" aria-label={`Number ${i + 1}`}>
                  <span aria-hidden="true" className="!bottom-9" style={{ color: ['#4B2FE0', '#FF6A3D', '#12B5A5', '#FFC145', '#7B5CFF'][i % 5] }}>{i + 1}</span>
                  <BookCard book={{ ...b, id: b.bookId }} bare /><p className="mt-3 text-sm font-semibold">{plural(b.sessions, 'reader')}</p>
                </li>
              ))}
            </ol>
          </ListState>
        </section>
        <section className="mt-14">
          <div className="mb-3 flex items-center justify-between gap-4">
            <h2 className="site-title">Newest readers</h2>
            <Link to="/admin/users" className="font-semibold text-violet-700 underline-offset-4 hover:underline">See all</Link>
          </div>
          <ListState query={stats} count={stats.data?.recentUsers.length} empty={<Art name="mail" />}>
            <ul className="grid gap-x-12 sm:grid-cols-2 xl:grid-cols-3">
              {stats.data?.recentUsers.slice(0, 6).map((u) => (
                <li key={u.id} className="flex items-center gap-3 py-3">
                  <Avatar name={u.name} />
                  <div className="min-w-0 flex-1">
                    <p className="truncate font-semibold">{u.name}</p>
                    <p className="truncate text-sm text-ink-500">{u.email}</p>
                  </div>
                  <span className="shrink-0 text-sm text-ink-500">{shortDate(u.createdAt)}</span>
                </li>
              ))}
            </ul>
          </ListState>
        </section>
      {messaging && <MessageSheet onClose={() => setMessaging(false)} />}
    </>
  );
}
