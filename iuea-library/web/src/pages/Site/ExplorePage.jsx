import { useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { useInfiniteQuery, useQuery } from '@tanstack/react-query';
import { Search01Icon } from '@hugeicons/core-free-icons';
import api from '../../services/api';
import { topicLook } from '../../lib/shelf';
import { Empty, Icon, ListState, useDebounced } from '../../components/ui';
import { BookGrid } from '../../components/site/books';
import { GoLink } from '../../components/site/go';
import { TopicTiles } from './HomePage';

const IDEAS = ['Sherlock Holmes', 'Love stories', 'African history', 'Einstein', 'Ghost stories', 'Plato'];

function Topic({ topic }) {
  const { color, ink, art } = topicLook(topic);
  const books = useInfiniteQuery({
    queryKey: ['topic', topic],
    queryFn: ({ pageParam }) => api.get('/books', { params: { category: topic, page: pageParam, limit: 40 } }).then((r) => r.data),
    initialPageParam: 1,
    getNextPageParam: (last) => (last.page < last.pages ? last.page + 1 : undefined),
  });
  const all = books.data?.pages.flatMap((p) => p.books) ?? [];
  return (
    <>
      <div className="stage flex min-h-[260px] items-end justify-between overflow-hidden px-6 pt-10 sm:min-h-[320px] sm:px-12" style={{ background: color, color: ink }}>
        <h1 className="hero-title pb-10 sm:pb-14">{topic}</h1>
        <img src={`/art/${art}.webp`} alt="" width="320" height="320" className="-mb-8 w-40 shrink-0 sm:w-72 lg:w-80" />
      </div>
      <div className="mx-auto mt-12 max-w-[1520px] px-4 sm:px-8">
        <ListState query={books} count={all.length} empty={<Empty art={art} title={`No ${topic.toLowerCase()} books yet`}><GoLink to="/explore" className="font-semibold text-violet-700 underline underline-offset-4">Search for one instead</GoLink></Empty>}>
          <BookGrid books={all} />
          {books.hasNextPage && <div className="mt-12 text-center"><button className="btn btn-quiet" disabled={books.isFetchingNextPage} onClick={() => books.fetchNextPage()}>{books.isFetchingNextPage ? 'Loading' : 'Show more'}</button></div>}
        </ListState>
      </div>
    </>
  );
}

export default function ExplorePage() {
  const [params, setParams] = useSearchParams();
  const topic = params.get('topic');
  const [text, setText] = useState(params.get('q') ?? '');
  const q = useDebounced(text.trim(), 400);
  useEffect(() => { document.title = `${topic ?? 'Explore'} | Usomi`; }, [topic]);
  useEffect(() => { if (!topic && q !== (params.get('q') ?? '')) setParams(q ? { q } : {}, { replace: true }); }, [q]); // eslint-disable-line react-hooks/exhaustive-deps
  const found = useQuery({
    queryKey: ['search', q],
    queryFn: () => api.get('/books/search', { params: { q } }).then((r) => [...r.data.books, ...(r.data.external ?? [])]),
    enabled: !topic && q.length > 1,
  });

  if (topic) return <Topic topic={topic} />;
  return (
    <div className="mx-auto max-w-[1520px] px-4 pt-6 sm:px-8 sm:pt-12">
      <h1 className="sr-only">Explore</h1>
      <label className="search-line">
        <Icon icon={Search01Icon} size={36} className="shrink-0 text-violet-700" />
        <input type="search" aria-label="Search by title or author" placeholder="Title or author" autoFocus value={text} onChange={(e) => setText(e.target.value)} />
      </label>
      {q.length > 1 ? (
        <section aria-label="Results" className="mt-12">
          <ListState query={found} count={found.data?.length} empty={<Empty art="zoom" title={`Nothing for “${q}”`}>Usomi holds books that are free to share, so most recent ones are not here. Try an older author or fewer words.</Empty>}>
            <BookGrid books={found.data ?? []} />
          </ListState>
        </section>
      ) : (
        <>
          <ul className="mt-6 flex flex-wrap gap-2.5">{IDEAS.map((i) => <li key={i}><button className="btn btn-quiet !text-violet-700" onClick={() => setText(i)}>{i}</button></li>)}</ul>
          <h2 className="site-title mb-8 mt-14">What are you in the mood for?</h2>
          <TopicTiles />
        </>
      )}
    </div>
  );
}
