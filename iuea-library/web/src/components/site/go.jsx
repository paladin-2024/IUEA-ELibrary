import { flushSync } from 'react-dom';
import { Link, useNavigate } from 'react-router-dom';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import toast from 'react-hot-toast';
import api from '../../services/api';
import { errorText } from '../../lib/format';

const motion = () => document.startViewTransition && !window.matchMedia('(prefers-reduced-motion: reduce)').matches;

/** Changes page as one movement. A cover passed in travels to its place on the next page. */
export function useGo() {
  const navigate = useNavigate();
  return (to, cover, options) => {
    if (!motion()) return navigate(to, options);
    if (cover) cover.style.viewTransitionName = 'cover';
    return document.startViewTransition(() => {
      if (cover) cover.style.viewTransitionName = '';
      flushSync(() => navigate(to, options));
    });
  };
}

export const plainClick = (e) => e.button === 0 && !e.metaKey && !e.ctrlKey && !e.shiftKey && !e.altKey;

export function GoLink({ to, state, onClick, ...props }) {
  const go = useGo();
  return <Link to={to} state={state} onClick={(e) => { onClick?.(e); if (!plainClick(e) || e.defaultPrevented) return; e.preventDefault(); go(to, null, { state }); }} {...props} />;
}

/** Opens a book's page. One found in the Archive joins the shelf first, because that gives it a page. */
export function useOpenBook() {
  const go = useGo();
  const qc = useQueryClient();
  const add = useMutation({
    mutationFn: ({ book }) => api.post('/books/resolve', book, { timeout: 30_000 }).then((r) => r.data.book),
    onError: (e) => toast.error(errorText(e, 'That book did not open. Try again.')),
  });
  const show = (book, cover) => { qc.setQueryData(['book', book.id], (old) => old ?? { ...book, partial: true }); go(`/books/${book.id}`, cover); };
  return {
    opening: add.isPending ? add.variables.book.id : null,
    open: (book, cover) => (book.isExternal && !book.gutenbergId ? add.mutate({ book }, { onSuccess: (saved) => show(saved, cover) }) : show(book, cover)),
  };
}
