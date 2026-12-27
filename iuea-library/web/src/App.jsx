import { lazy, Suspense, useEffect } from 'react';
import { Navigate, Route, Routes } from 'react-router-dom';
import useAuthStore from './store/authStore';
import AdminLayout from './components/layout/AdminLayout';
import { Empty } from './components/ui';
import LoginPage from './pages/Auth/LoginPage';
import ForgotPasswordPage from './pages/Auth/ForgotPasswordPage';
import ResetPasswordPage from './pages/Auth/ResetPasswordPage';

const AdminDashboard     = lazy(() => import('./pages/Admin/AdminDashboard'));
const AdminBooksPage     = lazy(() => import('./pages/Admin/AdminBooksPage'));
const AdminPodcastsPage  = lazy(() => import('./pages/Admin/AdminPodcastsPage'));
const AdminUsersPage     = lazy(() => import('./pages/Admin/AdminUsersPage'));
const AdminAnalyticsPage = lazy(() => import('./pages/Admin/AdminAnalyticsPage'));
const AdminSettingsPage  = lazy(() => import('./pages/Admin/AdminSettingsPage'));

function AdminRoute({ children }) {
  const { user, token, error, loadUser } = useAuthStore();
  if (!token) return <Navigate to="/login" replace />;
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
  return user.role === 'admin' ? children : <Navigate to="/login" replace />;
}

export default function App() {
  const loadUser = useAuthStore((s) => s.loadUser);
  useEffect(() => { loadUser(); }, [loadUser]);

  return (
    <Suspense fallback={null}>
      <Routes>
        <Route path="/login"           element={<LoginPage />} />
        <Route path="/forgot-password" element={<ForgotPasswordPage />} />
        <Route path="/reset-password"  element={<ResetPasswordPage />} />
        <Route path="/admin" element={<AdminRoute><AdminLayout /></AdminRoute>}>
          <Route index            element={<AdminDashboard />} />
          <Route path="books"     element={<AdminBooksPage />} />
          <Route path="podcasts"  element={<AdminPodcastsPage />} />
          <Route path="users"     element={<AdminUsersPage />} />
          <Route path="analytics" element={<AdminAnalyticsPage />} />
          <Route path="settings"  element={<AdminSettingsPage />} />
        </Route>
        <Route path="*" element={<Navigate to="/admin" replace />} />
      </Routes>
    </Suspense>
  );
}
