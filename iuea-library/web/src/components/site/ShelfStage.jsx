import { useCallback, useEffect, useLayoutEffect, useRef, useState } from 'react';
import { ArrowLeft02Icon, ArrowRight02Icon } from '@hugeicons/core-free-icons';
import { offsetFrom } from '../../lib/shelf';
import { Art, Icon } from '../ui';
import Book3D from './Book3D';
import { GoLink } from './go';

const still = () => window.matchMedia('(prefers-reduced-motion: reduce)').matches;

/** A round shelf of real books. The one in front opens at its first line. */
export default function ShelfStage({ books }) {
  const stage = useRef(null), items = useRef([]), at = useRef(still() ? 0 : -5), frame = useRef(0), drag = useRef(null);
  const [open, setOpen] = useState(-1);
  const count = books.length;
  const front = ((Math.round(open < 0 ? at.current : open) % count) + count) % count;
  const book = books[open < 0 ? 0 : front];

  // Written straight to the elements: a spin moves every book on every frame.
  const place = useCallback(() => {
    const width = stage.current.clientWidth, w = parseFloat(getComputedStyle(stage.current).getPropertyValue('--w-px')) || 200;
    const step = w * 0.52, reach = width / 2 / step + 1;
    items.current.forEach((el, i) => {
      if (!el) return;
      const o = offsetFrom(i, at.current, count), away = Math.min(1, Math.abs(o));
      const x = o * step + Math.sign(o) * away * w * 0.78;
      el.style.transform = `translateX(${x}px) translateZ(${(1 - away) * w * 0.35}px) rotateY(${away * 58}deg)`;
      el.style.opacity = Math.max(0, Math.min(1, reach - Math.abs(o), count / 2 - Math.abs(o)));
      el.style.zIndex = 100 - Math.round(Math.abs(o) * 2);
    });
  }, [count]);

  const glide = useCallback((target, ms) => {
    cancelAnimationFrame(frame.current);
    const from = at.current, start = performance.now(), length = still() ? 1 : ms;
    if (from !== target) setOpen(-1);
    const tick = (now) => {
      const t = Math.min(1, (now - start) / length);
      at.current = from + (target - from) * (1 - (1 - t) ** 4);
      place();
      if (t < 1) frame.current = requestAnimationFrame(tick);
      else { at.current = ((target % count) + count) % count; place(); setOpen(at.current); }
    };
    frame.current = requestAnimationFrame(tick);
  }, [count, place]);

  useLayoutEffect(() => {
    place();
    const size = new ResizeObserver(place);
    size.observe(stage.current);
    return () => size.disconnect();
  }, [place]);
  useEffect(() => {
    glide(0, 1500);
    return () => cancelAnimationFrame(frame.current);
  }, [glide]);

  const go = (by) => glide(Math.round(at.current) + by, 650);
  const surprise = () => glide(Math.round(at.current) + count * 2 + 2 + Math.floor(Math.random() * (count - 3)), 2600);

  const onPointerDown = (e) => { if (e.button === 0) drag.current = { x: e.clientX, from: at.current, moved: false }; };
  const onPointerMove = (e) => {
    const d = drag.current;
    if (!d) return;
    const dx = e.clientX - d.x;
    if (!d.moved && Math.abs(dx) < 8) return;
    if (!d.moved) { d.moved = true; cancelAnimationFrame(frame.current); stage.current.setPointerCapture(e.pointerId); setOpen(-1); }
    at.current = d.from - dx / 110;
    place();
  };
  const onPointerUp = () => {
    const d = drag.current;
    drag.current = null;
    if (d?.moved) glide(Math.round(at.current), 450);
  };

  return (
    <section aria-label="Books and their first lines" className="stage bg-violet-700 text-white"
      onKeyDown={(e) => { if (e.key === 'ArrowRight') go(1); if (e.key === 'ArrowLeft') go(-1); }}>
      <span className="stage-sun bg-violet-500" aria-hidden="true" />
      <div className="relative z-10 flex flex-wrap items-start justify-between gap-6 px-6 pt-8 sm:px-12 sm:pt-12">
        <h1 className="hero-title max-w-[11em]">Judge a book by its first line</h1>
        <button type="button" className="group flex items-center gap-3 rounded-full bg-white/12 py-2 pl-2 pr-6 font-semibold transition-colors hover:bg-white/20" onClick={surprise}>
          <span className="transition-transform duration-500 ease-out group-hover:-rotate-12"><Art name="rocket" size={48} /></span> Surprise me
        </button>
      </div>

      <div ref={stage} className="shelf3d" onPointerDown={onPointerDown} onPointerMove={onPointerMove} onPointerUp={onPointerUp} onPointerCancel={onPointerUp}>
        {books.map((b, i) => (
          <div key={b.id} ref={(el) => { items.current[i] = el; }} className="shelf3d-item" data-open={open === i || undefined}
            onClick={() => open !== i && glide(Math.round(at.current + offsetFrom(i, at.current, count)), 800)}>
            <Book3D book={b} index={i} eager>
              <span className="book-line">{b.line}</span>
            </Book3D>
          </div>
        ))}
      </div>

      <div className="relative z-10 flex items-center justify-center gap-3 px-4 pb-8 sm:gap-8 sm:pb-10">
        <button type="button" className="stage-arrow" aria-label="Previous book" onClick={() => go(-1)}><Icon icon={ArrowLeft02Icon} size={24} /></button>
        <div aria-live="polite" className={`flex min-h-[132px] w-[min(420px,64vw)] flex-col items-center text-center transition-opacity duration-300 ${open < 0 ? 'opacity-0' : ''}`}>
          <p className="line-clamp-1 text-lg font-bold">{book.title}</p>
          <p className="mb-4 text-[#E4DEFF]">{book.author}</p>
          {open >= 0 && <span className="sr-only">First line: {book.line}</span>}
          <GoLink to={`/read/${book.id}`} className="btn btn-gold !h-12 !px-8" tabIndex={open < 0 ? -1 : 0}>{book.percent ? 'Keep reading' : 'Read on'}</GoLink>
        </div>
        <button type="button" className="stage-arrow" aria-label="Next book" onClick={() => go(1)}><Icon icon={ArrowRight02Icon} size={24} /></button>
      </div>
    </section>
  );
}
