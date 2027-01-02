import { useState } from 'react';
import { Link, Navigate, useLocation } from 'react-router-dom';
import { useMutation } from '@tanstack/react-query';
import api from '../../services/api';
import useAuthStore from '../../store/authStore';
import AuthPage, { PasswordInput } from '../../components/AuthPage';
import { Field, FormError } from '../../components/ui';
import { errorText } from '../../lib/format';

/** Joins, then confirms the email. Signing in with an unconfirmed address lands on the second step too. */
export default function RegisterPage() {
  const { state } = useLocation();
  const { user, startSession } = useAuthStore();
  const [form, setForm] = useState({ name: '', email: state?.verify ?? '', password: '' });
  const [otp, setOtp] = useState('');
  const set = (key) => (e) => setForm({ ...form, [key]: e.target.value });
  const join = useMutation({ mutationFn: () => api.post('/auth/register', { ...form, name: form.name.trim(), email: form.email.trim() }) });
  const verify = useMutation({ mutationFn: () => api.post('/auth/verify-email', { email: form.email.trim(), otp: otp.trim() }), onSuccess: ({ data }) => startSession(data) });
  const resend = useMutation({ mutationFn: () => api.post('/auth/resend-otp', { email: form.email.trim() }) });
  if (user) return <Navigate to={state?.from ?? '/'} replace />;

  if (state?.verify || join.isSuccess) {
    return (
      <AuthPage art="mail" title="Check your email" subtitle={`We sent a 6-digit code to ${form.email.trim()}.`}>
        <form className="space-y-5" onSubmit={(e) => { e.preventDefault(); verify.mutate(); }}>
          <Field label="Code"><input className="input text-center !text-2xl font-bold tracking-[0.3em]" inputMode="numeric" autoComplete="one-time-code" pattern="\d{6}" maxLength={6} required autoFocus value={otp} onChange={(e) => setOtp(e.target.value)} /></Field>
          <FormError>{verify.isError && errorText(verify.error, 'That code did not work. Try again.')}</FormError>
          <button className="btn btn-primary !h-12 w-full" disabled={verify.isPending}>{verify.isPending ? 'Checking' : 'Confirm'}</button>
        </form>
        <p className="mt-6 text-center"><button className="font-semibold text-violet-700 underline-offset-4 hover:underline" disabled={resend.isPending} onClick={() => resend.mutate()}>{resend.isSuccess ? 'A new code is on its way' : 'Send a new code'}</button></p>
      </AuthPage>
    );
  }
  return (
    <AuthPage title="Join Usomi" subtitle="Free, for everyone.">
      <form className="space-y-5" onSubmit={(e) => { e.preventDefault(); join.mutate(); }}>
        <Field label="Name"><input className="input" autoComplete="name" required value={form.name} onChange={set('name')} /></Field>
        <Field label="Email"><input className="input" type="email" autoComplete="email" required value={form.email} onChange={set('email')} /></Field>
        <Field label="Password" hint="At least 8 characters."><PasswordInput autoComplete="new-password" minLength={8} value={form.password} onChange={set('password')} /></Field>
        <FormError>{join.isError && errorText(join.error, 'Your account was not made. Try again.')}</FormError>
        <button className="btn btn-primary !h-12 w-full" disabled={join.isPending}>{join.isPending ? 'Joining' : 'Join free'}</button>
      </form>
      <p className="mt-6 text-center text-ink-700">Already with us? <Link to="/login" state={state} className="font-semibold text-violet-700 underline-offset-4 hover:underline">Sign in</Link></p>
    </AuthPage>
  );
}
