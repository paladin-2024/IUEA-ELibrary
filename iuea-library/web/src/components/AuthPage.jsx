import { useEffect, useState } from 'react';
import { ViewIcon, ViewOffSlashIcon } from '@hugeicons/core-free-icons';
import { Art, Icon } from './ui';

/** One white page, like the app's sign-in. */
export default function AuthPage({ art, title, subtitle, children }) {
  useEffect(() => { document.title = `${title} | Usomi admin`; }, [title]);
  return (
    <main className="grid min-h-dvh place-items-center bg-white px-6 py-10">
      <div className="w-full max-w-[400px]">
        <div className="mb-8 flex flex-col items-center text-center">
          {art ? <Art name={art} size={104} /> : <img src="/favicon.svg" alt="Usomi" width="88" height="88" />}
          <h1 className="page-title mt-5">{title}</h1>
          <p className="mt-2 text-balance text-ink-700">{subtitle}</p>
        </div>
        {children}
      </div>
    </main>
  );
}

export function PasswordInput(props) {
  const [shown, setShown] = useState(false);
  return (
    <span className="relative block">
      <input className="input !pr-14" type={shown ? 'text' : 'password'} required {...props} />
      <button type="button" className="icon-btn absolute right-1 top-0.5" aria-label={shown ? 'Hide password' : 'Show password'} onClick={(e) => { e.preventDefault(); setShown(!shown); }}>
        <Icon icon={shown ? ViewOffSlashIcon : ViewIcon} />
      </button>
    </span>
  );
}
