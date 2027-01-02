import { useEffect } from 'react';
import { NavLink, Outlet, useLocation } from 'react-router-dom';
import { Header } from '../site/SiteLayout';

const NAV = [['/admin', 'chart', 'Overview'], ['/admin/books', 'notebook', 'Books'], ['/admin/podcasts', 'headphone', 'Podcasts'], ['/admin/users', 'chat', 'Readers'], ['/admin/analytics', 'clock', 'Reading'], ['/admin/settings', 'setting', 'Settings']];

/** Backstage: the same site, with the rooms readers don't see. */
export default function AdminLayout() {
  const { pathname } = useLocation();
  useEffect(() => { window.scrollTo(0, 0); }, [pathname]);
  return (
    <>
      <a href="#main" className="btn btn-primary fixed left-4 top-2 z-50 -translate-y-20 focus:translate-y-0">Skip to content</a>
      <Header />
      <nav aria-label="Backstage" className="mx-auto max-w-[1520px] overflow-x-auto px-4 pb-2 pt-2 sm:px-8">
        <ul className="flex gap-2.5">
          {NAV.map(([to, art, label]) => (
            <li key={to} className="shrink-0">
              <NavLink to={to} end={to === '/admin'} className={({ isActive }) => `flex h-14 items-center gap-2 rounded-full pl-2.5 pr-6 font-semibold transition-colors ${isActive ? 'bg-violet-700 text-white' : 'bg-violet-100 hover:bg-[#DDD4FF]'}`}>
                <img src={`/art/${art}.webp`} alt="" width="38" height="38" />{label}
              </NavLink>
            </li>
          ))}
        </ul>
      </nav>
      <main id="main" tabIndex={-1} className="mx-auto max-w-[1520px] px-4 pb-20 pt-10 outline-none sm:px-8 sm:pt-14"><Outlet /></main>
    </>
  );
}
