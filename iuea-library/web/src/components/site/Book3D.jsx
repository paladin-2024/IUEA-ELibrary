import { useState } from 'react';
import { coverOf, secure, spineOf, topicLook } from '../../lib/shelf';

/** The title on its topic's colour, with the cover fading in over it. A slow line never shows an empty box. */
export function CoverArt({ book, eager }) {
  const [state, setState] = useState('loading');
  const { color, ink, art } = topicLook(book.category);
  const src = coverOf(book);
  return (
    <span className="relative block size-full overflow-hidden" style={{ background: color, color: ink }}>
      {state !== 'ready' && (
        <span className="absolute inset-0 flex flex-col justify-between p-[11%] pl-[14%]">
          <span className="line-clamp-5 font-display font-bold leading-tight [font-size:8.6cqw] [overflow-wrap:anywhere]">{book.title}</span>
          <img src={`/art/${art}.webp`} alt="" className="w-[52%] self-end" draggable="false" />
        </span>
      )}
      {src && state !== 'broken' && <img src={src} alt="" loading={eager ? 'eager' : 'lazy'} draggable="false" onLoad={() => setState('ready')} onError={() => setState('broken')} className={`absolute inset-0 size-full object-cover transition-opacity duration-300 ${state === 'ready' ? '' : 'opacity-0'}`} />}
    </span>
  );
}

/** Square artwork for a show, with a microphone until it arrives. */
export function ShowArt({ show, className = '' }) {
  return (
    <span className={`relative block aspect-square shrink-0 overflow-hidden bg-violet-100 ${className}`}>
      <img src="/art/mic.webp" alt="" className="absolute inset-[22%] w-[56%]" />
      {show.coverUrl && <img src={secure(show.coverUrl)} alt="" loading="lazy" className="absolute inset-0 size-full object-cover" onError={(e) => { e.currentTarget.hidden = true; }} />}
    </span>
  );
}

/** A book with a spine, pages and a cover that swings open. Its size comes from --w. */
export default function Book3D({ book, index = 0, eager, children }) {
  const [spine, ink] = spineOf(index);
  return (
    <span className="book3d" aria-hidden="true">
      <span className="book-back" style={{ background: spine }} />
      <span className="book-edge" />
      <span className="book-spine" style={{ background: spine, color: ink }}><span>{book.title}</span></span>
      <span className="book-leaf">{children}</span>
      <span className="book-cover"><span className="book-front"><CoverArt book={book} eager={eager} /></span><span className="book-inside" style={{ background: spine }}><span><b>{book.title}</b>{book.author}</span></span></span>
    </span>
  );
}
