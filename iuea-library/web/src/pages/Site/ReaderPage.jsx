import { useCallback, useEffect, useLayoutEffect, useMemo, useRef, useState } from 'react';
import { flushSync } from 'react-dom';
import { useParams } from 'react-router-dom';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { ArrowLeft02Icon, ArrowRight02Icon, Cancel01Icon, Menu02Icon, TextFontIcon } from '@hugeicons/core-free-icons';
import api from '../../services/api';
import useAuthStore from '../../store/authStore';
import useReading from '../../store/reading';
import { clean, fromPercent, resolve, startsWithLine, toPercent } from '../../lib/epub';
import { firstLineOf } from '../../lib/shelf';
import { errorText } from '../../lib/format';
import { Empty, Icon, Sheet } from '../../components/ui';
import { useGo } from '../../components/site/go';
import { bookQuery, fileQuery, progressQuery } from './queries';

const GAP = 96;
const PAPERS = [['white', 'White', '#FFFFFF'], ['sepia', 'Sepia', '#F6EAD3'], ['dark', 'Night', '#15122A']];

function Look({ onClose }) {
  const { size, paper, face, setLook } = useReading();
  return (
    <Sheet title="How it looks" onClose={onClose}>
      <div className="space-y-8 pt-2">
        <div>
          <p className="mb-3 font-semibold">Text size</p>
          <div className="flex items-center gap-4">
            <button className="btn btn-quiet !w-16 !text-sm" aria-label="Smaller text" disabled={size <= 15} onClick={() => setLook({ size: size - 2 })}>A</button>
            <span className="w-10 text-center tabular-nums">{size}</span>
            <button className="btn btn-quiet !w-16 !text-xl" aria-label="Larger text" disabled={size >= 31} onClick={() => setLook({ size: size + 2 })}>A</button>
          </div>
        </div>
        <div>
          <p className="mb-3 font-semibold">Paper</p>
          <div className="flex gap-3">{PAPERS.map(([id, label, color]) => (
            <button key={id} aria-pressed={paper === id} onClick={() => setLook({ paper: id })} className={`flex h-20 flex-1 items-end rounded-2xl p-3 font-semibold ${paper === id ? 'ring-3 ring-violet-700' : 'ring-1 ring-line'} ${id === 'dark' ? 'text-white' : 'text-ink-900'}`} style={{ background: color }}>{label}</button>
          ))}</div>
        </div>
        <div>
          <p className="mb-3 font-semibold">Letters</p>
          <div className="flex gap-3">{[['serif', 'Classic', 'Lora'], ['sans', 'Modern', 'DM Sans']].map(([id, label, font]) => (
            <button key={id} aria-pressed={face === id} onClick={() => setLook({ face: id })} style={{ fontFamily: font }} className={`h-16 flex-1 rounded-2xl text-xl ${face === id ? 'ring-3 ring-violet-700' : 'ring-1 ring-line'}`}>{label}</button>
          ))}</div>
        </div>
      </div>
    </Sheet>
  );
}

/** Keeps the reader's place: on the server when signed in, on this device otherwise. */
function usePlace(book) {
  const token = useAuthStore((s) => s.token);
  const setPlace = useReading((s) => s.setPlace);
  const qc = useQueryClient();
  const pending = useRef(null), since = useRef(Date.now()), timer = useRef(0);

  const flush = useCallback(() => {
    clearTimeout(timer.current);
    if (!pending.current) return;
    const { percent, chapter } = pending.current;
    pending.current = null;
    if (!token) return setPlace(book.id, percent);
    const minutesRead = Math.floor((Date.now() - since.current) / 60_000);
    since.current += minutesRead * 60_000;
    // The app's exact position no longer applies, so it reopens at this percentage instead.
    api.put(`/progress/${book.id}`, { percentComplete: percent, currentChapter: chapter, currentCfi: null, device: 'web', minutesRead })
      .then(() => { qc.invalidateQueries({ queryKey: ['progress'] }); qc.invalidateQueries({ queryKey: ['continue'] }); })
      .catch(() => { pending.current ??= { percent, chapter }; });
  }, [book.id, qc, setPlace, token]);

  useEffect(() => {
    const hide = () => document.visibilityState === 'hidden' && flush();
    document.addEventListener('visibilitychange', hide);
    return () => { document.removeEventListener('visibilitychange', hide); flush(); };
  }, [flush]);

  return useCallback((percent, chapter) => {
    pending.current = { percent, chapter };
    clearTimeout(timer.current);
    timer.current = setTimeout(flush, 1500);
  }, [flush]);
}

