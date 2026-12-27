import api from '../../services/api';
import { openEpub } from '../../lib/epub';

export const bookQuery = (id) => ({
  queryKey: ['book', id],
  queryFn: () => api.get(`/books/${id}`, { timeout: 30_000 }).then((r) => r.data.book),
  // A card hands over what it already shows; the full record always follows.
  staleTime: (q) => (q.state.data?.partial ? 0 : 5 * 60_000),
  retry: (n, e) => n < 1 && e.response?.status !== 404,
});

/** The first reader of a book waits while the server fetches it from the library that holds it. */
export const fileQuery = (id) => ({
  queryKey: ['epub', id],
  queryFn: () => api.get(`/books/${id}/file`, { responseType: 'arraybuffer', timeout: 90_000 }).then((r) => openEpub(r.data)),
  staleTime: Infinity,
  gcTime: 10 * 60_000,
  retry: 1,
});

export const progressQuery = (id) => ({
  queryKey: ['progress', id],
  queryFn: () => api.get(`/progress/${id}`).then((r) => r.data.progress ?? {}),
  staleTime: 0,
});
