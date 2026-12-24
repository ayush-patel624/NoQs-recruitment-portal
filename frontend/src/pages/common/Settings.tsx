import { useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { useAuth } from '../../auth/AuthContext';
import AppShell from '../../components/AppShell';
import { formatErrorMessage } from '../../components/format';

export default function Settings() {
  const { user, updateProfile } = useAuth();
  const [name, setName] = useState(user?.name ?? '');
  const [designation, setDesignation] = useState(user?.profile?.designation ?? '');
  const [expertise, setExpertise] = useState((user?.profile?.expertise ?? []).join(', '));
  const [saving, setSaving] = useState(false);
  const [message, setMessage] = useState('');
  const [error, setError] = useState('');

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setError('');
    setMessage('');
    setSaving(true);
    try {
      await updateProfile({
        name,
        ...(user?.role === 'INT'
          ? {
              designation,
              expertise: expertise
                .split(',')
                .map((s) => s.trim())
                .filter(Boolean),
            }
          : {}),
      });
      setMessage('Settings saved.');
    } catch (err) {
      setError(formatErrorMessage(err));
    } finally {
      setSaving(false);
    }
  };

  return (
    <AppShell showSidebar>
      <div className="page-header">
        <div>
          <h1 className="page-title">Account Settings</h1>
          <p className="page-subtitle">Manage your profile details and password reset.</p>
        </div>
      </div>

      <form className="card stack" onSubmit={handleSubmit}>
        {error && <div className="alert alert--error">{error}</div>}
        {message && <div className="alert alert--success">{message}</div>}

        <div className="form-grid">
          <div className="field">
            <label htmlFor="set-name">Full Name</label>
            <input
              id="set-name"
              className="input"
              value={name}
              onChange={(e) => setName(e.target.value)}
              required
            />
          </div>
          <div className="field">
            <label>Email</label>
            <input className="input" value={user?.email ?? ''} disabled />
          </div>

          {user?.role === 'INT' && (
            <>
              <div className="field">
                <label htmlFor="set-desig">Designation</label>
                <input
                  id="set-desig"
                  className="input"
                  value={designation}
                  onChange={(e) => setDesignation(e.target.value)}
                />
              </div>
              <div className="field">
                <label htmlFor="set-exp">Expertise (comma-separated)</label>
                <input
                  id="set-exp"
                  className="input"
                  value={expertise}
                  onChange={(e) => setExpertise(e.target.value)}
                />
              </div>
            </>
          )}
        </div>

        <div className="row-between">
          <button type="submit" className="btn btn--primary" disabled={saving}>
            {saving ? 'Saving...' : 'Save Changes'}
          </button>
          <Link to="/forgot-password">Change / reset password &rarr;</Link>
        </div>
      </form>
    </AppShell>
  );
}
