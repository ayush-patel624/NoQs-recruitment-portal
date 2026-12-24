import { api } from './client';
import type {
  CreateSlotsRequest,
  CreateSlotsResponse,
  Interview,
  InterviewStatus,
  Interviewer,
  InviteInterviewerRequest,
  PageResponse,
  Slot,
  UpdateInterviewerRequest,
} from '../types/api';

export function listInterviewers(token: string, page = 0, size = 50): Promise<PageResponse<Interviewer>> {
  return api<PageResponse<Interviewer>>(`/interviewers?page=${page}&size=${size}`, {}, token);
}

export function inviteInterviewer(
  payload: InviteInterviewerRequest,
  token: string,
): Promise<Interviewer> {
  return api<Interviewer>('/interviewers', { method: 'POST', body: JSON.stringify(payload) }, token);
}

export function updateInterviewer(
  id: string,
  payload: UpdateInterviewerRequest,
  token: string,
): Promise<Interviewer> {
  return api<Interviewer>(
    `/interviewers/${id}`,
    { method: 'PATCH', body: JSON.stringify(payload) },
    token,
  );
}

export function resendInterviewerInvite(id: string, token: string): Promise<void> {
  return api<void>(`/interviewers/${id}/invite`, { method: 'POST' }, token);
}

export function createSlots(payload: CreateSlotsRequest, token: string): Promise<CreateSlotsResponse> {
  return api<CreateSlotsResponse>('/slots', { method: 'POST', body: JSON.stringify(payload) }, token);
}

export function listSlots(
  token: string,
  filter: { from?: string; to?: string; interviewerId?: string } = {},
): Promise<Slot[]> {
  const params = new URLSearchParams();
  if (filter.from) params.set('from', filter.from);
  if (filter.to) params.set('to', filter.to);
  if (filter.interviewerId) params.set('interviewerId', filter.interviewerId);
  const qs = params.toString();
  return api<Slot[]>(`/slots${qs ? `?${qs}` : ''}`, {}, token);
}

export function deleteSlot(id: string, token: string): Promise<void> {
  return api<void>(`/slots/${id}`, { method: 'DELETE' }, token);
}

export function listApplicationSlots(applicationId: string, token: string): Promise<Slot[]> {
  return api<Slot[]>(`/applications/${applicationId}/slots`, {}, token);
}

export function bookInterview(
  applicationId: string,
  slotId: string,
  token: string,
): Promise<Interview> {
  return api<Interview>(
    '/interviews',
    { method: 'POST', body: JSON.stringify({ applicationId, slotId }) },
    token,
  );
}

export function listInterviews(
  token: string,
  filter: { status?: InterviewStatus | ''; from?: string; to?: string; page?: number; size?: number } = {},
): Promise<PageResponse<Interview>> {
  const params = new URLSearchParams();
  if (filter.status) params.set('status', filter.status);
  if (filter.from) params.set('from', filter.from);
  if (filter.to) params.set('to', filter.to);
  if (filter.page !== undefined) params.set('page', String(filter.page));
  if (filter.size !== undefined) params.set('size', String(filter.size));
  const qs = params.toString();
  return api<PageResponse<Interview>>(`/interviews${qs ? `?${qs}` : ''}`, {}, token);
}

export function getInterview(id: string, token: string): Promise<Interview> {
  return api<Interview>(`/interviews/${id}`, {}, token);
}

export function updateMeetingLink(id: string, meetingLink: string, token: string): Promise<Interview> {
  return api<Interview>(
    `/interviews/${id}`,
    { method: 'PATCH', body: JSON.stringify({ meetingLink }) },
    token,
  );
}

export function rescheduleInterview(id: string, slotId: string, token: string): Promise<Interview> {
  return api<Interview>(
    `/interviews/${id}/reschedule`,
    { method: 'POST', body: JSON.stringify({ slotId }) },
    token,
  );
}

export function cancelInterview(id: string, reason: string, token: string): Promise<Interview> {
  return api<Interview>(
    `/interviews/${id}/cancel`,
    { method: 'POST', body: JSON.stringify({ reason: reason || undefined }) },
    token,
  );
}

export function completeInterview(id: string, token: string): Promise<Interview> {
  return api<Interview>(`/interviews/${id}/complete`, { method: 'POST' }, token);
}
