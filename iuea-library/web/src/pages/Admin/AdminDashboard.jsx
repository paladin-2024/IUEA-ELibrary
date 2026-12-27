import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useMutation, useQuery } from '@tanstack/react-query';
import toast from 'react-hot-toast';
import { Megaphone01Icon } from '@hugeicons/core-free-icons';
import api from '../../services/api';
import { DayChart, RankedBars } from '../../components/charts';
import { Art, Avatar, Empty, Field, FormError, Icon, ListState, PageHeader, Sheet } from '../../components/ui';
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
    <section aria-labelledby="readers-title" className="relative overflow-hidden rounded-3xl bg-violet-700 p-6 text-white sm:p-8">
      <span className="absolute right-8 top-0 h-14 w-9 bg-orange-500 [clip-path:polygon(0_0,100%_0,100%_100%,50%_74%,0_100%)]" aria-hidden="true" />
      <h2 id="readers-title" className="pr-16 font-semibold">Readers in the last 30 days</h2>
      <div className="mt-2 flex flex-wrap items-baseline gap-x-4 gap-y-1">
        <p className="text-5xl font-bold">{number(today)}</p>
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
        <dl className="panel mt-6 grid grid-cols-2 lg:grid-cols-4">
          {[['Readers', s.users], ['Books on the shelf', s.books], ['Books finished', s.completedBooks], ['Downloads today', s.downloadsToday]].map(([label, value]) => (
            <div key={label} className="flex flex-col-reverse justify-end px-6 py-5">
              <dt className="text-ink-700">{label}</dt>
              <dd className="text-3xl font-bold">{number(value)}</dd>
            </div>
          ))}
        </dl>
      </ListState>

      <div className="mt-6 grid grid-cols-1 gap-6 xl:grid-cols-[1.25fr_1fr]">
        <section className="panel p-6">
          <h2 className="section-title mb-5">Most read books</h2>
          <ListState query={analytics} count={top.length} empty={<Empty art="notebook" title="Nobody has opened a book yet">Books appear here once people start reading.</Empty>}>
            <RankedBars unit="reader" rows={top.map((b) => ({ id: b.bookId, name: b.title, detail: b.author, value: b.sessions }))} />
          </ListState>
        </section>
        <section className="panel p-6">
          <div className="mb-3 flex items-center justify-between gap-4">
            <h2 className="section-title">Newest readers</h2>
            <Link to="/admin/users" className="font-semibold text-violet-700 underline-offset-4 hover:underline">See all</Link>
          </div>
          <ListState query={stats} count={stats.data?.recentUsers.length} empty={<Art name="mail" />}>
            <ul className="divide-y divide-line">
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
      </div>
      {messaging && <MessageSheet onClose={() => setMessaging(false)} />}
    </>
  );
}
