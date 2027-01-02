import { useEffect } from 'react';
import { NavLink, Outlet, useLocation } from 'react-router-dom';
import toast from 'react-hot-toast';
import { Book02Icon, Cancel01Icon, HeadphonesIcon, Home03Icon, PauseIcon, PlayIcon, Search01Icon } from '@hugeicons/core-free-icons';
import useAuthStore from '../../store/authStore';
import usePlayer from '../../store/player';
import { clock } from '../../lib/format';
import { Icon } from '../ui';
import { ShowArt } from './Book3D';
import { GoLink } from './go';

const NAV = [
  { to: '/', end: true, icon: Home03Icon, label: 'Home' },
  { to: '/explore', icon: Search01Icon, label: 'Explore' },
  { to: '/podcasts', icon: HeadphonesIcon, label: 'Podcasts' },
  { to: '/me', icon: Book02Icon, label: 'My books' },
];

export function Header() {
  const user = useAuthStore((s) => s.user);
  const token = useAuthStore((s) => s.token);
  return (
    <header className="relative z-20 mx-auto flex h-[72px] max-w-[1520px] items-center gap-6 px-4 sm:px-8">
      <GoLink to="/" className="flex items-center gap-2.5 font-display text-xl font-bold"><img src="/favicon.svg" alt="" width="34" height="34" /> Usomi</GoLink>
      <nav aria-label="Main" className="ml-4 hidden md:block">
        <ul className="flex gap-1">
          {[...NAV, ...(user?.role === 'admin' ? [{ to: '/admin', label: 'Backstage' }] : [])].map(({ to, end, label }) => (
            <li key={to}><NavLink to={to} end={end} className="site-link">{({ isActive }) => <>{label}{isActive && <span className="ribbon absolute right-1/2 top-0 translate-x-1/2" />}</>}</NavLink></li>
          ))}
        </ul>
      </nav>
      <div className="ml-auto flex items-center gap-2">
        {user?.role === 'admin' && <NavLink to="/admin" className="btn btn-quiet btn-sm md:!hidden">Backstage</NavLink>}
        {token
          ? <GoLink to="/me" aria-label="Your books and account" className="grid size-11 place-items-center rounded-full bg-orange-500 font-bold">{(user?.name ?? '?')[0].toUpperCase()}</GoLink>
          : <><GoLink to="/login" className="btn hover:bg-paper-2">Sign in</GoLink><GoLink to="/register" className="btn btn-primary !hidden sm:!inline-flex">Join free</GoLink></>}
      </div>
    </header>
  );
}

/** Same bar as the phone app: icons on the page itself, with no band behind them. */
const TabBar = () => (
  <nav aria-label="Main" className="tab-bar md:hidden">
    {NAV.map(({ to, end, icon, label }) => (
      <NavLink key={to} to={to} end={end} className={({ isActive }) => `flex flex-1 flex-col items-center gap-1 text-xs ${isActive ? 'font-bold text-violet-700' : 'font-medium text-ink-500'}`}>
        <Icon icon={icon} size={24} />{label}
      </NavLink>
    ))}
  </nav>
);

function Player() {
  const { show, episode, playing, time, length, failed, toggle, seek, close } = usePlayer();
  useEffect(() => { if (failed) toast.error('This episode did not play. Try another one.'); }, [failed]);
  if (!episode) return null;
  return (
    <section aria-label="Now playing" className="player">
      <ShowArt show={show} className="w-[52px] rounded-xl" />
      <div className="min-w-0 flex-1">
        <p className="truncate font-semibold">{episode.title}</p>
        <div className="flex items-center gap-3 text-sm tabular-nums text-ink-300">
          <span>{clock(time)}</span>
          <input type="range" aria-label="Position" className="seek" min="0" max={Math.max(1, Math.floor(length))} value={Math.floor(time)} style={{ '--done': `${length ? (100 * time) / length : 0}%` }} onChange={(e) => seek(Number(e.target.value))} />
          <span>{clock(length)}</span>
        </div>
      </div>
      <button className="grid size-12 shrink-0 place-items-center rounded-full bg-gold-500 text-ink-900" aria-label={playing ? 'Pause' : 'Play'} onClick={toggle}><Icon icon={playing ? PauseIcon : PlayIcon} size={24} /></button>
      <button className="icon-btn !text-ink-300 hover:!bg-ink-700" aria-label="Close player" onClick={close}><Icon icon={Cancel01Icon} /></button>
    </section>
  );
}

export default function SiteLayout() {
  const { pathname } = useLocation();
  const playing = usePlayer((s) => !!s.episode);
  useEffect(() => { window.scrollTo(0, 0); }, [pathname]);
  return (
    <div className={playing ? 'pb-44 md:pb-28' : 'pb-24 md:pb-0'}>
      <a href="#main" className="btn btn-primary fixed left-4 top-2 z-50 -translate-y-20 focus:translate-y-0">Skip to content</a>
      <Header />
      <main id="main" tabIndex={-1} className="outline-none"><Outlet /></main>
      <footer className="mx-auto mt-24 flex max-w-[1520px] flex-wrap items-center justify-between gap-4 px-4 pb-10 text-ink-500 sm:px-8">
        <p className="text-balance">Books come from Standard Ebooks, Project Gutenberg and public libraries. They are free to read and always will be.</p>
      </footer>
      <Player />
      <TabBar />
    </div>
  );
}