function OpenBook({ book, epub, start }) {
  const go = useGo();
  const { size, paper, face } = useReading();
  const desk = useRef(null), left = useRef(null), right = useRef(null), swipe = useRef(null);
  // The line to show, until the reader turns a page: fonts and pictures arrive late and move it.
  const target = useRef(start.find);
  const [box, setBox] = useState(null);
  const [place, setPlace] = useState({ item: start.item, frac: start.frac });
  const [pages, setPages] = useState(1);
  const [sheet, setSheet] = useState(null);
  const savePlace = usePlace(book);
  const moved = useRef(false);

  const chapter = epub.chapters[place.item];
  const step = box?.two ? 2 : 1;
  const raw = Math.min(pages - 1, Math.floor(place.frac * pages + 1e-6));
  const page = raw - (raw % step);
  const atEnd = place.item === epub.chapters.length - 1 && page + step >= pages;
  const percent = atEnd ? 100 : toPercent(epub.sizes, place.item, page / pages);

  useLayoutEffect(() => {
    const measure = () => {
      const { clientWidth: w, clientHeight: h } = desk.current;
      const two = w >= 1000, pad = w < 640 ? 24 : 64;
      const now = { two, w: Math.floor(two ? Math.min(w / 2 - pad * 1.5 - 40, 560) : Math.min(w - pad * 2, 620)), h: h - (w < 640 ? 24 : 72), pad };
      setBox((old) => (old && Object.keys(now).every((k) => old[k] === now[k]) ? old : now));
    };
    measure();
    const size = new ResizeObserver(measure);
    size.observe(desk.current);
    return () => size.disconnect();
  }, []);

  // Pours the chapter into the page columns, then counts them.
  useLayoutEffect(() => {
    if (!box) return undefined;
    const flows = [left.current, right.current].filter(Boolean);
    for (const flow of flows) flow.replaceChildren(clean(chapter.body, chapter.path));
    const count = () => {
      const total = Math.max(1, Math.round((left.current.scrollWidth + GAP) / (box.w + GAP)));
      setPages(total);
      const el = target.current?.(left.current);
      if (el) setPlace((p) => ({ ...p, frac: Math.min(total - 1, Math.floor(el.offsetLeft / (box.w + GAP))) / total }));
    };
    count();
    let live = true;
    const pictures = flows.flatMap((f) => [...f.querySelectorAll('img[data-src]')]);
    Promise.all(pictures.map(async (img) => { img.src = (await epub.image(img.dataset.src)) ?? ''; await img.decode().catch(() => {}); }))
      .then(() => { if (live && left.current && pictures.length) count(); });
    document.fonts.ready.then(() => live && left.current && count());
    return () => { live = false; };
  }, [chapter, epub, box, size, face]);

  useEffect(() => { if (moved.current) savePlace(percent, place.item); }, [percent, place.item, savePlace]);

  /** Turns the paper: the old page swings away and the new one lands on the other side. */
  const turn = useCallback((direction, change) => {
    moved.current = true;
    if (!document.startViewTransition || window.matchMedia('(prefers-reduced-motion: reduce)').matches) return change();
    const root = document.documentElement;
    root.dataset.turn = direction;
    const t = document.startViewTransition(() => flushSync(change));
    return t.finished.finally(() => { delete root.dataset.turn; });
  }, []);
  const next = useCallback(() => {
    if (atEnd) return;
    target.current = null;
    turn(box.two ? 'next' : 'next-one', () => setPlace(page + step < pages ? { item: place.item, frac: (page + step) / pages } : { item: place.item + 1, frac: 0 }));
  }, [atEnd, box, page, pages, place.item, step, turn]);
  const previous = useCallback(() => {
    if (page === 0 && place.item === 0) return;
    target.current = null;
    turn(box.two ? 'back' : 'back-one', () => setPlace(page > 0 ? { item: place.item, frac: (page - step) / pages } : { item: place.item - 1, frac: 1 }));
  }, [box, page, pages, place.item, step, turn]);
  const jump = ({ path, id }) => {
    const item = epub.chapters.findIndex((c) => c.path === path);
    if (item < 0) return;
    const find = (flow) => (id ? flow.querySelector(`[data-id="${CSS.escape(id)}"]`) : flow.firstElementChild);
    moved.current = true;
    target.current = find;
    if (item === place.item) {
      const el = find(left.current);
      if (el) setPlace({ item, frac: Math.floor(el.offsetLeft / (box.w + GAP)) / pages });
    } else setPlace({ item, frac: 0 });
  };

  useEffect(() => {
    const key = (e) => {
      if (sheet || e.target.closest?.('input, button') && e.key === ' ') return;
      if (['ArrowRight', 'PageDown', ' '].includes(e.key)) { e.preventDefault(); next(); }
      if (['ArrowLeft', 'PageUp'].includes(e.key)) { e.preventDefault(); previous(); }
    };
    window.addEventListener('keydown', key);
    return () => window.removeEventListener('keydown', key);
  }, [next, previous, sheet]);

  const onPageClick = (e) => {
    const link = e.target.closest('a');
    if (link?.dataset.href) { e.preventDefault(); return jump(resolve(link.dataset.href, chapter.path)); }
    if (link || !getSelection().isCollapsed) return undefined;
    const r = desk.current.getBoundingClientRect(), x = (e.clientX - r.left) / r.width;
    return x > 0.62 ? next() : x < 0.38 ? previous() : undefined;
  };

  const flow = (n) => ({
    width: box.w, height: box.h, columnWidth: box.w, columnGap: GAP, fontSize: size, transform: `translateX(${-n * (box.w + GAP)}px)`,
  });

  return (
    <div className="reader" data-paper={paper} data-face={face}>
      <header className="flex items-center gap-1 px-2 py-2 sm:px-4">
        <button className="icon-btn !text-inherit" aria-label="Close the book" onClick={() => go(`/books/${book.id}`)}><Icon icon={Cancel01Icon} size={24} /></button>
        <p className="min-w-0 flex-1 truncate text-center font-semibold">{book.title}</p>
        <button className="icon-btn !text-inherit" aria-label="How it looks" onClick={() => setSheet('look')}><Icon icon={TextFontIcon} size={22} /></button>
        {epub.toc.length > 0 && <button className="icon-btn !text-inherit" aria-label="Contents" onClick={() => setSheet('contents')}><Icon icon={Menu02Icon} size={22} /></button>}
      </header>

      <div ref={desk} className="relative grid min-h-0 flex-1 place-items-center overflow-hidden" onClick={onPageClick}
        onTouchStart={(e) => { swipe.current = e.touches[0].clientX; }}
        onTouchEnd={(e) => { const dx = e.changedTouches[0].clientX - swipe.current; if (Math.abs(dx) > 48 && getSelection().isCollapsed) (dx < 0 ? next : previous)(); }}>
        {box && (
          <article className="spread" data-two={box.two || undefined} aria-label={`${book.title}, ${Math.round(percent)} percent read`}>
            <div className="sheet-page page-l" style={{ padding: box.two ? `36px ${box.pad}px 36px ${box.pad / 2 + 24}px` : `12px ${box.pad}px` }}><div className="page-window" style={{ width: box.w, height: box.h }}><div ref={left} className="flow" style={flow(page)} /></div></div>
            {box.two && <div className="sheet-page page-r" style={{ padding: `36px ${box.pad / 2 + 24}px 36px ${box.pad}px` }} aria-hidden={page + 1 >= pages}><div className="page-window" style={{ width: box.w, height: box.h }}><div ref={right} className="flow" style={flow(page + 1)} /></div></div>}
          </article>
        )}
      </div>

      <footer className="flex items-center gap-3 px-3 pb-3 pt-1 sm:gap-6 sm:px-8 sm:pb-5">
        <button className="icon-btn !text-inherit" aria-label="Previous page" disabled={page === 0 && place.item === 0} onClick={previous}><Icon icon={ArrowLeft02Icon} size={24} /></button>
        <div className="place-line" role="progressbar" aria-label="How far you are" aria-valuenow={Math.round(percent)} aria-valuemin="0" aria-valuemax="100"><span style={{ left: `${percent}%` }} /><i style={{ transform: `scaleX(${percent / 100})` }} /></div>
        <span className="w-11 text-right text-sm font-semibold tabular-nums">{Math.round(percent)}%</span>
        <button className="icon-btn !text-inherit" aria-label="Next page" disabled={atEnd} onClick={next}><Icon icon={ArrowRight02Icon} size={24} /></button>
      </footer>

      {sheet === 'look' && <Look onClose={() => setSheet(null)} />}
      {sheet === 'contents' && (
        <Sheet title="Contents" onClose={() => setSheet(null)}>
          <ol>{epub.toc.map((c, i) => <li key={i}><button className="w-full rounded-xl px-3 py-3 text-left hover:bg-paper-2" onClick={() => { jump(c); setSheet(null); }}>{c.title}</button></li>)}</ol>
        </Sheet>
      )}
    </div>
  );
}

