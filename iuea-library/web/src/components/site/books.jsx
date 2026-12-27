import { CoverArt } from './Book3D';
import { plainClick, useOpenBook } from './go';

/** The bookmark from the logo, showing how far someone got. */
const Ribbon = ({ percent }) => <span className="absolute -top-1 right-[10%] z-10 grid h-[30%] w-[22%] place-items-center bg-orange-500 pb-[8%] font-bold text-ink-900 [clip-path:polygon(0_0,100%_0,100%_100%,50%_78%,0_100%)] [font-size:11cqw]">{Math.round(percent)}</span>;

/** A cover that lifts open a little under the pointer, and flies to the book's page when picked. */
export function BookCard({ book, className = '', bare }) {
  const { open, opening } = useOpenBook();
  const percent = book.percent ?? book.progress?.percentComplete ?? 0;
  return (
    <a href={`/books/${book.id}`} className={`book-card group ${className}`} aria-busy={opening === book.id || undefined}
      onClick={(e) => { if (!plainClick(e)) return; e.preventDefault(); open(book, e.currentTarget.querySelector('.cover')); }}>
      <span className="cover">
        <span className="cover-under" aria-hidden="true" />
        <span className="cover-lid"><CoverArt book={book} /></span>
        {percent > 0 && <Ribbon percent={percent} />}
      </span>
      {bare ? <span className="sr-only">{book.title} by {book.author}</span> : (
        <span className="mt-3 block">
          <span className="line-clamp-2 font-semibold leading-snug">{book.title}</span>
          <span className="line-clamp-1 text-sm text-ink-500">{book.author}</span>
        </span>
      )}
      {percent > 0 && <span className="sr-only">{Math.round(percent)} percent read</span>}
    </a>
  );
}

export const BookGrid = ({ books }) => (
  <ul className="grid grid-cols-[repeat(auto-fill,minmax(128px,1fr))] gap-x-5 gap-y-9 sm:grid-cols-[repeat(auto-fill,minmax(168px,1fr))] sm:gap-x-8 sm:gap-y-12">
    {books.map((b) => <li key={b.id}><BookCard book={b} /></li>)}
  </ul>
);

/** Books standing on a coloured ledge, like the shelves in the app. */
export const Ledge = ({ books, color = '#EDE8FF' }) => (
  <div className="ledge" style={{ '--ledge': color }}>
    <ul className="flex gap-6 overflow-x-auto px-4 pb-4 pt-6 sm:gap-8 sm:px-8">
      {books.map((b) => <li key={b.id} className="w-[132px] shrink-0 sm:w-[156px]"><BookCard book={b} /></li>)}
    </ul>
  </div>
);
