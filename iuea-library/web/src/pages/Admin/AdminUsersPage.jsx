import { useState } from 'react';
import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import toast from 'react-hot-toast';
import { ArrowRight01Icon } from '@hugeicons/core-free-icons';
import api from '../../services/api';
import useAuthStore from '../../store/authStore';
import { Avatar, Cover, Empty, Field, FormError, Icon, ListState, PageHeader, Pager, SearchBox, Sheet, Status, useDebounced } from '../../components/ui';
import { errorText, plural, shortDate } from '../../lib/format';

// The server still calls readers "student".
const ROLES = { student: 'Reader', staff: 'Staff', admin: 'Admin' };

function ReaderSheet({ id, onClose }) {
  const qc = useQueryClient();
  const me = useAuthStore((s) => s.user);
  const [confirming, setConfirming] = useState(false);
  const reader = useQuery({ queryKey: ['user', id], queryFn: () => api.get(`/admin/users/${id}`).then((r) => r.data) });
  const change = useMutation({
    mutationFn: ({ path, body }) => api.patch(`/admin/users/${id}/${path}`, body),
    onSuccess: () => { setConfirming(false); toast.success('Changes saved'); qc.invalidateQueries({ queryKey: ['user', id] }); qc.invalidateQueries({ queryKey: ['users'] }); },
  });
  const { user, progress = [] } = reader.data ?? {};

  return (
    <Sheet title="Reader" onClose={onClose}>
      <ListState query={reader} count={1}>
        {user && (
          <div className="space-y-8">
            <div className="flex items-center gap-4">
              <Avatar name={user.name} />
              <div className="min-w-0 flex-1"><p className="truncate text-lg font-bold">{user.name}</p><p className="truncate text-ink-700">{user.email}</p><p className="text-sm text-ink-500">Joined {shortDate(user.createdAt)}</p></div>
              <Status on={user.isActive}>{user.isActive ? 'Active' : 'Suspended'}</Status>
            </div>

            <section>
              <h3 className="section-title mb-2">Reading</h3>
              {progress.length ? (
                <ul className="divide-y divide-line">
                  {progress.map((p) => (
                    <li key={p.id} className="flex items-center gap-4 py-3">
                      <Cover src={p.book?.coverUrl} />
                      <div className="min-w-0 flex-1"><p className="truncate font-semibold">{p.book?.title ?? 'A book that was removed'}</p><p className="truncate text-sm text-ink-500">{p.book?.author}</p></div>
                      <span className="shrink-0 text-sm text-ink-700">{p.isCompleted ? 'Finished' : `${Math.round(p.percentComplete ?? 0)}%`}</span>
                    </li>
                  ))}
                </ul>
              ) : <p className="text-ink-700">Hasn't opened a book yet.</p>}
            </section>

            {user.id === me.id ? <p className="rounded-xl bg-paper-2 px-4 py-3 text-ink-700">This is your own account, so its access can't be changed here.</p> : (
              <section className="space-y-5">
                <h3 className="section-title">Access</h3>
                <Field label="Role" hint="Admins can use this site and change everything in it.">
                  <select className="input" value={user.role} disabled={change.isPending} onChange={(e) => change.mutate({ path: 'role', body: { role: e.target.value } })}>
                    {Object.entries(ROLES).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
                  </select>
                </Field>
                <FormError>{change.isError && errorText(change.error, 'That was not saved. Try again.')}</FormError>
                {!user.isActive ? <button className="btn btn-quiet w-full" disabled={change.isPending} onClick={() => change.mutate({ path: 'suspend' })}>Let them back in</button>
                  : confirming ? (
                    <div className="space-y-3 rounded-2xl bg-paper-2 p-4">
                      <p>{user.name} won't be able to sign in until you let them back. Their books and progress are kept.</p>
                      <div className="flex gap-3"><button className="btn btn-danger" disabled={change.isPending} onClick={() => change.mutate({ path: 'suspend' })}>Suspend</button><button className="btn btn-quiet" onClick={() => setConfirming(false)}>Cancel</button></div>
                    </div>
                  ) : <button className="btn btn-danger w-full" onClick={() => setConfirming(true)}>Suspend this account</button>}
              </section>
            )}
          </div>
        )}
      </ListState>
    </Sheet>
  );
}

export default function AdminUsersPage() {
  const [text, setText] = useState('');
  const [page, setPage] = useState(1);
  const [open, setOpen] = useState(null);
  const q = useDebounced(text.trim());
  const users = useQuery({
    queryKey: ['users', { q, page }],
    queryFn: () => api.get('/admin/users', { params: { q, page } }).then((r) => r.data),
    placeholderData: keepPreviousData,
  });
  return (
    <>
      <PageHeader title="Readers" />
      <div className="mb-4 flex"><SearchBox label="Search name or email" value={text} onChange={(v) => { setText(v); setPage(1); }} /></div>
      <section className="panel overflow-hidden" aria-label="Readers">
        <ListState query={users} count={users.data?.users.length} empty={<Empty art="zoom" title="Nobody matches">Try part of the name or the email address.</Empty>}>
          <table className={`data-table ${users.isPlaceholderData ? 'opacity-60' : ''}`}>
            <thead><tr><th>Name</th><th className="hidden md:table-cell">Role</th><th className="hidden lg:table-cell">Joined</th><th className="hidden sm:table-cell">Account</th><th><span className="sr-only">Open</span></th></tr></thead>
            <tbody>
              {users.data?.users.map((u) => (
                <tr key={u.id} className="relative">
                  <td className="w-full max-w-0">
                    <div className="flex items-center gap-4">
                      <Avatar name={u.name} />
                      <div className="min-w-0">
                        <button className="block max-w-full truncate text-left font-semibold after:absolute after:inset-0" onClick={() => setOpen(u.id)}>{u.name}</button>
                        <p className="truncate text-sm text-ink-500">{u.email}</p>
                      </div>
                    </div>
                  </td>
                  <td className="hidden whitespace-nowrap md:table-cell">{ROLES[u.role] ?? u.role}</td>
                  <td className="hidden whitespace-nowrap lg:table-cell">{shortDate(u.createdAt)}</td>
                  <td className="hidden sm:table-cell"><Status on={u.isActive}>{u.isActive ? 'Active' : 'Suspended'}</Status></td>
                  <td className="text-ink-500"><Icon icon={ArrowRight01Icon} /></td>
                </tr>
              ))}
            </tbody>
          </table>
          <Pager page={page} pages={users.data?.pages} total={users.data?.total} noun="readers" onPage={setPage} />
        </ListState>
      </section>
      <p className="mt-3 text-sm text-ink-500">{users.data && plural(users.data.total, 'account')}</p>
      {open && <ReaderSheet id={open} onClose={() => setOpen(null)} />}
    </>
  );
}
