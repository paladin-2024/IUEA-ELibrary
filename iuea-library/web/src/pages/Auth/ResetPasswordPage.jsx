import { useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { useMutation } from '@tanstack/react-query';
import api from '../../services/api';
import AuthPage, { PasswordInput } from '../../components/AuthPage';
import { Field, FormError } from '../../components/ui';
import { errorText } from '../../lib/format';

export default function ResetPasswordPage() {
  const [params] = useSearchParams();
  const token = params.get('token');
  const [password, setPassword] = useState('');
  const save = useMutation({ mutationFn: () => api.post('/auth/reset-password', { token, password }) });

  // Readers land here from their email too, and their next step is the app, not this site.
  if (save.isSuccess) return <AuthPage title="Password changed" subtitle="Open the Usomi app and sign in with your new password."><AdminLink to="/login">Sign in as an admin</AdminLink></AuthPage>;
  if (!token) return <AuthPage art="lock" title="This link is incomplete" subtitle="Open the full link from your email, or ask for a new one."><AdminLink to="/forgot-password">Get a new link</AdminLink></AuthPage>;
  return (
    <AuthPage art="lock" title="Choose a new password" subtitle="Use at least 8 characters.">
      <form className="space-y-5" onSubmit={(e) => { e.preventDefault(); save.mutate(); }}>
        <Field label="New password"><PasswordInput autoComplete="new-password" minLength={8} value={password} onChange={(e) => setPassword(e.target.value)} /></Field>
        <FormError>{save.isError && errorText(save.error, 'Your password was not changed. Try again.')}</FormError>
        <button className="btn btn-primary !h-12 w-full" disabled={save.isPending}>{save.isPending ? 'Saving' : 'Save password'}</button>
      </form>
    </AuthPage>
  );
}

const AdminLink = (props) => <p className="text-center"><Link className="font-semibold text-violet-700 underline-offset-4 hover:underline" {...props} /></p>;
