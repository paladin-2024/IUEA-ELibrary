import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useMutation } from '@tanstack/react-query';
import api from '../../services/api';
import AuthPage from '../../components/AuthPage';
import { Field, FormError } from '../../components/ui';
import { errorText } from '../../lib/format';

export default function ForgotPasswordPage() {
  const [email, setEmail] = useState('');
  const send = useMutation({ mutationFn: () => api.post('/auth/forgot-password', { email: email.trim() }) });
  return (
    <AuthPage art={send.isSuccess ? 'mail' : 'lock'} title={send.isSuccess ? 'Check your email' : 'Reset your password'}
      subtitle={send.isSuccess ? `If ${email.trim()} has an account, a reset link is on its way.` : 'Enter your email and we will send you a link.'}>
      {!send.isSuccess && (
        <form className="space-y-5" onSubmit={(e) => { e.preventDefault(); send.mutate(); }}>
          <Field label="Email"><input className="input" type="email" autoComplete="email" required value={email} onChange={(e) => setEmail(e.target.value)} /></Field>
          <FormError>{send.isError && errorText(send.error, 'The link was not sent. Try again.')}</FormError>
          <button className="btn btn-primary !h-12 w-full" disabled={send.isPending}>{send.isPending ? 'Sending' : 'Send the link'}</button>
        </form>
      )}
      <p className="mt-6 text-center"><Link to="/login" className="font-semibold text-violet-700 underline-offset-4 hover:underline">Back to sign in</Link></p>
    </AuthPage>
  );
}
