import { useEffect, useState } from 'react';
import { useParams } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { PauseIcon, PlayIcon } from '@hugeicons/core-free-icons';
import api from '../../services/api';
import usePlayer from '../../store/player';
import { minutes, plural, shortDate } from '../../lib/format';
import { freshest, topicLook } from '../../lib/shelf';
import { Empty, Icon, ListState } from '../../components/ui';
import { ShowArt } from '../../components/site/Book3D';
import { GoLink } from '../../components/site/go';

const plain = (html) => new DOMParser().parseFromString(html ?? '', 'text/html').body.textContent.trim();

function PlayButton({ show, episode, children }) {
  const { episode: current, playing, play } = usePlayer();
  const on = current?.audioUrl === episode.audioUrl && playing;
  return <button className="btn !h-14 bg-ink-900 !px-8 !text-lg text-white hover:bg-ink-700" onClick={() => play(show, episode)}><Icon icon={on ? PauseIcon : PlayIcon} size={22} /> {on ? 'Pause' : children}</button>;
}

export function PodcastsPage() {
  const [topic, setTopic] = useState('All');
  useEffect(() => { document.title = 'Podcasts | Usomi'; }, []);
  const query = useQuery({
    queryKey: ['shows', topic],
    queryFn: () => api.get('/podcasts', { params: topic === 'All' ? {} : { category: topic } }).then((r) => r.data),
    select: (d) => (Array.isArray(d) ? { podcasts: d } : d),
  });
  const all = useQuery({ queryKey: ['show-topics'], queryFn: () => api.get('/podcasts').then((r) => r.data.categories), staleTime: Infinity });
  const shows = query.data?.podcasts ?? [];
  const lead = freshest(shows)[0];

  return (
    <>
      <section className="stage bg-gold-500">
        <div className="relative flex min-h-[380px] flex-col items-start justify-end px-6 pb-10 pt-44 sm:px-12 sm:pb-12 lg:min-h-[440px] lg:pr-[420px] lg:pt-14">
          <img src="/art/headphone.webp" alt="" width="320" height="320" className="absolute -right-4 top-0 w-48 sm:w-64 lg:bottom-0 lg:right-10 lg:top-auto lg:w-[360px]" />
          <h1 className="hero-title max-w-[16em] !text-[clamp(1.75rem,3.6vw,3.25rem)]">{lead ? lead.episode.title : 'Podcasts'}</h1>
          <p className="mb-7 mt-4 text-lg">{lead?.show.title ?? 'Something good for the walk home.'}</p>
          {lead && <PlayButton {...lead}>Play {minutes(lead.episode.duration)}</PlayButton>}
        </div>
      </section>
      <div className="mx-auto mt-10 max-w-[1520px] px-4 sm:px-8">
        <div className="-mx-4 mb-10 flex gap-2.5 overflow-x-auto px-4 pb-2 sm:mx-0 sm:flex-wrap sm:px-0">
          {(all.data ?? ['All']).map((t) => (
            <button key={t} aria-pressed={topic === t} onClick={() => setTopic(t)} className={`flex h-14 shrink-0 items-center gap-2 rounded-full pl-2.5 pr-6 font-semibold transition-colors ${topic === t ? 'bg-violet-700 text-white' : 'bg-violet-100 hover:bg-[#DDD4FF]'}`}>
              <img src={`/art/${t === 'All' ? 'headphone' : topicLook(t).art}.webp`} alt="" width="38" height="38" />{t}
            </button>
          ))}
        </div>
        <ListState query={query} count={shows.length} empty={<Empty art="mic" title="Nothing here yet">Popular shows for this topic are still on their way. Try again in a minute.</Empty>}>
          <ul className="grid grid-cols-2 gap-x-5 gap-y-9 sm:grid-cols-3 sm:gap-x-8 lg:grid-cols-4 xl:grid-cols-5">
            {shows.map((s) => (
              <li key={s.id}><GoLink to={`/podcasts/${s.id}`} className="show-card"><ShowArt show={s} className="w-full rounded-3xl" /><span className="mt-3 line-clamp-2 block font-semibold leading-snug">{s.title}</span><span className="line-clamp-1 text-sm text-ink-500">{s.author ?? s.hostName}</span></GoLink></li>
            ))}
          </ul>
        </ListState>
      </div>
    </>
  );
}

export function PodcastPage() {
  const { id } = useParams();
  const query = useQuery({ queryKey: ['show', id], queryFn: () => api.get(`/podcasts/${id}`, { timeout: 30_000 }).then((r) => r.data.podcast) });
  const { episode: current, playing, play } = usePlayer();
  const [shown, setShown] = useState(20);
  const show = query.data, { color, ink } = topicLook(show?.category);
  useEffect(() => { if (show) document.title = `${show.title} | Usomi`; }, [show]);
  return (
    <ListState query={query} count={1}>
      {show && (
        <>
          <section className="stage" style={{ background: color, color: ink }}>
            <div className="grid items-center gap-8 px-6 py-10 sm:px-12 sm:py-14 md:grid-cols-[320px_1fr]">
              <ShowArt show={show} className="w-52 rounded-[28px] shadow-[0_24px_48px_rgb(20_17_43/0.28)] md:w-80" />
              <div>
                <h1 className="font-display text-3xl font-bold leading-[1.1] tracking-tight sm:text-5xl">{show.title}</h1>
                <p className="mt-3 text-lg font-medium">{show.author ?? show.hostName}</p>
                <p className="mb-7 mt-4 line-clamp-4 max-w-[64ch]">{plain(show.description)}</p>
                {show.episodes?.[0] && <PlayButton show={show} episode={show.episodes[0]}>Play the latest</PlayButton>}
              </div>
            </div>
          </section>
          <section className="mx-auto mt-12 max-w-[960px] px-4 sm:px-8">
            <h2 className="site-title mb-4">{plural(show.episodes?.length ?? 0, 'episode')}</h2>
            <ul className="divide-y divide-line">
              {show.episodes?.slice(0, shown).map((e) => {
                const on = current?.audioUrl === e.audioUrl;
                return (
                  <li key={e.audioUrl}>
                    <button className="group flex w-full items-center gap-5 py-5 text-left" onClick={() => play(show, e)}>
                      <span className={`grid size-12 shrink-0 place-items-center rounded-full transition-colors ${on ? 'bg-orange-500 text-ink-900' : 'bg-violet-100 text-violet-700 group-hover:bg-violet-700 group-hover:text-white'}`}><Icon icon={on && playing ? PauseIcon : PlayIcon} size={22} /><span className="sr-only">{on && playing ? 'Pause' : 'Play'}</span></span>
                      <span className="min-w-0 flex-1"><span className="line-clamp-2 font-semibold leading-snug">{e.title}</span><span className="text-sm text-ink-500">{[e.publishDate && shortDate(e.publishDate), minutes(e.duration)].filter(Boolean).join(', ')}</span></span>
                    </button>
                  </li>
                );
              })}
            </ul>
            {show.episodes?.length > shown && <button className="btn btn-quiet mt-6" onClick={() => setShown(shown + 30)}>Show more episodes</button>}
          </section>
        </>
      )}
    </ListState>
  );
}
