import { useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import toast from 'react-hot-toast';
import { PencilEdit02Icon, Upload04Icon, ViewIcon, ViewOffSlashIcon } from '@hugeicons/core-free-icons';
import api from '../../services/api';
import { Cover, Empty, Field, FormError, Icon, ListState, PageHeader, Pager, SearchBox, Sheet, Status, TopicSelect, useDebounced } from '../../components/ui';
import { TOPICS, errorText, plural } from '../../lib/format';

const sourceOf = (b) =>
  b.fileKey ? 'Uploaded' : b.gutenbergId ? 'Project Gutenberg' : b.archiveId ? 'Internet Archive' : b.fileUrl ? 'Web link' : 'No book file';

function FindOnline() {
  const qc = useQueryClient();
  const [text, setText] = useState('');
  const [source, setSource] = useState('gutenberg');
  const [added, setAdded] = useState([]);
  const q = useDebounced(text.trim(), 400);
  const found = useQuery({
    queryKey: ['discover-books', source, q],
    queryFn: () => api.get('/admin/books/discover', { params: { q, source }, timeout: 40_000 }).then((r) => r.data.books),
    enabled: q.length > 1,
  });
  const add = useMutation({
    mutationFn: (book) => api.post('/admin/books/import', book),
    onSuccess: (_, book) => {
      setAdded((ids) => [...ids, book.id]);
      qc.invalidateQueries({ queryKey: ['books'] });
      qc.invalidateQueries({ queryKey: ['stats'] });
    },
  });

  return (
    <div className="space-y-5">
      <Field label="Library">
        <select className="input" value={source} onChange={(e) => setSource(e.target.value)}>
          <option value="gutenberg">Project Gutenberg: 78,000 free classics</option>
          <option value="archive">Internet Archive: scans from public libraries</option>
        </select>
      </Field>
      <SearchBox label="Title or author" value={text} onChange={setText} />
      <FormError>{add.isError && errorText(add.error, 'That book was not added. Try again.')}</FormError>
      {q.length > 1 ? (
        <ListState query={found} count={found.data?.length} empty={<Empty art="zoom" title={`Nothing for “${q}”`}>Both libraries hold books that are free to share, so most recent books are not there. You can upload a file you have the rights to.</Empty>}>
          <ul className="divide-y divide-line">
            {found.data?.map((b) => (
              <li key={b.id} className="flex items-center gap-4 py-3">
                <Cover src={b.coverUrl} />
                <div className="min-w-0 flex-1">
                  <p className="line-clamp-2 font-semibold leading-snug">{b.title}</p>
                  <p className="truncate text-sm text-ink-500">{b.author}, {b.languages?.join(', ')}</p>
                </div>
                {b.alreadyImported || added.includes(b.id)
                  ? <Status on>On the shelf</Status>
                  : <button className="btn btn-quiet btn-sm" disabled={add.isPending} aria-label={`Add ${b.title}`} onClick={() => add.mutate(b)}>{add.isPending && add.variables.id === b.id ? 'Adding' : 'Add'}</button>}
              </li>
            ))}
          </ul>
        </ListState>
      ) : <Empty art="notebook" title="Search for a book to add">Each one comes with its cover, details and a file the app can open.</Empty>}
    </div>
  );
}

function FileInput({ label, hint, accept, file, onFile, required }) {
  return (
    <Field label={label} hint={hint}>
      <span className="relative flex min-h-16 items-center gap-3 rounded-2xl border border-dashed border-[#B3ADCB] px-4 py-3 focus-within:outline-2 focus-within:outline-violet-700 hover:bg-paper">
        <Icon icon={Upload04Icon} className="shrink-0 text-violet-700" />
        <span className="min-w-0 truncate">{file ? file.name : 'Choose a file or drop it here'}</span>
        <input type="file" accept={accept} required={required} className="absolute inset-0 cursor-pointer opacity-0" onChange={(e) => onFile(e.target.files[0] ?? null)} />
      </span>
    </Field>
  );
}

function UploadBook({ onDone }) {
  const qc = useQueryClient();
  const [form, setForm] = useState({ title: '', author: '', description: '', category: 'Fiction', languages: 'English', publishedYear: '' });
  const [bookFile, setBookFile] = useState(null);
  const [coverFile, setCoverFile] = useState(null);
  const set = (key) => (e) => setForm({ ...form, [key]: e.target.value });
  const upload = useMutation({
    mutationFn: () => {
      const data = new FormData();
      Object.entries({ ...form, bookFile, coverFile }).forEach(([k, v]) => v && data.append(k, v));
      return api.post('/admin/books', data, { timeout: 0 }); // a large book on a slow line takes minutes
    },
    onSuccess: () => { toast.success('Book added'); qc.invalidateQueries({ queryKey: ['books'] }); qc.invalidateQueries({ queryKey: ['stats'] }); onDone(); },
  });
  const wrongType = bookFile && !/\.epub$/i.test(bookFile.name);

  return (
    <form className="space-y-5" onSubmit={(e) => { e.preventDefault(); if (!wrongType) upload.mutate(); }}>
      <FileInput label="Book file" hint="EPUB, up to 100 MB. The app can't open PDFs." accept=".epub,application/epub+zip" file={bookFile} onFile={setBookFile} required />
      <Field label="Title"><input className="input" required value={form.title} onChange={set('title')} /></Field>
      <Field label="Author"><input className="input" required value={form.author} onChange={set('author')} /></Field>
      <div className="grid grid-cols-2 gap-4">
        <Field label="Topic"><TopicSelect value={form.category} onChange={set('category')} /></Field>
        <Field label="Year"><input className="input" type="number" min="1000" max="2100" value={form.publishedYear} onChange={set('publishedYear')} /></Field>
      </div>
      <Field label="Languages" hint="Separate several with commas."><input className="input" value={form.languages} onChange={set('languages')} /></Field>
      <Field label="Description"><textarea className="input" rows={3} value={form.description} onChange={set('description')} /></Field>
      <FileInput label="Cover image" hint="Optional." accept="image/*" file={coverFile} onFile={setCoverFile} />
      <FormError>{wrongType ? 'Choose an EPUB file. The app can’t open other kinds.' : upload.isError && errorText(upload.error, 'The book was not uploaded. Try again.')}</FormError>
      <button className="btn btn-primary w-full" disabled={upload.isPending || wrongType}>{upload.isPending ? 'Uploading' : 'Add book'}</button>
    </form>
  );
}

function AddBooks({ onClose }) {
  const [tab, setTab] = useState('find');
  return (
    <Sheet title="Add books" onClose={onClose}>
      <div className="mb-6 grid grid-cols-2 rounded-full bg-paper-2 p-1">
        {[['find', 'Find online'], ['upload', 'Upload a file']].map(([id, label]) => (
          <button key={id} type="button" aria-pressed={tab === id} onClick={() => setTab(id)}
            className={`h-10 rounded-full font-semibold transition-colors ${tab === id ? 'bg-white text-violet-900 shadow-[0_1px_3px_rgb(20_17_43/0.14)]' : 'text-ink-700'}`}>{label}</button>
        ))}
      </div>
      {tab === 'find' ? <FindOnline /> : <UploadBook onDone={onClose} />}
    </Sheet>
  );
}

function EditBook({ book, onClose }) {
  const qc = useQueryClient();
  const [form, setForm] = useState({ title: book.title, author: book.author, category: book.category ?? 'General', description: book.description ?? '' });
  const set = (key) => (e) => setForm({ ...form, [key]: e.target.value });
  const save = useMutation({
    mutationFn: () => api.patch(`/admin/books/${book.id}`, form),
    onSuccess: () => { toast.success('Changes saved'); qc.invalidateQueries({ queryKey: ['books'] }); onClose(); },
  });
  return (
    <Sheet title="Edit book" onClose={onClose}>
      <form className="space-y-5" onSubmit={(e) => { e.preventDefault(); save.mutate(); }}>
        <Field label="Title"><input className="input" required value={form.title} onChange={set('title')} /></Field>
        <Field label="Author"><input className="input" required value={form.author} onChange={set('author')} /></Field>
        <Field label="Topic"><TopicSelect value={form.category} onChange={set('category')} /></Field>
        <Field label="Description"><textarea className="input" rows={6} value={form.description} onChange={set('description')} /></Field>
        <FormError>{save.isError && errorText(save.error, 'Your changes were not saved. Try again.')}</FormError>
        <button className="btn btn-primary w-full" disabled={save.isPending}>{save.isPending ? 'Saving' : 'Save changes'}</button>
      </form>
    </Sheet>
  );
}

export default function AdminBooksPage() {
  const qc = useQueryClient();
  const [params, setParams] = useSearchParams();
  const [text, setText] = useState('');
  const [filters, setFilters] = useState({ category: '', source: '' });
  const [page, setPage] = useState(1);
  const [editing, setEditing] = useState(null);
  const q = useDebounced(text.trim());
  const books = useQuery({
    queryKey: ['books', { q, ...filters, page }],
    queryFn: () => api.get('/admin/books', { params: { q, ...filters, page } }).then((r) => r.data),
    placeholderData: keepPreviousData,
  });
  const toggle = useMutation({
    mutationFn: (id) => api.patch(`/admin/books/${id}/toggle`).then((r) => r.data.book),
    onSuccess: (book) => { toast.success(book.isActive ? 'Readers can see it again' : 'Hidden from readers'); qc.invalidateQueries({ queryKey: ['books'] }); qc.invalidateQueries({ queryKey: ['stats'] }); },
    onError: (e) => toast.error(errorText(e, 'That did not work. Try again.')),
  });
  const filter = (key) => (e) => { setFilters({ ...filters, [key]: e.target.value }); setPage(1); };
  const filtered = q || filters.category || filters.source;

  return (
    <>
      <PageHeader title="Books"><button className="btn btn-primary" onClick={() => setParams('add')}>Add books</button></PageHeader>
      <div className="mb-4 flex flex-wrap gap-3">
        <SearchBox label="Search title or author" value={text} onChange={(v) => { setText(v); setPage(1); }} />
        <select className="input !w-auto" aria-label="Topic" value={filters.category} onChange={filter('category')}>
          <option value="">All topics</option>{['General', ...TOPICS].map((t) => <option key={t}>{t}</option>)}
        </select>
        <select className="input !w-auto" aria-label="Where it came from" value={filters.source} onChange={filter('source')}>
          <option value="">All sources</option><option value="gutenberg">Project Gutenberg</option><option value="archive">Internet Archive</option>
        </select>
      </div>
      <section className="panel overflow-hidden" aria-label="Books">
        <ListState query={books} count={books.data?.books.length}
          empty={filtered ? <Empty art="zoom" title="No books match">Try fewer words or another topic.</Empty> : <Empty art="notebook" title="The shelf is empty">Add your first books to give readers something to open.</Empty>}>
          <table className={`data-table ${books.isPlaceholderData ? 'opacity-60' : ''}`}>
            <thead><tr><th>Book</th><th className="hidden md:table-cell">Topic</th><th className="hidden lg:table-cell">Source</th><th className="hidden sm:table-cell">Readers can see it</th><th><span className="sr-only">Actions</span></th></tr></thead>
            <tbody>
              {books.data?.books.map((b) => (
                <tr key={b.id}>
                  <td className="w-full max-w-0">
                    <div className="flex items-center gap-4">
                      <Cover src={b.coverUrl} />
                      <div className="min-w-0"><p className="truncate font-semibold">{b.title}</p><p className="truncate text-sm text-ink-500">{b.author}</p></div>
                    </div>
                  </td>
                  <td className="hidden whitespace-nowrap md:table-cell">{b.category}</td>
                  <td className="hidden whitespace-nowrap lg:table-cell">{sourceOf(b)}</td>
                  <td className="hidden sm:table-cell"><Status on={b.isActive}>{b.isActive ? 'Yes' : 'Hidden'}</Status></td>
                  <td className="whitespace-nowrap !pl-0">
                    <button className="icon-btn" title="Edit" aria-label={`Edit ${b.title}`} onClick={() => setEditing(b)}><Icon icon={PencilEdit02Icon} /></button>
                    <button className="icon-btn" title={b.isActive ? 'Hide from readers' : 'Show to readers'} aria-label={`${b.isActive ? 'Hide' : 'Show'} ${b.title}`} disabled={toggle.isPending} onClick={() => toggle.mutate(b.id)}>
                      <Icon icon={b.isActive ? ViewIcon : ViewOffSlashIcon} />
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
          <Pager page={page} pages={books.data?.pages} total={books.data?.total} noun="books" onPage={setPage} />
        </ListState>
      </section>
      <p className="mt-3 text-sm text-ink-500">{books.data && plural(books.data.total, 'book')}</p>
      {params.has('add') && <AddBooks onClose={() => setParams({}, { replace: true })} />}
      {editing && <EditBook book={editing} onClose={() => setEditing(null)} />}
    </>
  );
}
