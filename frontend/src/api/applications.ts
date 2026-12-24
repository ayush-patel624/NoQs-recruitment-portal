import { api, apiBlob } from './client';
import type {
  Application,
  ApplicationAnalysis,
  ApplicationStatus,
  AssignmentResponse,
  PageResponse,
  SubmitApplicationData,
} from '../types/api';

export function submitApplication(
  data: SubmitApplicationData,
  resume: File,
  token: string,
): Promise<Application> {
  const form = new FormData();
  form.append('data', new Blob([JSON.stringify(data)], { type: 'application/json' }));
  form.append('resume', resume);
  return api<Application>('/applications', { method: 'POST', body: form }, token);
}

export function listMyApplications(token: string, page = 0, size = 20): Promise<PageResponse<Application>> {
  return api<PageResponse<Application>>(`/applications/my?page=${page}&size=${size}`, {}, token);
}

export interface ApplicationFilter {
  q?: string;
  jobId?: string;
  status?: ApplicationStatus | '';
  from?: string;
  to?: string;
  page?: number;
  size?: number;
}

export function listApplications(
  filter: ApplicationFilter,
  token: string,
): Promise<PageResponse<Application>> {
  const params = new URLSearchParams();
  if (filter.q?.trim()) params.set('q', filter.q.trim());
  if (filter.jobId) params.set('jobId', filter.jobId);
  if (filter.status) params.set('status', filter.status);
  if (filter.from) params.set('from', filter.from);
  if (filter.to) params.set('to', filter.to);
  if (filter.page !== undefined) params.set('page', String(filter.page));
  if (filter.size !== undefined) params.set('size', String(filter.size));
  const qs = params.toString();
  return api<PageResponse<Application>>(`/applications${qs ? `?${qs}` : ''}`, {}, token);
}

export function getApplication(id: string, token: string): Promise<Application> {
  return api<Application>(`/applications/${id}`, {}, token);
}

export function withdrawApplication(id: string, token: string): Promise<Application> {
  return api<Application>(`/applications/${id}/withdraw`, { method: 'POST' }, token);
}

export function updateApplicationStatus(
  id: string,
  status: ApplicationStatus,
  version: number,
  token: string,
): Promise<Application> {
  return api<Application>(
    `/applications/${id}/status`,
    { method: 'PATCH', body: JSON.stringify({ status, version }) },
    token,
  );
}

export function getAnalysis(id: string, token: string): Promise<ApplicationAnalysis> {
  return api<ApplicationAnalysis>(`/applications/${id}/analysis`, {}, token);
}

export function rerunAnalysis(id: string, token: string): Promise<{ state: string }> {
  return api<{ state: string }>(`/applications/${id}/analysis`, { method: 'POST' }, token);
}

export function assignInterviewer(
  applicationId: string,
  interviewerId: string,
  roundNo: number,
  token: string,
): Promise<AssignmentResponse> {
  return api<AssignmentResponse>(
    `/applications/${applicationId}/assignments`,
    { method: 'POST', body: JSON.stringify({ interviewerId, roundNo }) },
    token,
  );
}

export function removeAssignment(assignmentId: string, token: string): Promise<void> {
  return api<void>(`/assignments/${assignmentId}`, { method: 'DELETE' }, token);
}

export async function downloadResume(
  applicationId: string,
  token: string,
  fallbackName = 'resume.pdf',
): Promise<void> {
  const { blob, fileName } = await apiBlob(`/applications/${applicationId}/resume`, token);
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.download = fileName ?? fallbackName;
  document.body.appendChild(link);
  link.click();
  link.remove();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}
