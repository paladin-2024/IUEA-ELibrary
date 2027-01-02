import { useEffect, useMemo } from 'react';
import { useQuery } from '@tanstack/react-query';
import { PlayIcon, PauseIcon } from '@hugeicons/core-free-icons';
import api from '../../services/api';
import useAuthStore from '../../store/authStore';
import usePlayer from '../../store/player';
import { TOPICS } from '../../lib/format';
import { FIRST_LINES, freshest, topicLook } from '../../lib/shelf';
import { Art, Icon } from '../../components/ui';
import { ShowArt } from '../../components/site/Book3D';
import ShelfStage from '../../components/site/ShelfStage';
import { BookCard, Ledge } from '../../components/site/books';
import { GoLink } from '../../components/site/go';

export const TopicTiles = () => (
  <ul className="grid grid-cols-2 gap-3 sm:grid-cols-3 sm:gap-4 lg:grid-cols-5">
    {TOPICS.map((t) => {
      const { color, ink, art } = topicLook(t);
      return (
        <li key={t}>
          <GoLink to={`/explore?topic=${t}`} className="topic-tile" style={{ background: color, color: ink }}>
            <span>{t}</span><img src={`/art/${art}.webp`} alt="" width="150" height="150" />
          </GoLink>
        </li>
      );
    })}
  </ul>
);

export const Section = ({ title, more, children, className = '' }) => (
  <section className={`mx-auto mt-16 max-w-[1520px] px-4 sm:mt-24 sm:px-8 ${className}`}>
    <div className="mb-6 flex items-baseline justify-between gap-4 sm:mb-8">
      <h2 className="site-title">{title}</h2>
      {more && <GoLink to={more} className="shrink-0 font-semibold text-violet-700 underline-offset-4 hover:underline">See all</GoLink>}
    </div>
    {children}
  </section>
);

function Listen({ shows }) {
  const { episode: current, playing, play } = usePlayer();
  const fresh = freshest(shows).slice(0, 4);
  if (!fresh.length) return null;
  return (
    <section className="stage mt-16 bg-gold-500 text-ink-900 sm:mt-24" aria-labelledby="listen-title">
      <div className="grid items-center gap-x-10 px-6 py-10 sm:px-12 lg:grid-cols-[1fr_1.15fr] lg:py-14">
        <div className="relative flex flex-col items-start pb-6 lg:pb-0">
          <h2 id="listen-title" className="hero-title !text-[clamp(2rem,4vw,3.5rem)]">Rest your eyes</h2>
          <p className="mt-3 max-w-[30ch] text-lg">Podcasts for the walk home.</p>
          <GoLink to="/podcasts" className="btn mt-6 !h-12 bg-ink-900 !px-7 text-white hover:bg-ink-700">All podcasts</GoLink>
          <img src="/art/headphone.webp" alt="" width="280" height="280" className="absolute -bottom-6 right-0 w-36 sm:w-48 lg:static lg:-mb-14 lg:mt-2 lg:w-[280px]" />
        </div>
        <ul>
          {fresh.map(({ show, episode }) => {
            const on = current?.audioUrl === episode.audioUrl && playing;
            return (
              <li key={show.id} className="border-t border-ink-900/15 first:border-0">
                <button className="group flex w-full items-center gap-4 py-4 text-left" onClick={() => play(show, episode)}>
                  <ShowArt show={show} className="w-[72px] rounded-2xl" />
                  <span className="min-w-0 flex-1"><span className="line-clamp-2 font-bold leading-snug">{episode.title}</span><span className="line-clamp-1">{show.title}</span></span>
                  <span className="grid size-12 shrink-0 place-items-center rounded-full bg-ink-900 text-white transition-transform group-hover:scale-110"><Icon icon={on ? PauseIcon : PlayIcon} size={22} /><span className="sr-only">{on ? 'Pause' : 'Play'}</span></span>
                </button>
              </li>
            );
          })}
        </ul>
      </div>
    </section>
  );
}

export default function HomePage() {
  const token = useAuthStore((s) => s.token);
  useEffect(() => { document.title = 'Usomi | Books to open, not just own'; }, []);
  const list = (sort) => ({ queryKey: ['shelf', sort], queryFn: () => api.get('/books', { params: { sort, limit: 12 } }).then((r) => r.data.books) });
  const loved = useQuery(list('popular')), fresh = useQuery(list('newest'));
  const reading = useQuery({ queryKey: ['continue'], queryFn: () => api.get('/books/continue').then((r) => r.data.books), enabled: !!token });
  const podcasts = useQuery({ queryKey: ['shows', 'All'], queryFn: () => api.get('/podcasts').then((r) => r.data.podcasts) });

  const current = token ? reading.data?.[0] : null;
  const waiting = token && reading.isPending;
  const books = useMemo(() => {
    if (!current) return FIRST_LINES;
    const percent = current.progress.percentComplete;
    const mine = { ...current, percent, line: `You are ${Math.round(percent)}% of the way through. Your page is still open.` };
    return [mine, ...FIRST_LINES.filter((b) => b.gutenbergId !== current.gutenbergId)];
  }, [current]);
  const rest = reading.data?.slice(1) ?? [];

  return (
    <>
      {waiting ? <div className="stage min-h-[720px] bg-violet-700" aria-busy="true" /> : <ShelfStage key={books[0].id} books={books} />}
      {rest.length > 0 && <Section title="Also on your nightstand" more="/me"><Ledge books={rest} color="#FFE6DC" /></Section>}
      <Section title="What are you in the mood for?"><TopicTiles /></Section>
      {loved.data?.length > 0 && (
        <Section title="Most loved">
          <ol className="ranked">
            {loved.data.slice(0, 10).map((b, i) => (
              <li key={b.id} aria-label={`Number ${i + 1}`}><span aria-hidden="true" style={{ color: ['#4B2FE0', '#FF6A3D', '#12B5A5', '#FFC145', '#7B5CFF'][i % 5] }}>{i + 1}</span><BookCard book={b} bare /></li>
            ))}
          </ol>
        </Section>
      )}
      <Listen shows={podcasts.data ?? []} />
      {fresh.data?.length > 0 && <Section title="Just landed" more="/explore"><Ledge books={fresh.data} /></Section>}
      {loved.isError && fresh.isError && (
        <div className="mt-16 flex flex-col items-center text-center"><Art name="wifi" size={96} /><p className="mt-4 font-bold">The shelves didn't load</p><button className="mt-2 font-semibold text-violet-700 underline underline-offset-4" onClick={() => { loved.refetch(); fresh.refetch(); }}>Try again</button></div>
      )}
    </>
  );
}
