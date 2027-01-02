import { useState } from 'react';
import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom';
import { GoogleLogin } from '@react-oauth/google';
import useAuthStore from '../../store/authStore';
import AuthPage, { PasswordInput } from '../../components/AuthPage';
import { Field, FormError } from '../../components/ui';

export default function LoginPage() {
  const { user, login, loginWithGoogle, isLoading, error } = useAuthStore();
  const [form, setForm] = useState({ email: '', password: '' });
  const { state } = useLocation();
  const navigate = useNavigate();
  if (user) return <Navigate to={state?.from ?? '/'} replace />;
  const submit = async (e) => {
    e.preventDefault();
    const email = form.email.trim();
    const result = await login({ ...form, email });
    if (result?.requiresVerification) navigate('/register', { state: { ...state, verify: email } });
  };

  return (
    <AuthPage title="Welcome back" subtitle="Your books are open where you left them.">
      <form className="space-y-5" onSubmit={submit}>
        <Field label="Email"><input className="input" type="email" autoComplete="email" required value={form.email} onChange={(e) => setForm({ ...form, email: e.target.value })} /></Field>
        <Field label="Password"><PasswordInput autoComplete="current-password" value={form.password} onChange={(e) => setForm({ ...form, password: e.target.value })} /></Field>
        <FormError>{error}</FormError>
        <button className="btn btn-primary !h-12 w-full" disabled={isLoading}>{isLoading ? 'Signing in' : 'Sign in'}</button>
      </form>
      {import.meta.env.VITE_GOOGLE_CLIENT_ID && (
        <div className="mt-5 flex justify-center"><GoogleLogin shape="pill" size="large" width="360" onSuccess={(c) => loginWithGoogle(c.credential)} /></div>
      )}
      <p className="mt-6 text-center"><Link to="/forgot-password" className="font-semibold text-violet-700 underline-offset-4 hover:underline">Forgot your password?</Link></p>
      <p className="mt-3 text-center text-ink-700">New here? <Link to="/register" state={state} className="font-semibold text-violet-700 underline-offset-4 hover:underline">Join free</Link></p>
    </AuthPage>
  );
}
