import { useState, type FormEvent } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { archiveJob, createJob, listJobs, updateJob } from '../../api/jobs';
import { useAuth } from '../../auth/AuthContext';
import AppShell from '../../components/AppShell';
import StateBox from '../../components/StateBox';
import StatusBadge from '../../components/StatusBadge';
import { formatDate, formatErrorMessage, formatJobType } from '../../components/format';
import type { Job, JobPayload, JobStatus, JobType } from '../../types/api';

const EMPTY_FORM: JobPayload = {
  title: '',
  description: '',
  department: 'Engineering',
  requiredSkills: [],
  experience: '0-1 years',
  education: 'B.Tech / Equivalent',
  type: 'INTERNSHIP',
  openings: 1,
  deadline: '2027-01-31',
  status: 'OPEN',
};

export default function HrJobs() {
  const { token } = useAuth();
  const queryClient = useQueryClient();

  const [editingId, setEditingId] = useState<string | null>(null);
  const [showForm, setShowForm] = useState(false);
  const [form, setForm] = useState<JobPayload>(EMPTY_FORM);
  const [skillsInput, setSkillsInput] = useState('');
  const [formError, setFormError] = useState('');

  const { data, isLoading, isError, error, refetch } = useQuery({
    queryKey: ['hr-jobs'],
    queryFn: () => listJobs({ size: 50 }, token ?? undefined),
    enabled: Boolean(token),
  });

  const saveMutation = useMutation({
    mutationFn: ({ payload, status }: { payload: JobPayload; status: JobStatus }) => {
      const nextPayload = { ...payload, status };
      return editingId ? updateJob(editingId, nextPayload, token!) : createJob(nextPayload, token!);
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['hr-jobs'] });
      queryClient.invalidateQueries({ queryKey: ['jobs'] });
      setShowForm(false);
      setEditingId(null);
      setForm(EMPTY_FORM);
      setSkillsInput('');
    },
    onError: (err) => setFormError(formatErrorMessage(err)),
  });

  const closeMutation = useMutation({
    mutationFn: (job: Job) =>
      updateJob(
        job.id,
        {
          title: job.title,
          description: job.description,
          department: job.department,
          requiredSkills: job.requiredSkills,
          experience: job.experience,
          education: job.education,
          type: job.type,
          openings: job.openings,
          deadline: job.deadline,
          status: 'CLOSED',
        },
        token!,
      ),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['hr-jobs'] });
      queryClient.invalidateQueries({ queryKey: ['jobs'] });
    },
  });

  const archiveMutation = useMutation({
    mutationFn: (id: string) => archiveJob(id, token!),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['hr-jobs'] });
      queryClient.invalidateQueries({ queryKey: ['jobs'] });
    },
  });

  const openCreate = () => {
    setEditingId(null);
    setForm(EMPTY_FORM);
    setSkillsInput('Java, Spring Boot, SQL');
    setFormError('');
    setShowForm(true);
  };

  const openEdit = (job: Job) => {
    setEditingId(job.id);
    setForm({
      title: job.title,
      description: job.description,
      department: job.department,
      requiredSkills: job.requiredSkills,
      experience: job.experience,
      education: job.education,
      type: job.type,
      openings: job.openings,
      deadline: job.deadline,
      status: job.status,
    });
    setSkillsInput(job.requiredSkills.join(', '));
    setFormError('');
    setShowForm(true);
  };

  const submitForm = (status: JobStatus, e?: FormEvent) => {
    e?.preventDefault();
    setFormError('');
    const skills = skillsInput
      .split(',')
      .map((s) => s.trim())
      .filter(Boolean);
    if (!form.title.trim() || !form.description.trim()) {
      setFormError('Title and description are required.');
      return;
    }
    saveMutation.mutate({ payload: { ...form, requiredSkills: skills }, status });
  };

  const jobs = data?.items ?? [];

  return (
    <AppShell showSidebar>
      <div className="page-header">
        <div>
          <h1 className="page-title">Job Openings</h1>
          <p className="page-subtitle">Create, edit, publish, or close internship and job postings.</p>
        </div>
        <button type="button" className="btn btn--primary btn--sm" onClick={openCreate}>
          + New Job
        </button>
      </div>

      {showForm && (
        <form className="card stack" onSubmit={(e) => submitForm('OPEN', e)}>
          <div className="row-between">
            <h2>{editingId ? 'Edit Job Posting' : 'Create Job Posting'}</h2>
            <button type="button" className="btn btn--secondary btn--sm" onClick={() => setShowForm(false)}>
              Close Form
            </button>
          </div>

          {formError && <div className="alert alert--error">{formError}</div>}

          <div className="form-grid">
            <div className="field">
              <label htmlFor="job-title">Title *</label>
              <input
                id="job-title"
                className="input"
                value={form.title}
                onChange={(e) => setForm({ ...form, title: e.target.value })}
                required
              />
            </div>

            <div className="field">
              <label htmlFor="job-dept">Department *</label>
              <input
                id="job-dept"
                className="input"
                value={form.department}
                onChange={(e) => setForm({ ...form, department: e.target.value })}
                required
              />
            </div>

            <div className="field">
              <label htmlFor="job-type">Type</label>
              <select
                id="job-type"
                className="select"
                value={form.type}
                onChange={(e) => setForm({ ...form, type: e.target.value as JobType })}
              >
                <option value="INTERNSHIP">Internship</option>
                <option value="FULL_TIME">Full-Time</option>
              </select>
            </div>

            <div className="field">
              <label htmlFor="job-openings">Openings</label>
              <input
                id="job-openings"
                type="number"
                min={1}
                className="input"
                value={form.openings}
                onChange={(e) => setForm({ ...form, openings: Number(e.target.value) || 1 })}
              />
            </div>

            <div className="field">
              <label htmlFor="job-exp">Experience</label>
              <input
                id="job-exp"
                className="input"
                value={form.experience}
                onChange={(e) => setForm({ ...form, experience: e.target.value })}
              />
            </div>

            <div className="field">
              <label htmlFor="job-edu">Education</label>
              <input
                id="job-edu"
                className="input"
                value={form.education}
                onChange={(e) => setForm({ ...form, education: e.target.value })}
              />
            </div>

            <div className="field">
              <label htmlFor="job-deadline">Deadline</label>
              <input
                id="job-deadline"
                type="date"
                className="input"
                value={form.deadline}
                onChange={(e) => setForm({ ...form, deadline: e.target.value })}
              />
            </div>

            <div className="field">
              <label htmlFor="job-skills">Required Skills (comma-separated)</label>
              <input
                id="job-skills"
                className="input"
                value={skillsInput}
                onChange={(e) => setSkillsInput(e.target.value)}
                placeholder="React, TypeScript, REST APIs"
              />
            </div>

            <div className="field form-grid__full">
              <label htmlFor="job-desc">Description *</label>
              <textarea
                id="job-desc"
                className="textarea"
                value={form.description}
                onChange={(e) => setForm({ ...form, description: e.target.value })}
                required
              />
            </div>
          </div>

          <div className="row">
            <button type="submit" className="btn btn--primary" disabled={saveMutation.isPending}>
              {saveMutation.isPending ? 'Saving...' : 'Publish (Open)'}
            </button>
            <button
              type="button"
              className="btn btn--secondary"
              disabled={saveMutation.isPending}
              onClick={() => submitForm('DRAFT')}
            >
              Save Draft
            </button>
          </div>
        </form>
      )}

      {isLoading && <StateBox kind="loading" title="Loading job postings..." />}
      {isError && (
        <StateBox
          kind="error"
          title="Could not load jobs"
          description={formatErrorMessage(error)}
          actionLabel="Retry"
          onAction={() => refetch()}
        />
      )}
      {!isLoading && !isError && jobs.length === 0 && <StateBox kind="empty" title="No jobs created yet" />}

      {jobs.length > 0 && (
        <div className="card table-wrap">
          <table className="table">
            <thead>
              <tr>
                <th>Title</th>
                <th>Type</th>
                <th>Openings</th>
                <th>Deadline</th>
                <th>Status</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              {jobs.map((job) => (
                <tr key={job.id}>
                  <td>
                    <strong>{job.title}</strong>
                    <div className="muted-note">{job.department}</div>
                  </td>
                  <td>{formatJobType(job.type)}</td>
                  <td>{job.openings}</td>
                  <td>{formatDate(job.deadline)}</td>
                  <td>
                    <StatusBadge value={job.status} />
                  </td>
                  <td>
                    <div className="row">
                      <button type="button" className="btn btn--secondary btn--sm" onClick={() => openEdit(job)}>
                        Edit
                      </button>
                      {job.status === 'OPEN' && (
                        <button
                          type="button"
                          className="btn btn--secondary btn--sm"
                          onClick={() => closeMutation.mutate(job)}
                        >
                          Close
                        </button>
                      )}
                      <button
                        type="button"
                        className="btn btn--secondary btn--sm"
                        onClick={() => {
                          if (window.confirm(`Archive "${job.title}"?`)) {
                            archiveMutation.mutate(job.id);
                          }
                        }}
                      >
                        Archive
                      </button>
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
