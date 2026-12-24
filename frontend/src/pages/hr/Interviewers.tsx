import { useState, type FormEvent } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  inviteInterviewer,
  listInterviewers,
  resendInterviewerInvite,
  updateInterviewer,
} from '../../api/interviews';
import { useAuth } from '../../auth/AuthContext';
import AppShell from '../../components/AppShell';
import StateBox from '../../components/StateBox';
import StatusBadge from '../../components/StatusBadge';
import { formatErrorMessage } from '../../components/format';
import type { Interviewer } from '../../types/api';

export default function HrInterviewers() {
  const { token } = useAuth();
  const queryClient = useQueryClient();

  const [showInvite, setShowInvite] = useState(false);
  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [designation, setDesignation] = useState('');
  const [expertise, setExpertise] = useState('');
  const [formError, setFormError] = useState('');
  const [banner, setBanner] = useState('');

  const { data, isLoading, isError, error, refetch } = useQuery({
    queryKey: ['hr-interviewers'],
    queryFn: () => listInterviewers(token!),
    enabled: Boolean(token),
  });

  const inviteMutation = useMutation({
    mutationFn: () =>
      inviteInterviewer(
        {
          name,
          email,
          designation,
          expertise: expertise
            .split(',')
            .map((s) => s.trim())
            .filter(Boolean),
        },
        token!,
      ),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['hr-interviewers'] });
      setShowInvite(false);
      setName('');
      setEmail('');
      setDesignation('');
      setExpertise('');
    },
    onError: (err) => setFormError(formatErrorMessage(err)),
  });

  const toggleMutation = useMutation({
    mutationFn: (item: Interviewer) =>
      updateInterviewer(
        item.id,
        { status: item.status === 'ACTIVE' ? 'DISABLED' : 'ACTIVE' },
        token!,
      ),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['hr-interviewers'] }),
  });

  const resendMutation = useMutation({
    mutationFn: (id: string) => resendInterviewerInvite(id, token!),
    onSuccess: () => setBanner('Invite email resent.'),
    onError: (err) => setFormError(formatErrorMessage(err)),
  });

  const handleInvite = (e: FormEvent) => {
    e.preventDefault();
    setFormError('');
    inviteMutation.mutate();
  };

  const items = data?.items ?? [];

  return (
    <AppShell showSidebar>
      <div className="page-header">
        <div>
          <h1 className="page-title">Interviewers</h1>
          <p className="page-subtitle">Invite new interviewers and manage active panels.</p>
        </div>
        <button type="button" className="btn btn--primary btn--sm" onClick={() => setShowInvite((v) => !v)}>
          {showInvite ? 'Close' : '+ Invite Interviewer'}
        </button>
      </div>

      {banner && <div className="alert alert--success">{banner}</div>}

      {showInvite && (
        <form className="card stack" onSubmit={handleInvite}>
          <h2>Invite Interviewer</h2>
          {formError && <div className="alert alert--error">{formError}</div>}
          <div className="form-grid">
            <div className="field">
              <label htmlFor="int-name">Name *</label>
              <input
                id="int-name"
                className="input"
                value={name}
                onChange={(e) => setName(e.target.value)}
                required
              />
            </div>
            <div className="field">
              <label htmlFor="int-email">Email *</label>
              <input
                id="int-email"
                type="email"
                className="input"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                required
              />
            </div>
            <div className="field">
              <label htmlFor="int-desig">Designation *</label>
              <input
                id="int-desig"
                className="input"
                value={designation}
                onChange={(e) => setDesignation(e.target.value)}
                placeholder="Senior SDE"
                required
              />
            </div>
            <div className="field">
              <label htmlFor="int-exp">Expertise (comma-separated)</label>
              <input
                id="int-exp"
                className="input"
                value={expertise}
                onChange={(e) => setExpertise(e.target.value)}
                placeholder="Java, Spring Boot, React"
              />
            </div>
          </div>
          <div className="row">
            <button type="submit" className="btn btn--primary btn--sm" disabled={inviteMutation.isPending}>
              {inviteMutation.isPending ? 'Sending...' : 'Send Invite'}
            </button>
          </div>
        </form>
      )}

      {isLoading && <StateBox kind="loading" title="Loading interviewers..." />}
      {isError && (
        <StateBox
          kind="error"
          title="Could not load interviewers"
          description={formatErrorMessage(error)}
          actionLabel="Retry"
          onAction={() => refetch()}
        />
      )}
      {!isLoading && !isError && items.length === 0 && (
        <StateBox kind="empty" title="No interviewers yet" />
      )}

      {items.length > 0 && (
        <div className="card table-wrap">
          <table className="table">
            <thead>
              <tr>
                <th>Name</th>
                <th>Designation</th>
                <th>Expertise</th>
                <th>Status</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              {items.map((item) => (
                <tr key={item.id}>
                  <td>
                    <strong>{item.name}</strong>
                    <div className="muted-note">{item.email}</div>
                  </td>
                  <td>{item.designation}</td>
                  <td>
                    <div className="skills-row">
                      {item.expertise.map((skill) => (
                        <span key={skill} className="skill-chip">
                          {skill}
                        </span>
                      ))}
                    </div>
                  </td>
                  <td>
                    <StatusBadge value={item.status} />
                  </td>
                  <td>
                    <div className="row">
                      {item.status === 'PENDING' && (
                        <button
                          type="button"
                          className="btn btn--secondary btn--sm"
                          disabled={resendMutation.isPending}
                          onClick={() => resendMutation.mutate(item.id)}
                        >
                          Resend Invite
                        </button>
                      )}
                      {item.status !== 'PENDING' && (
                        <button
                          type="button"
                          className="btn btn--secondary btn--sm"
                          disabled={toggleMutation.isPending}
                          onClick={() => toggleMutation.mutate(item)}
                        >
                          {item.status === 'ACTIVE' ? 'Disable' : 'Activate'}
                        </button>
                      )}
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </AppShell>
  );
}
