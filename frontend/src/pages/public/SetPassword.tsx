import { useState, type FormEvent } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { setPassword } from '../../api/auth';
import AppShell from '../../components/AppShell';
import { formatErrorMessage } from '../../components/format';

export default function SetPassword() {
  const [searchParams] = useSearchParams();
  const token = searchParams.get('token') ?? '';
  const navigate = useNavigate();

  const [password, setPwd] = useState('');
  const [confirm, setConfirm] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');
  const [done, setDone] = useState(false);

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setError('');
    if (password.length < 10) {
      setError('Password must be at least 10 characters.');
      return;
    }
    if (new TextEncoder().encode(password).length > 72) {
      setError('Password must be at most 72 bytes.');
      return;
    }
    if (password !== confirm) {
      setError('Passwords do not match.');
      return;
    }
    setSubmitting(true);
    try {
      await setPassword(token, password);
      setDone(true);
      setTimeout(() => navigate('/login'), 1000);
    } catch (err) {
      setError(formatErrorMessage(err));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <AppShell>
      <div className="auth-wrap">
        <div className="card auth-card">
          <div>
            <h1 className="page-title">Set Password</h1>
            <p className="page-subtitle">Choose a new password for your HireFlow account.</p>
          </div>
          {error && <div className="alert alert--error">{error}</div>}
          {done ? (
            <div className="alert alert--success">Password updated. Redirecting to sign in...</div>
          ) : (
            <form className="auth-form" onSubmit={handleSubmit}>
              <div className="field">
                <label htmlFor="sp-pwd">New Password</label>
                <input
                  id="sp-pwd"
                  type="password"
                  className="input"
                  value={password}
                  onChange={(e) => setPwd(e.target.value)}
                  required
                />
              </div>
              <div className="field">
                <label htmlFor="sp-confirm">Confirm Password</label>
                <input
                  id="sp-confirm"
                  type="password"
                  className="input"
                  value={confirm}
                  onChange={(e) => setConfirm(e.target.value)}
                  required
                />
              </div>
              <button type="submit" className="btn btn--primary" disabled={submitting}>
                {submitting ? 'Saving...' : 'Save Password'}
              </button>
            </form>
          )}
          <div className="auth-links">
            <Link to="/login">&larr; Back to sign in</Link>
          </div>
        </div>
      </div>
    </AppShell>
  );
}
