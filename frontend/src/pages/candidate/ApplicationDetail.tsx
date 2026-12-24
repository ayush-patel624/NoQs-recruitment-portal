import { Link, useParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { getApplication, withdrawApplication } from '../../api/applications';
import { useAuth } from '../../auth/AuthContext';
import AppShell from '../../components/AppShell';
import StateBox from '../../components/StateBox';
import StatusBadge from '../../components/StatusBadge';
import { formatDateTime, formatErrorMessage } from '../../components/format';

export default function ApplicationDetail() {
  const { id = '' } = useParams();
  const { token } = useAuth();
  const queryClient = useQueryClient();

  const { data: app, isLoading, isError, error, refetch } = useQuery({
    queryKey: ['application', id],
    queryFn: () => getApplication(id, token!),
    enabled: Boolean(token && id),
  });

  const withdrawMutation = useMutation({
    mutationFn: () => withdrawApplication(id, token!),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['application', id] });
      queryClient.invalidateQueries({ queryKey: ['my-applications'] });
    },
  });

  const canBook = app?.status === 'SHORTLISTED';
  const canWithdraw = app && !['WITHDRAWN', 'REJECTED', 'SELECTED'].includes(app.status);

  return (
    <AppShell showSidebar>
      <div className="page-header">
        <div>
          <Link to="/candidate">&larr; Back to My Applications</Link>
          <h1 className="page-title">{app?.job.title ?? 'Application Details'}</h1>
        </div>
        {app && <StatusBadge value={app.status} />}
      </div>

      {isLoading && <StateBox kind="loading" title="Loading application..." />}

      {isError && (
        <StateBox
          kind="error"
          title="Could not load application"
          description={formatErrorMessage(error)}
          actionLabel="Retry"
          onAction={() => refetch()}
        />
      )}

      {!isLoading && !isError && app && (
        <div className="card stack">
          {withdrawMutation.isError && (
            <div className="alert alert--error" role="alert">
              {formatErrorMessage(withdrawMutation.error)}
            </div>
          )}

          <div className="meta-list">
            <div className="meta-item">
              <span className="meta-item__label">Position</span>
              <span className="meta-item__value">{app.job.title}</span>
            </div>
            <div className="meta-item">
              <span className="meta-item__label">Submitted On</span>
              <span className="meta-item__value">{formatDateTime(app.createdAt)}</span>
            </div>
            <div className="meta-item">
              <span className="meta-item__label">Phone</span>
              <span className="meta-item__value">{app.phone || '—'}</span>
            </div>
            <div className="meta-item">
              <span className="meta-item__label">Resume</span>
              <span className="meta-item__value">{app.resumeFileName ?? 'Uploaded'}</span>
            </div>
            {app.linkedinUrl && (
              <div className="meta-item">
                <span className="meta-item__label">LinkedIn</span>
                <a href={app.linkedinUrl} target="_blank" rel="noreferrer">
                  {app.linkedinUrl}
                </a>
              </div>
            )}
            {app.portfolioUrl && (
              <div className="meta-item">
                <span className="meta-item__label">Portfolio / GitHub</span>
                <a href={app.portfolioUrl} target="_blank" rel="noreferrer">
                  {app.portfolioUrl}
                </a>
              </div>
            )}
          </div>

          {app.additionalInfo && (
            <div>
              <strong>Notes</strong>
              <p className="page-subtitle">{app.additionalInfo}</p>
            </div>
          )}

          <div className="row">
            {canBook && (
              <Link to={`/candidate/book/${app.id}`} className="btn btn--primary">
                Book Interview Slot
              </Link>
            )}
            {app.status === 'INTERVIEW_SCHEDULED' && (
              <Link to="/candidate/interviews" className="btn btn--primary">
                View Scheduled Interview
              </Link>
            )}
            {canWithdraw && (
              <button
                type="button"
                className="btn btn--secondary"
                disabled={withdrawMutation.isPending}
                onClick={() => {
                  if (window.confirm('Withdraw this application?')) {
                    withdrawMutation.mutate();
                  }
                }}
              >
                {withdrawMutation.isPending ? 'Withdrawing...' : 'Withdraw Application'}
              </button>
            )}
          </div>
        </div>
      )}
    </AppShell>
  );
}
