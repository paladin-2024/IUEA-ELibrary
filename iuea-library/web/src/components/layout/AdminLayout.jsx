import { useEffect, useState } from 'react';
import { NavLink, Outlet, useLocation } from 'react-router-dom';
import { useQueryClient } from '@tanstack/react-query';
import { Analytics01Icon, Book02Icon, Home03Icon, Logout03Icon, Menu01Icon, PodcastIcon, Settings02Icon, UserMultiple02Icon } from '@hugeicons/core-free-icons';
import useAuthStore from '../../store/authStore';
import { Avatar, Icon, Sheet } from '../ui';

const NAV = [
  { to: '/admin', end: true, icon: Home03Icon, label: 'Overview' },
  { to: '/admin/books', icon: Book02Icon, label: 'Books' },
  { to: '/admin/podcasts', icon: PodcastIcon, label: 'Podcasts' },
  { to: '/admin/users', icon: UserMultiple02Icon, label: 'Readers' },
  { to: '/admin/analytics', icon: Analytics01Icon, label: 'Reading' },
  { to: '/admin/settings', icon: Settings02Icon, label: 'Settings' },
];

const Brand = () => (
  <span className="flex items-center gap-2.5 font-display text-lg font-bold"><img src="/favicon.svg" alt="" width="30" height="30" /> Usomi</span>
);

function Nav() {
  const { user, logout } = useAuthStore();
  const qc = useQueryClient();
  return (
    <div className="flex h-full flex-col">
      <nav aria-label="Main">
        <ul className="space-y-1">
          {NAV.map(({ to, end, icon, label }) => (
            <li key={to}>
              <NavLink to={to} end={end} className={({ isActive }) =>
                `relative flex h-11 items-center gap-3 rounded-xl px-3 transition-colors ${isActive ? 'bg-violet-100 font-bold text-violet-900' : 'font-medium text-ink-700 hover:bg-paper-2'}`}>
                {({ isActive }) => <><Icon icon={icon} /> {label} {isActive && <span className="ribbon absolute right-4 top-0" />}</>}
              </NavLink>
            </li>
          ))}
        </ul>
      </nav>
      <div className="mt-auto flex items-center gap-3 pt-6">
        <Avatar name={user.name} />
        <div className="min-w-0 flex-1 text-sm">
          <p className="truncate font-semibold">{user.name}</p>
          <p className="truncate text-ink-500">{user.email}</p>
        </div>
        <button className="icon-btn" aria-label="Sign out" title="Sign out" onClick={() => { qc.clear(); logout(); }}><Icon icon={Logout03Icon} /></button>
      </div>
    </div>
  );
}

export default function AdminLayout() {
  const [menu, setMenu] = useState(false);
  const { pathname } = useLocation();
  useEffect(() => { setMenu(false); window.scrollTo(0, 0); }, [pathname]);

  return (
    <div className="lg:grid lg:grid-cols-[264px_1fr]">
      <a href="#main" className="btn btn-primary fixed left-4 top-2 z-50 -translate-y-20 focus:translate-y-0">Skip to content</a>
      <aside className="sticky top-0 hidden h-dvh flex-col border-r border-line bg-white p-5 lg:flex">
        <div className="px-2 pb-8 pt-2"><Brand /></div>
        <div className="min-h-0 flex-1"><Nav /></div>
      </aside>
      <div className="sticky top-0 z-10 flex items-center justify-between border-b border-line bg-white py-2 pl-5 pr-2 lg:hidden">
        <Brand />
        <button className="icon-btn" aria-label="Menu" onClick={() => setMenu(true)}><Icon icon={Menu01Icon} size={24} /></button>
      </div>
      {menu && <Sheet title={<Brand />} className="nav-drawer" onClose={() => setMenu(false)}><Nav /></Sheet>}
      <main id="main" tabIndex={-1} className="min-w-0 px-4 py-6 outline-none sm:px-8 sm:py-8">
        <div className="mx-auto max-w-[1240px]"><Outlet /></div>
      </main>
    </div>
  );
}
