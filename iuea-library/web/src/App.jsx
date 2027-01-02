import { lazy, Suspense, useEffect } from 'react';
import { Navigate, Route, Routes, useLocation } from 'react-router-dom';
import useAuthStore from './store/authStore';
import AdminLayout from './components/layout/AdminLayout';
import { Empty } from './components/ui';
import SiteLayout from './components/site/SiteLayout';
import HomePage from './pages/Site/HomePage';
import ExplorePage from './pages/Site/ExplorePage';
import BookPage from './pages/Site/BookPage';
import ReaderPage from './pages/Site/ReaderPage';
import MyBooksPage from './pages/Site/MyBooksPage';
import { PodcastPage, PodcastsPage } from './pages/Site/PodcastsPage';
import LoginPage from './pages/Auth/LoginPage';
import RegisterPage from './pages/Auth/RegisterPage';
import ForgotPasswordPage from './pages/Auth/ForgotPasswordPage';

const AdminDashboard     = lazy(() => import('./pages/Admin/AdminDashboard'));
const AdminBooksPage     = lazy(() => import('./pages/Admin/AdminBooksPage'));
const AdminPodcastsPage  = lazy(() => import('./pages/Admin/AdminPodcastsPage'));
const AdminUsersPage     = lazy(() => import('./pages/Admin/AdminUsersPage'));
const AdminAnalyticsPage = lazy(() => import('./pages/Admin/AdminAnalyticsPage'));
const AdminSettingsPage  = lazy(() => import('./pages/Admin/AdminSettingsPage'));

function AdminRoute({ children }) {
  const { user, token, error, loadUser } = useAuthStore();
  const { pathname } = useLocation();
  if (!token) return <Navigate to="/login" state={{ from: pathname }} replace />;
  if (!user && error) {
    return (
      <main className="grid min-h-dvh place-items-center">
        <Empty art="lock" title="We can't reach the server">
          You are still signed in. <button className="font-semibold text-violet-700 underline underline-offset-4" onClick={loadUser}>Try again</button>
        </Empty>
      </main>
    );
  }
  if (!user) return <main className="min-h-dvh" aria-busy="true" />;
  return user.role === 'admin' ? children : <Navigate to="/" replace />;
}

export default function App() {
  const loadUser = useAuthStore((s) => s.loadUser);
  useEffect(() => { loadUser(); }, [loadUser]);

  return (
    <Suspense fallback={null}>
      <Routes>
        <Route element={<SiteLayout />}>
          <Route path="/"             element={<HomePage />} />
          <Route path="/explore"      element={<ExplorePage />} />
          <Route path="/books/:id"    element={<BookPage />} />
          <Route path="/podcasts"     element={<PodcastsPage />} />
          <Route path="/podcasts/:id" element={<PodcastPage />} />
          <Route path="/me"           element={<MyBooksPage />} />
        </Route>
        <Route path="/read/:id"       element={<ReaderPage />} />
        <Route path="/register"       element={<RegisterPage />} />
        <Route path="/login"           element={<LoginPage />} />
        <Route path="/forgot-password" element={<ForgotPasswordPage />} />
        <Route path="/admin" element={<AdminRoute><AdminLayout /></AdminRoute>}>
          <Route index            element={<AdminDashboard />} />
          <Route path="books"     element={<AdminBooksPage />} />
          <Route path="podcasts"  element={<AdminPodcastsPage />} />
          <Route path="users"     element={<AdminUsersPage />} />
          <Route path="analytics" element={<AdminAnalyticsPage />} />
          <Route path="settings"  element={<AdminSettingsPage />} />
        </Route>
        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </Suspense>
  );
}
