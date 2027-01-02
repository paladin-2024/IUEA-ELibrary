import { useEffect } from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import api from '../../services/api';
import useAuthStore from '../../store/authStore';
import { number } from '../../lib/format';
import { Empty, ListState } from '../../components/ui';
import { Ledge } from '../../components/site/books';
import { GoLink } from '../../components/site/go';
import { Section } from './HomePage';

export default function MyBooksPage() {
  const { token, user, logout } = useAuthStore();
  const qc = useQueryClient();
  useEffect(() => { document.title = 'My books | Usomi'; }, []);
  const query = useQuery({ queryKey: ['progress'], queryFn: () => api.get('/progress').then((r) => r.data.progress), enabled: !!token });
  const streak = useQuery({ queryKey: ['streaks'], queryFn: () => api.get('/streaks').then((r) => r.data), enabled: !!token });

  if (!token) {
    return (
      <section className="stage bg-violet-700 text-white">
        <div className="relative flex min-h-[560px] flex-col items-start justify-center px-6 py-14 sm:px-12">
          <img src="/art/bookmark.webp" alt="" width="320" height="320" className="absolute -bottom-6 right-0 w-44 sm:w-72 lg:right-16 lg:w-[380px]" />
          <h1 className="hero-title max-w-[12em]">A shelf that remembers your page</h1>
          <p className="mt-4 max-w-[38ch] text-lg text-[#E4DEFF]">Join to save books and pick up on any phone or computer, right where you stopped.</p>
          <div className="mt-8 flex gap-3"><GoLink to="/register" className="btn btn-gold !h-12 !px-7">Join free</GoLink><GoLink to="/login" className="btn !h-12 bg-white/12 !px-7 hover:bg-white/20">Sign in</GoLink></div>
        </div>
      </section>
    );
  }

  const rows = (query.data ?? []).filter((p) => p.book);
  const pick = (test) => rows.filter(test).map((p) => ({ ...p.book, percent: p.percentComplete }));
  const reading = pick((p) => p.percentComplete > 0 && !p.isCompleted), later = pick((p) => p.isSaved && !(p.percentComplete > 0)), done = pick((p) => p.isCompleted);
  const facts = [['notebook', done.length, done.length === 1 ? 'book finished' : 'books finished'], ['clock', Math.round((streak.data?.totalReadingMinutes ?? 0) / 60), 'hours read'], ['fire', streak.data?.currentStreak ?? 0, 'days in a row']];

  return (
    <>
      <section className="stage bg-violet-700 text-white">
        <div className="flex flex-wrap items-end justify-between gap-8 px-6 py-10 sm:px-12 sm:py-14">
          <div><h1 className="hero-title">{user?.name.split(' ')[0] ?? 'My'}{user && '’s'} shelf</h1>
            <button className="mt-4 font-semibold text-[#E4DEFF] underline underline-offset-4 hover:text-white" onClick={() => { qc.clear(); logout(); }}>Sign out</button></div>
          <dl className="grid w-full grid-cols-3 gap-2 sm:flex sm:w-auto sm:gap-4">
            {facts.map(([art, value, label]) => <div key={art} className="flex min-w-0 flex-col items-center rounded-3xl bg-white px-2 py-5 text-center text-ink-900 sm:w-36"><img src={`/art/${art}.webp`} alt="" width="56" height="56" /><dd className="mt-2 font-display text-2xl font-bold">{number(value)}</dd><dt className="order-last text-sm text-ink-700">{label}</dt></div>)}
          </dl>
        </div>
      </section>
      <ListState query={query} count={reading.length + later.length + done.length} empty={<div className="pt-12"><Empty art="notebook" title="Your shelf is waiting">Open any book, or save one for later, and it appears here.</Empty><p className="text-center"><GoLink to="/explore" className="btn btn-primary">Find a book</GoLink></p></div>}>
        {reading.length > 0 && <Section title="Reading now"><Ledge books={reading} color="#FFE6DC" /></Section>}
        {later.length > 0 && <Section title="For later"><Ledge books={later} /></Section>}
        {done.length > 0 && <Section title="Finished"><Ledge books={done} color="#D5F5F1" /></Section>}
      </ListState>
    </>
  );
}
