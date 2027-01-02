import { useQuery } from '@tanstack/react-query';
import api from '../../services/api';
import { ListState, PageHeader, Status } from '../../components/ui';
import { number, plural } from '../../lib/format';

const SERVICES = [
  { key: 'assistant', name: 'Reading assistant and page translation', on: 'Answers questions about books and translates whole pages.', off: 'The assistant is off. Pages use a free translator that stops after 5,000 characters a day, about three pages for all readers together.', keys: ['GEMINI_API_KEY'] },
  { key: 'notifications', name: 'Notifications', on: 'Reminders, new books and your messages reach phones.', off: 'Nothing is sent to phones.', keys: ['FIREBASE_PROJECT_ID', 'FIREBASE_CLIENT_EMAIL', 'FIREBASE_PRIVATE_KEY'] },
  { key: 'email', name: 'Email', on: 'Readers can reset a forgotten password.', off: 'Readers who forget their password get no email.', keys: ['GMAIL_USER', 'GMAIL_APP_PASSWORD'] },
  { key: 'fileStorage', name: 'File storage', on: 'Uploaded books and covers are kept in cloud storage.', off: 'Uploads stay on the server itself, and some hosts erase them at every update.', keys: ['R2_ACCOUNT_ID', 'R2_ACCESS_KEY', 'R2_SECRET_KEY', 'R2_BUCKET_NAME', 'R2_PUBLIC_URL'] },
  { key: 'googleSignIn', name: 'Google sign-in', on: 'Readers can use their Google account.', off: 'Readers sign in with email only.', keys: ['GOOGLE_CLIENT_ID', 'GOOGLE_ANDROID_CLIENT_ID', 'GOOGLE_WEB_CLIENT_ID'] },
  { key: 'standardEbooks', name: 'Standard Ebooks, full list', on: 'Classics open in their carefully set editions.', off: 'Only their newest releases are included. The full list comes with a Standard Ebooks membership.', keys: ['STANDARD_EBOOKS_EMAIL'] },
  { key: 'podcastIndex', name: 'Trending podcasts', on: 'Shows rising on Podcast Index join Apple’s charts.', off: 'Podcasts come from Apple’s charts only.', keys: ['PODCASTINDEX_KEY', 'PODCASTINDEX_SECRET'] },
];

export default function AdminSettingsPage() {
  const status = useQuery({ queryKey: ['status'], queryFn: () => api.get('/admin/status').then((r) => r.data) });
  return (
    <>
      <PageHeader title="Settings" />
      <section className="panel max-w-3xl p-6">
        <h2 className="section-title">Connected services</h2>
        <p className="mt-1 max-w-[65ch] text-ink-700">What the server has keys for right now. Keys are added where the server is hosted, never here.</p>
        <ListState query={status} count={1}>
          <ul className="mt-4 divide-y divide-line">
            {SERVICES.map(({ key, name, on, off, keys }) => {
              const ready = status.data?.[key];
              return (
                <li key={key} className="flex items-start justify-between gap-6 py-5">
                  <div className="min-w-0">
                    <h3 className="font-semibold">{name}</h3>
                    <p className="text-ink-700">{ready ? on : off}</p>
                    {!ready && <p className="mt-2 break-words text-sm text-ink-500">To turn it on, set {keys.map((k, i) => <span key={k}>{i > 0 && ', '}<code className="text-ink-900">{k}</code></span>)}.</p>}
                  </div>
                  <Status on={ready}>{ready ? 'Key added' : 'Not set up'}</Status>
                </li>
              );
            })}
            <li className="flex items-start justify-between gap-6 py-5">
              <div>
                <h3 className="font-semibold">Free book catalogue</h3>
                <p className="text-ink-700">{status.data?.catalogBooks ? `${number(status.data.catalogBooks)} Project Gutenberg books, updated every Monday. ${plural(status.data.standardBooks ?? 0, 'edition')} from Standard Ebooks.` : 'Still downloading. Search finds only your own shelf until it is done.'}</p>
              </div>
              <Status on={status.data?.catalogBooks > 0}>{status.data?.catalogBooks ? 'Ready' : 'Loading'}</Status>
            </li>
          </ul>
        </ListState>
      </section>
    </>
  );
}
