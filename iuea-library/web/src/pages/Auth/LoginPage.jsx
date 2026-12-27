import { useState } from 'react';
import { Link, Navigate } from 'react-router-dom';
import { GoogleLogin } from '@react-oauth/google';
import useAuthStore from '../../store/authStore';
import AuthPage, { PasswordInput } from '../../components/AuthPage';
import { Field, FormError } from '../../components/ui';

export default function LoginPage() {
  const { user, login, loginWithGoogle, isLoading, error } = useAuthStore();
  const [form, setForm] = useState({ email: '', password: '' });
  if (user?.role === 'admin') return <Navigate to="/admin" replace />;

  return (
    <AuthPage title="Welcome back" subtitle="Sign in to look after Usomi's books, podcasts and readers.">
      <form className="space-y-5" onSubmit={(e) => { e.preventDefault(); login({ ...form, email: form.email.trim() }); }}>
        <Field label="Email"><input className="input" type="email" autoComplete="email" required value={form.email} onChange={(e) => setForm({ ...form, email: e.target.value })} /></Field>
        <Field label="Password"><PasswordInput autoComplete="current-password" value={form.password} onChange={(e) => setForm({ ...form, password: e.target.value })} /></Field>
        <FormError>{error}</FormError>
        <button className="btn btn-primary !h-12 w-full" disabled={isLoading}>{isLoading ? 'Signing in' : 'Sign in'}</button>
      </form>
      {import.meta.env.VITE_GOOGLE_CLIENT_ID && (
        <div className="mt-5 flex justify-center"><GoogleLogin shape="pill" size="large" width="360" onSuccess={(c) => loginWithGoogle(c.credential)} /></div>
      )}
      <p className="mt-6 text-center"><Link to="/forgot-password" className="font-semibold text-violet-700 underline-offset-4 hover:underline">Forgot your password?</Link></p>
    </AuthPage>
  );
}
