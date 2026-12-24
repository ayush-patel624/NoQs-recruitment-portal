import { Link } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { listMyApplications, withdrawApplication } from '../../api/applications';
import { useAuth } from '../../auth/AuthContext';
import AppShell from '../../components/AppShell';
import StateBox from '../../components/StateBox';
import StatusBadge from '../../components/StatusBadge';
import { formatDate, formatErrorMessage } from '../../components/format';

export default function CandidateHome() {
  const { token, user } = useAuth();
  const queryClient = useQueryClient();

  const { data, isLoading, isError, error, refetch } = useQuery({
    queryKey: ['my-applications'],
    queryFn: () => listMyApplications(token!),
    enabled: Boolean(token),
  });

  const withdrawMutation = useMutation({
    mutationFn: (id: string) => withdrawApplication(id, token!),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['my-applications'] }),
  });

  const items = data?.items ?? [];

  return (
    <AppShell showSidebar>
      <div className="page-header">
        <div>
          <h1 className="page-title">My Applications</h1>
          <p className="page-subtitle">Welcome, {user?.name}. Track your submissions and interview status.</p>
        </div>
        <Link to="/jobs" className="btn btn--primary btn--sm">
          Browse Open Jobs
        </Link>
      </div>

      {withdrawMutation.isError && (
        <div className="alert alert--error" role="alert">
          {formatErrorMessage(withdrawMutation.error)}
        </div>
      )}

      {isLoading && <StateBox kind="loading" title="Loading your applications..." />}

      {isError && (
        <StateBox
          kind="error"
          title="Could not load applications"
          description={formatErrorMessage(error)}
          actionLabel="Retry"
          onAction={() => refetch()}
        />
      )}

      {!isLoading && !isError && items.length === 0 && (
        <StateBox
          kind="empty"
          title="No applications yet"
          description="Explore open internships and full-time roles to submit your first application."
        />
      )}

      {!isLoading && !isError && items.length > 0 && (
        <div className="card table-wrap">
          <table className="table">
            <thead>
              <tr>
                <th>Position</th>
                <th>Applied On</th>
                <th>Status</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              {items.map((app) => {
                const canBook = app.status === 'SHORTLISTED';
                const canWithdraw = !['WITHDRAWN', 'REJECTED', 'SELECTED'].includes(app.status);
                return (
                  <tr key={app.id}>
                    <td>
                      <strong>{app.job.title}</strong>
                    </td>
                    <td>{formatDate(app.createdAt)}</td>
                    <td>
                      <StatusBadge value={app.status} />
                    </td>
                    <td>
                      <div className="row">
                        {canBook && (
                          <Link to={`/candidate/book/${app.id}`} className="btn btn--primary btn--sm">
                            Book Interview
                          </Link>
                        )}
                        <Link to={`/candidate/applications/${app.id}`} className="btn btn--secondary btn--sm">
                          View
                        </Link>
                        {canWithdraw && (
                          <button
                            type="button"
                            className="btn btn--secondary btn--sm"
                            disabled={withdrawMutation.isPending}
                            onClick={() => {
                              if (window.confirm(`Withdraw your application for ${app.job.title}?`)) {
                                withdrawMutation.mutate(app.id);
                              }
                            }}
                          >
                            Withdraw
                          </button>
                        )}
                      </div>
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      )}
    </AppShell>
  );
}