/** A saved place wins. A new book opens at its first line when we know it, else after the library's cover notes. */
function startOf(book, epub, percent) {
  if (percent > 0) return fromPercent(epub.sizes, percent);
  const line = firstLineOf(book);
  if (line) {
    const find = (root) => [...root.querySelectorAll('p')].find((p) => startsWithLine(p.textContent, line));
    const item = epub.chapters.findIndex((c) => find(c.body));
    if (item >= 0) return { item, frac: 0, find };
  }
  const first = epub.toc.find((c) => !/^(title ?page|imprint|half ?title)/i.test(c.title) && epub.chapters.some((ch) => ch.path === c.path));
  if (!first) return { item: 0, frac: 0 };
  return { item: epub.chapters.findIndex((c) => c.path === first.path), frac: 0, find: (flow) => first.id && flow.querySelector(`[data-id="${CSS.escape(first.id)}"]`) };
}

export default function ReaderPage() {
  const { id } = useParams();
  const go = useGo();
  const token = useAuthStore((s) => s.token);
  const book = useQuery(bookQuery(id));
  const full = book.data && !book.data.partial ? book.data : null;
  const file = useQuery({ ...fileQuery(id), enabled: !!full });
  const progress = useQuery({ ...progressQuery(full?.id), enabled: !!token && !!full, refetchOnMount: 'always' });
  const guest = useReading.getState().places[full?.id] ?? 0;
  const ready = full && file.data && (!token || (!progress.isPending && !progress.isRefetching) || progress.isError);
  // Fixed once the book is open: saving our own progress must not move the page.
  const [start, setStart] = useState(null);
  const first = useMemo(() => (ready && !start ? startOf(full, file.data, token ? progress.data?.percentComplete ?? 0 : guest) : null), [ready]); // eslint-disable-line react-hooks/exhaustive-deps
  useEffect(() => { if (first) setStart(first); }, [first]);
  useEffect(() => { if (full) document.title = `${full.title} | Usomi`; }, [full]);

  const error = book.error ?? file.error;
  if (error) {
    const gone = error.response?.status === 404;
    return (
      <main className="grid min-h-dvh place-items-center bg-white"><Empty art={gone ? 'explorer' : 'wifi'} title={gone ? 'There is no copy to read here' : 'The book didn’t open'}>
        {gone ? 'This one has no file a browser can open. ' : `${errorText(error, 'The library that holds it is not answering.')} `}
        <span className="mt-6 flex justify-center gap-3">{!gone && <button className="btn btn-primary" onClick={() => (book.error ? book : file).refetch()}>Try again</button>}<button className="btn btn-quiet" onClick={() => go(`/books/${id}`)}>Back to the book</button></span>
      </Empty></main>
    );
  }
  if (!start) {
    return (
      <main className="grid min-h-dvh place-items-center bg-white" role="status">
        <div className="flex flex-col items-center text-center"><span className="fetching"><img src="/art/notebook.webp" alt="" width="140" height="140" /></span>
          <p className="mt-6 text-lg font-bold">Getting your book</p><p className="mt-1 max-w-[34ch] text-ink-700">The first time someone opens a book it can take up to a minute.</p></div>
      </main>
    );
  }
  return <OpenBook key={full.id} book={full} epub={file.data} start={start} />;
}
