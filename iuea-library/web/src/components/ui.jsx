import { useEffect, useId, useRef, useState } from 'react';
import { HugeiconsIcon } from '@hugeicons/react';
import { ArrowLeft02Icon, ArrowRight02Icon, Cancel01Icon, Search01Icon } from '@hugeicons/core-free-icons';
import { TOPICS, number } from '../lib/format';

export const Icon = ({ icon, size = 20, className }) => (
  <HugeiconsIcon icon={icon} size={size} strokeWidth={1.75} className={className} aria-hidden="true" />
);

export const Art = ({ name, size = 72 }) => <img src={`/art/${name}.webp`} alt="" width={size} height={size} />;

export function PageHeader({ title, children }) {
  useEffect(() => { document.title = `${title} | Usomi backstage`; }, [title]);
  return (
    <header className="mb-6 flex min-h-11 flex-wrap items-center justify-between gap-4">
      <h1 className="page-title">{title}</h1>
      {children && <div className="flex flex-wrap gap-3">{children}</div>}
    </header>
  );
}

/** Side panel on the native dialog, which brings the focus trap and Escape with it. */
export function Sheet({ title, onClose, className = '', children }) {
  const ref = useRef(null);
  const id = useId();
  useEffect(() => { if (!ref.current.open) ref.current.showModal(); }, []);
  return (
    <dialog ref={ref} aria-labelledby={id} className={`sheet ${className}`} onClose={(e) => e.target === ref.current && onClose()}
      onMouseDown={(e) => e.target === ref.current && ref.current.close()}>
      <div className="flex items-center justify-between gap-4 py-4 pl-6 pr-4">
        <h2 id={id} className="text-xl font-bold">{title}</h2>
        <button type="button" className="icon-btn" aria-label="Close" onClick={() => ref.current.close()}><Icon icon={Cancel01Icon} /></button>
      </div>
      <div className="min-h-0 flex-1 overflow-y-auto px-6 pb-8">{children}</div>
    </dialog>
  );
}

export function Field({ label, hint, children }) {
  return (
    <label className="block">
      <span className="mb-1.5 block text-sm font-semibold">{label}</span>
      {children}
      {hint && <span className="mt-1.5 block text-sm text-ink-500">{hint}</span>}
    </label>
  );
}

/** Our topics, plus whatever an older item already carries so saving never changes it silently. */
export function TopicSelect({ value, topics = TOPICS, ...props }) {
  const options = !value || topics.includes(value) ? topics : [value, ...topics];
  return (
    <select className="input" value={value} {...props}>
      {options.map((t) => <option key={t}>{t}</option>)}
    </select>
  );
}

export function SearchBox({ label, value, onChange }) {
  return (
    <div className="relative min-w-0 flex-1 basis-64">
      <Icon icon={Search01Icon} className="pointer-events-none absolute left-4 top-1/2 -translate-y-1/2 text-ink-500" />
      <input type="search" className="input !pl-12" aria-label={label} placeholder={label} value={value} onChange={(e) => onChange(e.target.value)} />
    </div>
  );
}

export function useDebounced(value, ms = 300) {
  const [late, setLate] = useState(value);
  useEffect(() => {
    const t = setTimeout(() => setLate(value), ms);
    return () => clearTimeout(t);
  }, [value, ms]);
  return late;
}

export function Cover({ src, square = false }) {
  const [broken, setBroken] = useState(false);
  const size = square ? 'size-12 rounded-xl' : 'h-16 w-11 rounded-md';
  return src && !broken
    ? <img src={src} alt="" loading="lazy" onError={() => setBroken(true)} className={`${size} shrink-0 bg-paper-2 object-cover`} />
    : <span className={`${size} grid shrink-0 place-items-center bg-gold-100`}><Art name={square ? 'headphone' : 'notebook'} size={28} /></span>;
}

export const Avatar = ({ name }) => (
  <span aria-hidden="true" className="grid size-10 shrink-0 place-items-center rounded-full bg-violet-100 text-sm font-bold text-violet-900">
    {(name || '?').split(' ').filter(Boolean).slice(0, 2).map((w) => w[0]).join('').toUpperCase()}
  </span>
);

export const Status = ({ on, children }) => (
  <span className={`inline-flex shrink-0 whitespace-nowrap rounded-full px-2.5 py-1 text-sm font-medium ${on ? 'bg-teal-100 text-[#07554E]' : 'bg-paper-2 text-ink-700'}`}>{children}</span>
);

export const FormError = ({ children }) => children && (
  <p role="alert" className="rounded-xl bg-error-soft px-4 py-3 text-sm font-medium text-[#8E1024]">{children}</p>
);

export function Empty({ art, title, children }) {
  return (
    <div className="flex flex-col items-center px-6 py-12 text-center">
      <Art name={art} />
      <p className="mt-4 font-bold">{title}</p>
      {children && <p className="mt-1 max-w-sm text-ink-700">{children}</p>}
    </div>
  );
}

/** Loading, failed and empty states around a list, so every page handles all three. */
export function ListState({ query, empty, count, children }) {
  if (query.isPending) {
    return (
      <div role="status" className="space-y-4 p-4">
        <span className="sr-only">Loading</span>
        {[0, 1, 2, 3, 4].map((i) => <div key={i} className="skeleton h-14" />)}
      </div>
    );
  }
  if (query.isError) {
    return (
      <Empty art="lock" title="This didn't load">
        The server didn't answer.{' '}
        <button className="font-semibold text-violet-700 underline underline-offset-4" onClick={() => query.refetch()}>Try again</button>
      </Empty>
    );
  }
  return count ? children : empty;
}

export function Pager({ page, pages, total, noun, onPage }) {
  if (pages <= 1) return null;
  return (
    <nav aria-label="Pages" className="flex items-center justify-between gap-4 border-t border-line px-4 py-3 text-sm text-ink-700">
      <span>{number(total)} {noun}, page {page} of {pages}</span>
      <span className="flex">
        <button className="icon-btn" aria-label="Previous page" disabled={page <= 1} onClick={() => onPage(page - 1)}><Icon icon={ArrowLeft02Icon} /></button>
        <button className="icon-btn" aria-label="Next page" disabled={page >= pages} onClick={() => onPage(page + 1)}><Icon icon={ArrowRight02Icon} /></button>
      </span>
    </nav>
  );
}
