import { useEffect, useRef, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import toast from 'react-hot-toast';
import { Bookmark02Icon, BookmarkCheck02Icon } from '@hugeicons/core-free-icons';
import api from '../../services/api';
import useAuthStore from '../../store/authStore';
import useReading from '../../store/reading';
import { errorText, number } from '../../lib/format';
import { firstLineOf, topicLook } from '../../lib/shelf';
import { Empty, Icon } from '../../components/ui';
import Book3D from '../../components/site/Book3D';
import { Ledge } from '../../components/site/books';
import { GoLink, useGo } from '../../components/site/go';
import { bookQuery, fileQuery, progressQuery } from './queries';
import { Section } from './HomePage';

export default function BookPage() {
  const { id } = useParams();
  const go = useGo(), navigate = useNavigate(), qc = useQueryClient();
  const token = useAuthStore((s) => s.token);
  const guestPlace = useReading((s) => s.places[id]);
  const [opening, setOpening] = useState(false);
  const tilt = useRef(null);

  const query = useQuery(bookQuery(id));
  const book = query.data;
  const similar = useQuery({ queryKey: ['similar', book?.id], queryFn: () => api.get(`/books/${book.id}/similar`).then((r) => r.data.books), enabled: !!book && !book.partial });
  const progress = useQuery({ ...progressQuery(book?.id), enabled: !!token && !!book && !book.partial });
  const saved = !!progress.data?.isSaved;
  const save = useMutation({
    mutationFn: () => (saved ? api.delete(`/library/save/${book.id}`) : api.post(`/library/save/${book.id}`)),
    onSuccess: () => { toast.success(saved ? 'Taken off your shelf' : 'Saved for later'); qc.invalidateQueries({ queryKey: ['progress'] }); },
    onError: (e) => toast.error(errorText(e, 'That did not work. Try again.')),
  });
  useEffect(() => { if (book) document.title = `${book.title} | Usomi`; }, [book]);

  if (query.isError) {
    return <div className="pt-16"><Empty art="explorer" title={query.error.response?.status === 404 ? 'This book isn’t here' : 'This book didn’t load'}>
      {query.error.response?.status === 404 ? <GoLink to="/explore" className="font-semibold text-violet-700 underline underline-offset-4">Find another one</GoLink>
        : <button className="font-semibold text-violet-700 underline underline-offset-4" onClick={() => query.refetch()}>Try again</button>}</Empty></div>;
  }
  if (!book) return <div className="stage min-h-[620px] bg-paper-2" aria-busy="true" />;

  const { color, ink } = topicLook(book.category);
  const percent = token ? progress.data?.percentComplete ?? 0 : guestPlace ?? 0;
  const readable = book.partial || book.fileFormat === 'epub';
  const warm = () => qc.prefetchQuery(fileQuery(id));
  const read = () => {
    warm();
    setOpening(true);
    setTimeout(() => go(`/read/${id}`), window.matchMedia('(prefers-reduced-motion: reduce)').matches ? 0 : 760);
  };
  const lean = (e) => {
    const r = e.currentTarget.getBoundingClientRect();
    tilt.current.style.setProperty('--rx', `${-10 * ((e.clientY - r.top) / r.height - 0.5)}deg`);
    tilt.current.style.setProperty('--ry', `${24 + 26 * ((e.clientX - r.left) / r.width - 0.5)}deg`);
  };

  return (
    <>
      <section className="stage" style={{ background: color, color: ink }} onPointerMove={lean}>
        <span className="book-halo" aria-hidden="true" />
        <div className="relative grid items-center gap-10 px-6 py-12 sm:px-12 md:grid-cols-[minmax(280px,1fr)_1.35fr] lg:min-h-[620px]">
          <div ref={tilt} className="book-pose" data-open={opening || undefined}>
            <span className="cover-target"><Book3D key={book.id} book={book} index={4} eager><span className="book-line">{firstLineOf(book)}</span></Book3D></span>
          </div>
          <div className="max-w-[640px]">
            <h1 className={`font-display font-bold leading-[1.08] tracking-tight ${book.title.length > 60 ? 'text-2xl sm:text-3xl' : book.title.length > 28 ? 'text-3xl sm:text-4xl' : 'text-4xl sm:text-6xl'}`}>{book.title}</h1>
            <p className="mt-4 text-xl font-medium">{book.author}</p>
            <p className="mt-1 opacity-90">{[book.languages?.join(', '), book.publishedYear, book.ratingCount > 0 && `${book.rating.toFixed(1)} out of 5 from ${number(book.ratingCount)} ${book.ratingCount === 1 ? 'reader' : 'readers'}`].filter(Boolean).join(', ')}</p>
            <div className="mt-8 flex flex-wrap gap-3">
              {readable
                ? <button className="btn !h-14 bg-ink-900 !px-9 !text-lg text-white hover:bg-ink-700" disabled={opening} onPointerEnter={warm} onFocus={warm} onClick={read}>{percent > 0 && percent < 100 ? `Keep reading, ${Math.round(percent)}%` : percent >= 100 ? 'Read it again' : 'Start reading'}</button>
                : <p className="max-w-[40ch] font-semibold">There is no copy of this book to read on Usomi yet.</p>}
              <button className="btn !h-14 bg-white !px-7 !text-lg text-ink-900 hover:bg-paper-2" aria-pressed={saved} disabled={save.isPending} onClick={() => (token ? save.mutate() : navigate('/login', { state: { from: `/books/${id}` } }))}>
                <Icon icon={saved ? BookmarkCheck02Icon : Bookmark02Icon} /> {saved ? 'Saved' : 'Save for later'}
              </button>
            </div>
          </div>
        </div>
      </section>
      {book.description && <Section title="About this book"><p className="max-w-[68ch] whitespace-pre-line text-lg leading-relaxed text-ink-700">{book.description}</p></Section>}
      {similar.data?.length > 0 && <Section title="Read this next"><Ledge books={similar.data} color="#FFF1D1" /></Section>}
    </>
  );
}
