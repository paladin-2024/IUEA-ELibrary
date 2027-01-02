import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useMutation } from '@tanstack/react-query';
import api from '../../services/api';
import AuthPage, { PasswordInput } from '../../components/AuthPage';
import { Field, FormError } from '../../components/ui';
import { errorText } from '../../lib/format';

/** Email, then the code we sent with a new password. */
export default function ForgotPasswordPage() {
  const [form, setForm] = useState({ email: '', otp: '', password: '' });
  const set = (key) => (e) => setForm({ ...form, [key]: e.target.value });
  const email = form.email.trim();
  const send = useMutation({ mutationFn: () => api.post('/auth/forgot-password', { email }) });
  const save = useMutation({ mutationFn: () => api.post('/auth/reset-password', { ...form, email }) });
  const signIn = <p className="mt-6 text-center"><Link to="/login" className="font-semibold text-violet-700 underline-offset-4 hover:underline">Back to sign in</Link></p>;

  if (save.isSuccess) return <AuthPage title="Password changed" subtitle="Sign in with your new one, here or in the app."><Link to="/login" className="btn btn-primary !h-12 w-full">Sign in</Link></AuthPage>;
  if (send.isSuccess) {
    return (
      <AuthPage art="mail" title="Check your email" subtitle={`If ${email} has an account, a 6-digit code is on its way.`}>
        <form className="space-y-5" onSubmit={(e) => { e.preventDefault(); save.mutate(); }}>
          <Field label="Code"><input className="input text-center !text-2xl font-bold tracking-[0.3em]" inputMode="numeric" autoComplete="one-time-code" pattern="\d{6}" maxLength={6} required autoFocus value={form.otp} onChange={set('otp')} /></Field>
          <Field label="New password" hint="At least 8 characters."><PasswordInput autoComplete="new-password" minLength={8} value={form.password} onChange={set('password')} /></Field>
          <FormError>{save.isError && errorText(save.error, 'Your password was not changed. Try again.')}</FormError>
          <button className="btn btn-primary !h-12 w-full" disabled={save.isPending}>{save.isPending ? 'Saving' : 'Save password'}</button>
        </form>
        {signIn}
      </AuthPage>
    );
  }
  return (
    <AuthPage art="lock" title="Reset your password" subtitle="Enter your email and we will send you a code.">
      <form className="space-y-5" onSubmit={(e) => { e.preventDefault(); send.mutate(); }}>
        <Field label="Email"><input className="input" type="email" autoComplete="email" required value={form.email} onChange={set('email')} /></Field>
        <FormError>{send.isError && errorText(send.error, 'The code was not sent. Try again.')}</FormError>
        <button className="btn btn-primary !h-12 w-full" disabled={send.isPending}>{send.isPending ? 'Sending' : 'Send the code'}</button>
      </form>
      {signIn}
    </AuthPage>
  );
}
