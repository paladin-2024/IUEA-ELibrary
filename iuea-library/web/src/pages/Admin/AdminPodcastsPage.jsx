import { useState } from 'react';
import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import toast from 'react-hot-toast';
import { PencilEdit02Icon, RefreshIcon, ViewIcon, ViewOffSlashIcon } from '@hugeicons/core-free-icons';
import api from '../../services/api';
import { Cover, Empty, Field, FormError, Icon, ListState, PageHeader, Pager, SearchBox, Sheet, Status, TopicSelect, useDebounced } from '../../components/ui';
import { errorText, plural, shortDate } from '../../lib/format';

// Same topics the app shows for podcasts (PodcastService.GENRES).
const TOPICS = ['Books', 'History', 'Science', 'Technology', 'Business', 'Education', 'Philosophy', 'Health', 'Arts'];
const SLOW = { timeout: 60_000 }; // the server reads the show's own feed before it answers

const saveShow = ({ rssUrl, category }) => api.post('/admin/podcasts', { rssUrl, category }, SLOW);

function AddShow({ onClose }) {
  const qc = useQueryClient();
  const [text, setText] = useState('');
  const [category, setCategory] = useState('');
  const [added, setAdded] = useState([]);
  const typed = useDebounced(text.trim(), 400);
  const isFeed = /^https?:\/\//i.test(typed);
  const found = useQuery({
    queryKey: ['discover-podcasts', typed],
    queryFn: () => api.get('/admin/podcasts/discover', { params: { q: typed }, ...SLOW }).then((r) => r.data.podcasts),
    enabled: typed.length > 1 && !isFeed,
  });
  const add = useMutation({
    mutationFn: saveShow,
    onSuccess: (_, show) => { setAdded((urls) => [...urls, show.rssUrl]); qc.invalidateQueries({ queryKey: ['podcasts'] }); },
  });
  const AddButton = ({ show, name }) => added.includes(show.rssUrl)
    ? <Status on>Added</Status>
    : <button className="btn btn-quiet btn-sm" aria-label={`Add ${name}`} disabled={add.isPending} onClick={() => add.mutate(show)}>{add.isPending && add.variables.rssUrl === show.rssUrl ? 'Adding' : 'Add'}</button>;

  return (
    <Sheet title="Add a podcast" onClose={onClose}>
      <div className="space-y-5">
        <Field label="Topic">
          <select className="input" value={category} onChange={(e) => setCategory(e.target.value)}>
            <option value="">Use the show's own topic</option>{TOPICS.map((t) => <option key={t}>{t}</option>)}
          </select>
        </Field>
        <SearchBox label="Show name or RSS link" value={text} onChange={setText} />
        <FormError>{add.isError && errorText(add.error, 'That show was not added. Try again.')}</FormError>
        {isFeed ? (
          <div className="flex items-center justify-between gap-4"><span className="min-w-0 truncate">{typed}</span><AddButton show={{ rssUrl: typed, category: category || 'Education' }} name="this feed" /></div>
        ) : typed.length > 1 ? (
          <ListState query={found} count={found.data?.length} empty={<Empty art="zoom" title={`Nothing for “${typed}”`}>Check the spelling, or paste the show's RSS link.</Empty>}>
            <ul className="divide-y divide-line">
              {found.data?.map((p) => (
                <li key={p.id} className="flex items-center gap-4 py-3">
                  <Cover src={p.coverUrl} square />
                  <div className="min-w-0 flex-1"><p className="truncate font-semibold">{p.title}</p><p className="truncate text-sm text-ink-500">{p.author}, {p.category}</p></div>
                  <AddButton show={{ rssUrl: p.rssUrl, category: category || p.category }} name={p.title} />
                </li>
              ))}
            </ul>
          </ListState>
        ) : <Empty art="headphone" title="Search for a show">Results come from Apple Podcasts. New episodes then arrive by themselves.</Empty>}
      </div>
    </Sheet>
  );
}

function EditShow({ show, onClose }) {
  const qc = useQueryClient();
  const [category, setCategory] = useState(show.category ?? 'Books');
  const save = useMutation({
    mutationFn: () => api.patch(`/admin/podcasts/${show.id}`, { category }),
    onSuccess: () => { toast.success('Changes saved'); qc.invalidateQueries({ queryKey: ['podcasts'] }); onClose(); },
  });
  return (
    <Sheet title={show.title} onClose={onClose}>
      <form className="space-y-5" onSubmit={(e) => { e.preventDefault(); save.mutate(); }}>
        <Field label="Topic" hint="The title, artwork and description follow the show's own feed."><TopicSelect value={category} topics={TOPICS} onChange={(e) => setCategory(e.target.value)} /></Field>
        <FormError>{save.isError && errorText(save.error, 'Your changes were not saved. Try again.')}</FormError>
        <button className="btn btn-primary w-full" disabled={save.isPending}>{save.isPending ? 'Saving' : 'Save changes'}</button>
      </form>
    </Sheet>
  );
}

export default function AdminPodcastsPage() {
  const qc = useQueryClient();
  const [text, setText] = useState('');
  const [page, setPage] = useState(1);
  const [adding, setAdding] = useState(false);
  const [editing, setEditing] = useState(null);
  const q = useDebounced(text.trim());
  const shows = useQuery({
    queryKey: ['podcasts', { q, page }],
    queryFn: () => api.get('/admin/podcasts', { params: { q, page } }).then((r) => r.data),
    placeholderData: keepPreviousData,
  });
  const refresh = () => qc.invalidateQueries({ queryKey: ['podcasts'] });
  const sync = useMutation({
    mutationFn: () => api.post('/admin/sync-podcasts', null, { timeout: 120_000 }),
    onSuccess: () => { toast.success('Checked every show'); refresh(); },
    onError: (e) => toast.error(errorText(e, 'The check did not finish. Try again.')),
  });
  const toggle = useMutation({
    // Saving a feed again is how the server brings a hidden show back.
    mutationFn: (p) => (p.isActive ? api.delete(`/admin/podcasts/${p.id}`) : saveShow(p)),
    onSuccess: (_, p) => { toast.success(p.isActive ? 'Hidden from readers' : 'Readers can see it again'); refresh(); },
    onError: (e) => toast.error(errorText(e, 'That did not work. Try again.')),
  });

  return (
    <>
      <PageHeader title="Podcasts">
        <button className="btn btn-quiet" disabled={sync.isPending} onClick={() => sync.mutate()}><Icon icon={RefreshIcon} /> {sync.isPending ? 'Checking' : 'Check for new episodes'}</button>
        <button className="btn btn-primary" onClick={() => setAdding(true)}>Add a podcast</button>
      </PageHeader>
      <p className="mb-5 max-w-[65ch] text-ink-700">These shows come first in the app. Below them, readers also see what is popular on Apple Podcasts for each topic.</p>
      <div className="mb-4 flex"><SearchBox label="Search shows" value={text} onChange={(v) => { setText(v); setPage(1); }} /></div>
      <section className="panel overflow-hidden" aria-label="Podcasts">
        <ListState query={shows} count={shows.data?.podcasts.length} empty={q ? <Empty art="zoom" title="No shows match" /> : <Empty art="headphone" title="No shows picked yet">Readers still see popular shows. Add the ones you want to put first.</Empty>}>
          <table className={`data-table ${shows.isPlaceholderData ? 'opacity-60' : ''}`}>
            <thead><tr><th>Show</th><th className="hidden md:table-cell">Topic</th><th className="hidden lg:table-cell">Last checked</th><th className="hidden sm:table-cell">Readers can see it</th><th><span className="sr-only">Actions</span></th></tr></thead>
            <tbody>
              {shows.data?.podcasts.map((p) => (
                <tr key={p.id}>
                  <td className="w-full max-w-0">
                    <div className="flex items-center gap-4">
                      <Cover src={p.coverUrl} square />
                      <div className="min-w-0"><p className="truncate font-semibold">{p.title}</p><p className="truncate text-sm text-ink-500">{plural(p.episodes?.length ?? 0, 'episode')}</p></div>
                    </div>
                  </td>
                  <td className="hidden whitespace-nowrap md:table-cell">{p.category}</td>
                  <td className="hidden whitespace-nowrap lg:table-cell">{shortDate(p.lastFetched)}</td>
                  <td className="hidden sm:table-cell"><Status on={p.isActive}>{p.isActive ? 'Yes' : 'Hidden'}</Status></td>
                  <td className="whitespace-nowrap !pl-0">
                    <button className="icon-btn" title="Edit" aria-label={`Edit ${p.title}`} onClick={() => setEditing(p)}><Icon icon={PencilEdit02Icon} /></button>
                    <button className="icon-btn" title={p.isActive ? 'Hide from readers' : 'Show to readers'} aria-label={`${p.isActive ? 'Hide' : 'Show'} ${p.title}`} disabled={toggle.isPending} onClick={() => toggle.mutate(p)}>
                      <Icon icon={p.isActive ? ViewIcon : ViewOffSlashIcon} />
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
          <Pager page={page} pages={shows.data?.pages} total={shows.data?.total} noun="shows" onPage={setPage} />
        </ListState>
      </section>
      {adding && <AddShow onClose={() => setAdding(false)} />}
      {editing && <EditShow show={editing} onClose={() => setEditing(null)} />}
    </>
  );
}
