import { useState } from 'react';
import { api, errorMessage } from '../api';

export default function Login({ onLogin }) {
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [otp, setOtp] = useState('');
  const [stage, setStage] = useState('credentials');
  const [registering, setRegistering] = useState(false);
  const [message, setMessage] = useState('');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  const handleSubmit = async (event) => {
    event.preventDefault();
    setError('');
    setMessage('');
    setBusy(true);
    try {
      if (registering) {
        const response = await api.post('/auth/register', { email, password });
        setMessage(response.data.msg);
        setRegistering(false);
      } else if (stage === 'credentials') {
        const response = await api.post('/auth/login', { email, password });
        setMessage(response.data.msg);
        setStage('otp');
      } else {
        const response = await api.post('/auth/verify-otp', { email, otp });
        localStorage.setItem('token', response.data.token);
        localStorage.setItem('user', JSON.stringify(response.data.user));
        onLogin();
      }
    } catch (requestError) {
      setError(errorMessage(requestError));
    } finally {
      setBusy(false);
    }
  };

  return (
    <main className="auth-page">
      <section className="cyber-card auth-card">
        <h1>{registering ? 'Create account' : 'SecureVault sign in'}</h1>
        <p className="muted">Sign in with your email and one-time verification code.</p>
        <form onSubmit={handleSubmit} className="form-stack">
          <label>Email
            <input className="cyber-input" type="email" autoComplete="email" required
              value={email} onChange={(event) => setEmail(event.target.value)} />
          </label>
          {stage === 'credentials' && <>
            <label>Password
              <input className="cyber-input" type="password"
                autoComplete={registering ? 'new-password' : 'current-password'} required
                minLength={registering ? 8 : undefined}
                value={password} onChange={(event) => setPassword(event.target.value)} />
            </label>
          </>}
          {stage === 'otp' && <label>6-digit email code
            <input className="cyber-input" inputMode="numeric" autoComplete="one-time-code"
              pattern="[0-9]{6}" required value={otp}
              onChange={(event) => setOtp(event.target.value)} />
          </label>}
          {message && <p role="status" className="notice">{message}</p>}
          {error && <p role="alert" className="error">{error}</p>}
          <button className="cyber-button" type="submit" disabled={busy}>
            {busy ? 'Please wait…' : registering ? 'Register' : stage === 'otp' ? 'Verify code' : 'Send sign-in code'}
          </button>
        </form>
        {stage === 'credentials' && <button className="text-button"
          onClick={() => { setRegistering(!registering); setMessage(''); setError(''); }}>
          {registering ? 'Already registered? Sign in' : 'Create an account'}
        </button>}
        {stage === 'otp' && <button className="text-button" onClick={() => { setStage('credentials'); setOtp(''); }}>
          Back to sign in
        </button>}
      </section>
    </main>
  );
}
