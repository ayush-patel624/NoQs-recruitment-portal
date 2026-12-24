import {
  MOCK_ACCOUNTS,
  MOCK_ANALYSES,
  MOCK_APPLICATIONS,
  MOCK_FEEDBACK,
  MOCK_INTERVIEWERS,
  MOCK_INTERVIEWS,
  MOCK_JOBS,
  MOCK_QUESTIONS,
  MOCK_SLOTS,
  type MockAccount,
} from './data';
import type {
  AnalyticsBucket,
  ApiError,
  Application,
  ApplicationAnalysis,
  ApplicationStatus,
  AssignmentResponse,
  AuthUser,
  CreateSlotsRequest,
  CreateSlotsResponse,
  Feedback,
  Interview,
  InterviewAnalyticsResponse,
  Interviewer,
  InviteInterviewerRequest,
  Job,
  JobPayload,
  LoginRequest,
  LoginResponse,
  OverviewResponse,
  PageResponse,
  Question,
  QuestionCategory,
  RegisterRequest,
  RegisterResponse,
  Slot,
  SubmitApplicationData,
  UpdateInterviewerRequest,
  UpdateProfileRequest,
} from '../types/api';

const STATE_KEY = 'hireflow_mock_state_v5';

interface MockState {
  accounts: MockAccount[];
  interviewers: Interviewer[];
  jobs: Job[];
  applications: Application[];
  analyses: Record<string, ApplicationAnalysis>;
  slots: Slot[];
  interviews: Interview[];
  questions: Record<string, Question[]>;
  feedback: Record<string, Feedback>;
}

function defaultState(): MockState {
  return structuredClone({
    accounts: MOCK_ACCOUNTS,
    interviewers: MOCK_INTERVIEWERS,
    jobs: MOCK_JOBS,
    applications: MOCK_APPLICATIONS,
    analyses: MOCK_ANALYSES,
    slots: MOCK_SLOTS,
    interviews: MOCK_INTERVIEWS,
    questions: MOCK_QUESTIONS,
    feedback: MOCK_FEEDBACK,
  });
}

function loadState(): MockState {
  try {
    const raw = localStorage.getItem(STATE_KEY);
    if (!raw) return defaultState();
    const parsed = JSON.parse(raw) as MockState;
    return parsed?.jobs ? parsed : defaultState();
  } catch {
    return defaultState();
  }
}

function saveState(state: MockState) {
  localStorage.setItem(STATE_KEY, JSON.stringify(state));
}

function toPublicUser(account: MockAccount): AuthUser {
  const { password: _password, ...user } = account;
  return user;
}

function throwApiError(status: number, code: string, title: string): never {
  const err: ApiError = { status, code, title, message: title };
  throw err;
}

function delay(ms = 140) {
  return new Promise((resolve) => setTimeout(resolve, ms));
}

function requireUser(state: MockState, token?: string): MockAccount {
  if (!token || !token.startsWith('mock-token:')) {
    throwApiError(401, 'UNAUTHENTICATED', 'Authentication required');
  }
  const id = token.slice('mock-token:'.length);
  const account = state.accounts.find((a) => a.id === id);
  if (!account) {
    throwApiError(401, 'UNAUTHENTICATED', 'Invalid session');
  }
  return account;
}

function requireRole(state: MockState, token: string | undefined, roles: Array<'HR' | 'INT' | 'CAN'>): MockAccount {
  const user = requireUser(state, token);
  if (!roles.includes(user.role)) {
    throwApiError(403, 'FORBIDDEN', 'You do not have permission for this action');
  }
  return user;
}

async function parseBody(init: RequestInit): Promise<Record<string, unknown> | FormData | undefined> {
  if (init.body instanceof FormData) return init.body;
  if (typeof init.body === 'string' && init.body.length > 0) {
    return JSON.parse(init.body) as Record<string, unknown>;
  }
  return undefined;
}

export async function handleMockRequest<T>(
  path: string,
  init: RequestInit = {},
  token?: string,
): Promise<T> {
  await delay();
  const state = loadState();
  const method = (init.method ?? 'GET').toUpperCase();
  const [pathname, queryString = ''] = path.split('?');
  const params = new URLSearchParams(queryString);
  const rawBody = await parseBody(init);
  const body = rawBody instanceof FormData ? undefined : rawBody;

  if (pathname === '/auth/login' && method === 'POST') {
    const payload = body as unknown as LoginRequest;
    const email = (payload?.email ?? '').trim().toLowerCase();
    const account = state.accounts.find(
      (a) => a.email?.toLowerCase() === email && a.password === payload?.password,
    );
    if (!account) throwApiError(401, 'BAD_CREDENTIALS', 'Invalid email or password');
    const res: LoginResponse = {
      accessToken: `mock-token:${account.id}`,
      expiresIn: 3600,
      user: toPublicUser(account),
    };
    return res as T;
  }

  if (pathname === '/auth/register' && method === 'POST') {
    const payload = body as unknown as RegisterRequest;
    const name = (payload?.name ?? '').trim();
    const email = (payload?.email ?? '').trim().toLowerCase();
    const password = payload?.password ?? '';
    if (!name || !email || password.length < 10) {
      throwApiError(400, 'VALIDATION_FAILED', 'Name, email, and password (min 10 chars) are required');
    }
    if (state.accounts.some((a) => a.email?.toLowerCase() === email)) {
      throwApiError(409, 'EMAIL_TAKEN', 'An account with this email already exists');
    }
    const created: MockAccount = {
      id: crypto.randomUUID(),
      name,
      email,
      password,
      role: 'CAN',
      profile: {},
    };
    state.accounts.push(created);
    saveState(state);
    return { id: created.id, email: created.email! } as RegisterResponse as T;
  }

  if (
    (pathname === '/auth/forgot-password' ||
      pathname === '/auth/set-password' ||
      pathname === '/auth/verify-email' ||
      pathname === '/auth/logout') &&
    method === 'POST'
  ) {
    return undefined as T;
  }

  if (pathname === '/auth/me' && method === 'GET') {
    return toPublicUser(requireUser(state, token)) as T;
  }

  if (pathname === '/auth/me' && method === 'PATCH') {
    const user = requireUser(state, token);
    const payload = body as unknown as UpdateProfileRequest;
    if (payload.name?.trim()) user.name = payload.name.trim();
    user.profile = {
      ...user.profile,
      phone: payload.phone ?? user.profile?.phone,
      linkedinUrl: payload.linkedinUrl ?? user.profile?.linkedinUrl,
      portfolioUrl: payload.portfolioUrl ?? user.profile?.portfolioUrl,
      designation: payload.designation ?? user.profile?.designation,
      expertise: payload.expertise ?? user.profile?.expertise,
    };
    saveState(state);
    return toPublicUser(user) as T;
  }

  if (pathname === '/jobs' && method === 'GET') {
    const title = (params.get('title') ?? '').trim().toLowerCase();
    const department = (params.get('department') ?? '').trim().toLowerCase();
    const type = (params.get('type') ?? '').trim().toUpperCase();
    const status = (params.get('status') ?? '').trim().toUpperCase();
    const page = Number(params.get('page') ?? '0');
    const size = Number(params.get('size') ?? '20');

    const filtered = state.jobs.filter((job) => {
      if (title) {
        const hay = `${job.title} ${job.description} ${job.requiredSkills.join(' ')}`.toLowerCase();
        if (!hay.includes(title)) return false;
      }
      if (department && job.department.toLowerCase() !== department) return false;
      if (type && job.type !== type) return false;
      if (status) {
        if (job.status !== status) return false;
      } else if (job.status === 'ARCHIVED') {
        return false;
      }
      return true;
    });

    const start = page * size;
    const res: PageResponse<Job> = {
      items: filtered.slice(start, start + size),
      page,
      size,
      total: filtered.length,
    };
    return res as T;
  }

  if (pathname === '/jobs' && method === 'POST') {
    requireRole(state, token, ['HR']);
    const payload = body as unknown as JobPayload;
    const created: Job = { id: crypto.randomUUID(), ...payload };
    state.jobs.unshift(created);
    saveState(state);
    return created as T;
  }

  if (pathname.startsWith('/jobs/') && method === 'GET') {
    const id = pathname.slice('/jobs/'.length);
    const job = state.jobs.find((j) => j.id === id);
    if (!job) throwApiError(404, 'NOT_FOUND', 'Job not found');
    return job as T;
  }

  if (pathname.startsWith('/jobs/') && method === 'PUT') {
    requireRole(state, token, ['HR']);
    const id = pathname.slice('/jobs/'.length);
    const idx = state.jobs.findIndex((j) => j.id === id);
    if (idx === -1) throwApiError(404, 'NOT_FOUND', 'Job not found');
    const payload = body as unknown as JobPayload;
    state.jobs[idx] = { id, ...payload };
    saveState(state);
    return state.jobs[idx] as T;
  }

  if (pathname.startsWith('/jobs/') && method === 'DELETE') {
    requireRole(state, token, ['HR']);
    const id = pathname.slice('/jobs/'.length);
    const job = state.jobs.find((j) => j.id === id);
    if (!job) throwApiError(404, 'NOT_FOUND', 'Job not found');
    job.status = 'ARCHIVED';
    saveState(state);
    return undefined as T;
  }

  if (pathname === '/applications' && method === 'POST') {
    const candidate = requireRole(state, token, ['CAN']);
    if (!(rawBody instanceof FormData)) {
      throwApiError(400, 'VALIDATION_FAILED', 'Multipart form data required');
    }
    const dataPart = rawBody.get('data');
    const resumePart = rawBody.get('resume');
    if (!(dataPart instanceof Blob) || !(resumePart instanceof File)) {
      throwApiError(400, 'VALIDATION_FAILED', 'Application details and resume file are required');
    }
    const data = JSON.parse(await dataPart.text()) as SubmitApplicationData;
    const job = state.jobs.find((j) => j.id === data.jobId);
    if (!job || job.status !== 'OPEN') {
      throwApiError(409, 'JOB_CLOSED', 'This job is no longer accepting applications');
    }
    const duplicate = state.applications.some(
      (a) => a.job.id === job.id && a.candidate.id === candidate.id && a.status !== 'WITHDRAWN',
    );
    if (duplicate) {
      throwApiError(409, 'DUPLICATE_APPLICATION', 'You have already applied for this job');
    }

    const appId = crypto.randomUUID();
    const created: Application = {
      id: appId,
      job: { id: job.id, title: job.title },
      candidate: { id: candidate.id, name: candidate.name, email: candidate.email ?? '' },
      phone: data.phone,
      linkedinUrl: data.linkedinUrl,
      portfolioUrl: data.portfolioUrl,
      additionalInfo: data.additionalInfo,
      resumeFileName: resumePart.name,
      status: 'APPLIED',
      version: 0,
      createdAt: new Date().toISOString(),
      matchScore: 76,
    };
    state.applications.unshift(created);
    state.analyses[appId] = {
      state: 'DONE',
      matchScore: 76,
      matchedSkills: job.requiredSkills.slice(0, Math.max(1, job.requiredSkills.length - 1)),
      missingSkills: job.requiredSkills.slice(-1),
      education: [job.education],
      projects: ['Uploaded resume project summary'],
      certifications: [],
      experienceSummary: 'Extracted from uploaded resume',
      summary: `Candidate matches core skills for ${job.title}.`,
      recommendation: 'REVIEW',
    };
    saveState(state);
    return created as T;
  }

  if (pathname === '/applications/my' && method === 'GET') {
    const candidate = requireRole(state, token, ['CAN']);
    const mine = state.applications.filter((a) => a.candidate.id === candidate.id);
    return { items: mine, page: 0, size: 20, total: mine.length } as T;
  }

  if (pathname === '/applications' && method === 'GET') {
    const caller = requireRole(state, token, ['HR', 'INT']);
    const q = (params.get('q') ?? '').trim().toLowerCase();
    const jobId = params.get('jobId') ?? '';
    const status = params.get('status') ?? '';

    const items = state.applications.filter((app) => {
      if (caller.role === 'INT' && app.assignedInterviewer?.id !== caller.id) return false;
      if (jobId && app.job.id !== jobId) return false;
      if (status && app.status !== status) return false;
      if (q) {
        const hay = `${app.candidate.name} ${app.candidate.email} ${app.job.title}`.toLowerCase();
        if (!hay.includes(q)) return false;
      }
      return true;
    });
    return { items, page: 0, size: 50, total: items.length } as T;
  }

  if (pathname.match(/^\/applications\/[^/]+$/) && method === 'GET') {
    const caller = requireUser(state, token);
    const id = pathname.split('/')[2];
    const app = state.applications.find((a) => a.id === id);
    if (!app) throwApiError(404, 'NOT_FOUND', 'Application not found');
    if (caller.role === 'CAN' && app.candidate.id !== caller.id) {
      throwApiError(403, 'FORBIDDEN', 'Access denied');
    }
    if (caller.role === 'INT' && app.assignedInterviewer?.id !== caller.id) {
      throwApiError(403, 'FORBIDDEN', 'Not assigned to this candidate');
    }
    return app as T;
  }

  if (pathname.match(/^\/applications\/[^/]+\/resume$/) && method === 'GET') {
    const caller = requireUser(state, token);
    const id = pathname.split('/')[2];
    const app = state.applications.find((a) => a.id === id);
    if (!app) throwApiError(404, 'NOT_FOUND', 'Application not found');
    if (caller.role === 'CAN' && app.candidate.id !== caller.id) {
      throwApiError(403, 'FORBIDDEN', 'Access denied');
    }
    if (caller.role === 'INT' && app.assignedInterviewer?.id !== caller.id) {
      throwApiError(403, 'FORBIDDEN', 'Not assigned to this candidate');
    }
    const content = `Mock Resume for ${app.candidate.name}\nRole: ${app.job.title}\nFile: ${app.resumeFileName ?? 'resume.pdf'}`;
    return new Blob([content], { type: 'text/plain' }) as T;
  }

  if (pathname.match(/^\/applications\/[^/]+\/withdraw$/) && method === 'POST') {
    const candidate = requireRole(state, token, ['CAN']);
    const id = pathname.split('/')[2];
    const app = state.applications.find((a) => a.id === id);
    if (!app || app.candidate.id !== candidate.id) throwApiError(404, 'NOT_FOUND', 'Application not found');
    if (app.status === 'WITHDRAWN' || app.status === 'REJECTED' || app.status === 'SELECTED') {
      throwApiError(409, 'INVALID_TRANSITION', 'Cannot withdraw this application');
    }
    app.status = 'WITHDRAWN';
    app.version += 1;
    saveState(state);
    return app as T;
  }

  if (pathname.match(/^\/applications\/[^/]+\/status$/) && method === 'PATCH') {
    requireRole(state, token, ['HR']);
    const id = pathname.split('/')[2];
    const app = state.applications.find((a) => a.id === id);
    if (!app) throwApiError(404, 'NOT_FOUND', 'Application not found');
    const nextStatus = body?.status as ApplicationStatus;
    app.status = nextStatus;
    app.version += 1;
    saveState(state);
    return app as T;
  }

  if (pathname.match(/^\/applications\/[^/]+\/analysis$/) && method === 'GET') {
    requireRole(state, token, ['HR']);
    const id = pathname.split('/')[2];
    const analysis = state.analyses[id];
    if (!analysis) throwApiError(404, 'NOT_FOUND', 'Analysis not available yet');
    return analysis as T;
  }

  if (pathname.match(/^\/applications\/[^/]+\/analysis$/) && method === 'POST') {
    requireRole(state, token, ['HR']);
    const id = pathname.split('/')[2];
    if (!state.analyses[id]) {
      state.analyses[id] = {
        state: 'DONE',
        matchScore: 80,
        matchedSkills: ['Java', 'SQL'],
        missingSkills: ['Docker'],
        education: ['Engineering Graduate'],
        projects: ['Academic Software Project'],
        certifications: [],
        experienceSummary: 'Re-analyzed resume summary',
        summary: 'AI screening completed.',
        recommendation: 'REVIEW',
      };
      saveState(state);
    }
    return { state: 'DONE' } as T;
  }

  if (pathname.match(/^\/applications\/[^/]+\/assignments$/) && method === 'POST') {
    requireRole(state, token, ['HR']);
    const id = pathname.split('/')[2];
    const app = state.applications.find((a) => a.id === id);
    if (!app) throwApiError(404, 'NOT_FOUND', 'Application not found');
    const interviewerId = String(body?.interviewerId ?? '');
    const roundNo = Number(body?.roundNo ?? 1);
    const interviewer = state.interviewers.find((i) => i.id === interviewerId);
    if (!interviewer || interviewer.status !== 'ACTIVE') {
      throwApiError(409, 'POLICY_VIOLATION', 'Interviewer must be active');
    }
    app.assignedInterviewer = { id: interviewer.id, name: interviewer.name, roundNo };
    if (app.status === 'APPLIED' || app.status === 'UNDER_REVIEW') {
      app.status = 'SHORTLISTED';
    }
    app.version += 1;
    saveState(state);
    const res: AssignmentResponse = { id: crypto.randomUUID(), interviewerId: interviewer.id, roundNo };
    return res as T;
  }

  if (pathname === '/interviewers' && method === 'GET') {
    requireRole(state, token, ['HR']);
    return {
      items: state.interviewers,
      page: 0,
      size: 50,
      total: state.interviewers.length,
    } as T;
  }

  if (pathname === '/interviewers' && method === 'POST') {
    requireRole(state, token, ['HR']);
    const payload = body as unknown as InviteInterviewerRequest;
    const email = (payload.email ?? '').trim().toLowerCase();
    if (state.accounts.some((a) => a.email?.toLowerCase() === email)) {
      throwApiError(409, 'EMAIL_TAKEN', 'An account with this email already exists');
    }
    const id = crypto.randomUUID();
    const created: Interviewer = {
      id,
      name: payload.name.trim(),
      email,
      designation: payload.designation.trim(),
      expertise: payload.expertise ?? [],
      status: 'ACTIVE',
    };
    state.interviewers.push(created);
    state.accounts.push({
      id,
      name: created.name,
      email: created.email,
      password: 'Password@123',
      role: 'INT',
      profile: { designation: created.designation, expertise: created.expertise },
    });
    saveState(state);
    return created as T;
  }

  if (pathname.match(/^\/interviewers\/[^/]+\/invite$/) && method === 'POST') {
    requireRole(state, token, ['HR']);
    const id = pathname.split('/')[2];
    const interviewer = state.interviewers.find((i) => i.id === id);
    if (!interviewer) throwApiError(404, 'NOT_FOUND', 'Interviewer not found');
    return undefined as T;
  }

  if (pathname.startsWith('/interviewers/') && method === 'PATCH') {
    requireRole(state, token, ['HR']);
    const id = pathname.slice('/interviewers/'.length);
    const interviewer = state.interviewers.find((i) => i.id === id);
    if (!interviewer) throwApiError(404, 'NOT_FOUND', 'Interviewer not found');
    const payload = body as unknown as UpdateInterviewerRequest;
    if (payload.designation !== undefined) interviewer.designation = payload.designation;
    if (payload.expertise !== undefined) interviewer.expertise = payload.expertise;
    if (payload.status !== undefined) interviewer.status = payload.status;
    saveState(state);
    return interviewer as T;
  }

  if (pathname === '/slots' && method === 'POST') {
    const interviewer = requireRole(state, token, ['INT']);
    const payload = body as unknown as CreateSlotsRequest;
    const createdSlots: Slot[] = [];
    const durationMs = payload.durationMinutes * 60_000;

    for (const win of payload.windows) {
      let cursor = new Date(win.startAt).getTime();
      const end = new Date(win.endAt).getTime();
      while (cursor + durationMs <= end) {
        const startAt = new Date(cursor).toISOString();
        const endAt = new Date(cursor + durationMs).toISOString();
        const overlaps = state.slots.some(
          (s) =>
            s.interviewerId === interviewer.id &&
            s.status !== 'REMOVED' &&
            new Date(s.startAt).getTime() < cursor + durationMs &&
            new Date(s.endAt).getTime() > cursor,
        );
        if (overlaps) {
          throwApiError(409, 'SLOT_OVERLAP', 'One or more slots overlap with existing slots');
        }
        const slot: Slot = {
          id: crypto.randomUUID(),
          interviewerId: interviewer.id,
          startAt,
          endAt,
          status: 'OPEN',
        };
        createdSlots.push(slot);
        cursor += durationMs;
      }
    }
    state.slots.push(...createdSlots);
    saveState(state);
    const res: CreateSlotsResponse = { created: createdSlots.length, slots: createdSlots };
    return res as T;
  }

  if (pathname === '/slots' && method === 'GET') {
    const caller = requireRole(state, token, ['INT', 'HR']);
    const filterInterviewerId = params.get('interviewerId');
    const items = state.slots
      .filter((s) => s.status !== 'REMOVED')
      .filter((s) => (caller.role === 'INT' ? s.interviewerId === caller.id : true))
      .filter((s) => (filterInterviewerId ? s.interviewerId === filterInterviewerId : true))
      .sort((a, b) => new Date(a.startAt).getTime() - new Date(b.startAt).getTime());
    return items as T;
  }

  if (pathname.startsWith('/slots/') && method === 'DELETE') {
    const interviewer = requireRole(state, token, ['INT']);
    const id = pathname.slice('/slots/'.length);
    const slot = state.slots.find((s) => s.id === id && s.interviewerId === interviewer.id);
    if (!slot) throwApiError(404, 'NOT_FOUND', 'Slot not found');
    if (slot.status === 'BOOKED') {
      throwApiError(409, 'SLOT_BOOKED', 'Cannot delete a booked slot');
    }
    slot.status = 'REMOVED';
    saveState(state);
    return undefined as T;
  }

  if (pathname.match(/^\/applications\/[^/]+\/slots$/) && method === 'GET') {
    const candidate = requireRole(state, token, ['CAN']);
    const id = pathname.split('/')[2];
    const app = state.applications.find((a) => a.id === id && a.candidate.id === candidate.id);
    if (!app) throwApiError(404, 'NOT_FOUND', 'Application not found');
    if (!app.assignedInterviewer) return [] as T;
    const available = state.slots
      .filter(
        (s) =>
          s.interviewerId === app.assignedInterviewer?.id &&
          s.status === 'OPEN' &&
          new Date(s.startAt).getTime() > Date.now(),
      )
      .sort((a, b) => new Date(a.startAt).getTime() - new Date(b.startAt).getTime());
    return available as T;
  }

  if (pathname === '/interviews' && method === 'POST') {
    const candidate = requireRole(state, token, ['CAN']);
    const applicationId = String(body?.applicationId ?? '');
    const slotId = String(body?.slotId ?? '');
    const app = state.applications.find((a) => a.id === applicationId && a.candidate.id === candidate.id);
    if (!app || !app.assignedInterviewer) {
      throwApiError(409, 'POLICY_VIOLATION', 'Application is not ready for booking');
    }
    const slot = state.slots.find((s) => s.id === slotId);
    if (!slot || slot.status !== 'OPEN') {
      throwApiError(409, 'SLOT_UNAVAILABLE', 'This slot was just taken. Please pick another slot.');
    }
    slot.status = 'BOOKED';
    app.status = 'INTERVIEW_SCHEDULED';
    const durationMinutes = Math.round(
      (new Date(slot.endAt).getTime() - new Date(slot.startAt).getTime()) / 60_000,
    );
    const interview: Interview = {
      id: crypto.randomUUID(),
      applicationId: app.id,
      roundNo: app.assignedInterviewer.roundNo,
      status: 'SCHEDULED',
      candidate: { id: candidate.id, name: candidate.name },
      interviewer: { id: app.assignedInterviewer.id, name: app.assignedInterviewer.name },
      jobTitle: app.job.title,
      startAt: slot.startAt,
      endAt: slot.endAt,
      durationMinutes,
      meetingLink: null,
    };
    state.interviews.unshift(interview);
    saveState(state);
    return interview as T;
  }

  if (pathname === '/interviews' && method === 'GET') {
    const caller = requireUser(state, token);
    const status = params.get('status') ?? '';
    const items = state.interviews.filter((iv) => {
      if (caller.role === 'CAN' && iv.candidate.id !== caller.id) return false;
      if (caller.role === 'INT' && iv.interviewer.id !== caller.id) return false;
      if (status && iv.status !== status) return false;
      return true;
    });
    return { items, page: 0, size: 50, total: items.length } as T;
  }

  if (pathname.match(/^\/interviews\/[^/]+$/) && method === 'GET') {
    const caller = requireUser(state, token);
    const id = pathname.split('/')[2];
    const iv = state.interviews.find((i) => i.id === id);
    if (!iv) throwApiError(404, 'NOT_FOUND', 'Interview not found');
    if (caller.role === 'CAN' && iv.candidate.id !== caller.id) throwApiError(403, 'FORBIDDEN', 'Forbidden');
    if (caller.role === 'INT' && iv.interviewer.id !== caller.id) throwApiError(403, 'FORBIDDEN', 'Forbidden');
    return iv as T;
  }

  if (pathname.match(/^\/interviews\/[^/]+$/) && method === 'PATCH') {
    requireRole(state, token, ['HR', 'INT']);
    const id = pathname.split('/')[2];
    const iv = state.interviews.find((i) => i.id === id);
    if (!iv) throwApiError(404, 'NOT_FOUND', 'Interview not found');
    iv.meetingLink = typeof body?.meetingLink === 'string' ? body.meetingLink.trim() || null : null;
    saveState(state);
    return iv as T;
  }

  if (pathname.match(/^\/interviews\/[^/]+\/reschedule$/) && method === 'POST') {
    const caller = requireRole(state, token, ['CAN', 'HR']);
    const id = pathname.split('/')[2];
    const iv = state.interviews.find((i) => i.id === id);
    if (!iv) throwApiError(404, 'NOT_FOUND', 'Interview not found');
    if (caller.role === 'CAN' && new Date(iv.startAt).getTime() - Date.now() < 24 * 3600_000) {
      throwApiError(409, 'POLICY_VIOLATION', 'Candidates cannot reschedule within 24 hours of interview');
    }
    const newSlot = state.slots.find((s) => s.id === body?.slotId);
    if (!newSlot || newSlot.status !== 'OPEN') {
      throwApiError(409, 'SLOT_UNAVAILABLE', 'Selected slot is no longer available');
    }
    const oldSlot = state.slots.find(
      (s) => s.interviewerId === iv.interviewer.id && s.startAt === iv.startAt,
    );
    if (oldSlot) oldSlot.status = 'OPEN';
    newSlot.status = 'BOOKED';
    iv.startAt = newSlot.startAt;
    iv.endAt = newSlot.endAt;
    iv.durationMinutes = Math.round(
      (new Date(newSlot.endAt).getTime() - new Date(newSlot.startAt).getTime()) / 60_000,
    );
    saveState(state);
    return iv as T;
  }

  if (pathname.match(/^\/interviews\/[^/]+\/cancel$/) && method === 'POST') {
    const caller = requireRole(state, token, ['CAN', 'HR']);
    const id = pathname.split('/')[2];
    const iv = state.interviews.find((i) => i.id === id);
    if (!iv) throwApiError(404, 'NOT_FOUND', 'Interview not found');
    if (caller.role === 'CAN' && new Date(iv.startAt).getTime() - Date.now() < 24 * 3600_000) {
      throwApiError(409, 'POLICY_VIOLATION', 'Candidates cannot cancel within 24 hours of interview');
    }
    iv.status = 'CANCELLED';
    const oldSlot = state.slots.find(
      (s) => s.interviewerId === iv.interviewer.id && s.startAt === iv.startAt,
    );
    if (oldSlot) oldSlot.status = 'OPEN';
    const app = state.applications.find((a) => a.id === iv.applicationId);
    if (app) app.status = 'SHORTLISTED';
    saveState(state);
    return iv as T;
  }

  if (pathname.match(/^\/interviews\/[^/]+\/complete$/) && method === 'POST') {
    requireRole(state, token, ['INT']);
    const id = pathname.split('/')[2];
    const iv = state.interviews.find((i) => i.id === id);
    if (!iv) throwApiError(404, 'NOT_FOUND', 'Interview not found');
    iv.status = 'COMPLETED';
    const app = state.applications.find((a) => a.id === iv.applicationId);
    if (app) app.status = 'INTERVIEW_COMPLETED';
    saveState(state);
    return iv as T;
  }

  if (pathname.match(/^\/interviews\/[^/]+\/questions$/) && method === 'GET') {
    requireRole(state, token, ['INT']);
    const id = pathname.split('/')[2];
    return (state.questions[id] ?? []) as T;
  }

  if (pathname.match(/^\/interviews\/[^/]+\/questions$/) && method === 'POST') {
    requireRole(state, token, ['INT']);
    const id = pathname.split('/')[2];
    const question: Question = {
      id: crypto.randomUUID(),
      category: (body?.category as QuestionCategory) ?? 'TECHNICAL',
      text: String(body?.text ?? '').trim(),
      source: 'MANUAL',
      completed: false,
    };
    state.questions[id] = [...(state.questions[id] ?? []), question];
    saveState(state);
    return question as T;
  }

  if (pathname.match(/^\/interviews\/[^/]+\/questions\/generate$/) && method === 'POST') {
    requireRole(state, token, ['INT']);
    const id = pathname.split('/')[2];
    const iv = state.interviews.find((i) => i.id === id);
    const existing = (state.questions[id] ?? []).filter((q) => q.source === 'MANUAL' || q.completed);
    const generated: Question[] = [
      {
        id: crypto.randomUUID(),
        category: 'TECHNICAL',
        text: `Walk through core architecture patterns relevant to ${iv?.jobTitle ?? 'this role'}.`,
        source: 'AI',
        completed: false,
      },
      {
        id: crypto.randomUUID(),
        category: 'EXPERIENCE',
        text: `Tell me about the toughest bug you debugged recently in your ${iv?.jobTitle ?? ''} projects.`,
        source: 'AI',
        completed: false,
      },
      {
        id: crypto.randomUUID(),
        category: 'BEHAVIOURAL',
        text: 'How do you handle tight deadlines when requirements change mid-sprint?',
        source: 'AI',
        completed: false,
      },
    ];
    state.questions[id] = [...existing, ...generated];
    saveState(state);
    return state.questions[id] as T;
  }

  if (pathname.match(/^\/questions\/[^/]+$/) && method === 'PATCH') {
    requireRole(state, token, ['INT']);
    const qid = pathname.split('/')[2];
    for (const list of Object.values(state.questions)) {
      const q = list.find((item) => item.id === qid);
      if (q) {
        q.completed = Boolean(body?.completed);
        saveState(state);
        return q as T;
      }
    }
    throwApiError(404, 'NOT_FOUND', 'Question not found');
  }

  if (pathname.match(/^\/interviews\/[^/]+\/feedback$/) && method === 'POST') {
    requireRole(state, token, ['INT']);
    const id = pathname.split('/')[2];
    const iv = state.interviews.find((i) => i.id === id);
    if (!iv) throwApiError(404, 'NOT_FOUND', 'Interview not found');
    if (iv.status !== 'COMPLETED') {
      throwApiError(409, 'INVALID_TRANSITION', 'Complete the interview before submitting feedback');
    }
    if (state.feedback[id]) {
      throwApiError(409, 'ALREADY_SUBMITTED', 'Feedback has already been submitted');
    }
    const fb = body as unknown as Feedback;
    state.feedback[id] = fb;
    saveState(state);
    return fb as T;
  }

  if (pathname.match(/^\/interviews\/[^/]+\/feedback$/) && method === 'GET') {
    requireRole(state, token, ['HR', 'INT']);
    const id = pathname.split('/')[2];
    const fb = state.feedback[id];
    if (!fb) throwApiError(404, 'NOT_FOUND', 'Feedback not submitted yet');
    return fb as T;
  }

  if (pathname === '/analytics/overview' && method === 'GET') {
    requireRole(state, token, ['HR']);
    const totalApplications = state.applications.length;
    const activeJobs = state.jobs.filter((j) => j.status === 'OPEN').length;
    const shortlisted = state.applications.filter((a) =>
      ['SHORTLISTED', 'INTERVIEW_SCHEDULED', 'INTERVIEW_COMPLETED', 'SELECTED'].includes(a.status),
    ).length;
    const rejected = state.applications.filter((a) => a.status === 'REJECTED').length;
    const selected = state.applications.filter((a) => a.status === 'SELECTED').length;
    const pendingInterviews = state.interviews.filter((i) => i.status === 'SCHEDULED').length;
    const completedInterviews = state.interviews.filter((i) => i.status === 'COMPLETED').length;
    const conversionRate = totalApplications ? Number(((shortlisted / totalApplications) * 100).toFixed(1)) : 0;

    const res: OverviewResponse = {
      totalApplications,
      activeJobs,
      shortlisted,
      rejected,
      pendingInterviews,
      completedInterviews,
      selected,
      conversionRate,
    };
    return res as T;
  }

  if (pathname === '/analytics/applications' && method === 'GET') {
    requireRole(state, token, ['HR']);
    const groupBy = params.get('groupBy') ?? 'status';
    const counts = new Map<string, number>();

    for (const app of state.applications) {
      let key: string = app.status;
      if (groupBy === 'job') key = app.job.title;
      else if (groupBy === 'day') key = app.createdAt.slice(0, 10);
      counts.set(key, (counts.get(key) ?? 0) + 1);
    }

    const buckets: AnalyticsBucket[] = Array.from(counts.entries()).map(([key, count]) => ({
      key,
      count,
    }));
    return buckets as T;
  }

  if (pathname === '/analytics/interviews' && method === 'GET') {
    requireRole(state, token, ['HR']);
    const workloadMap = new Map<string, { interviewerId: string; name: string; count: number }>();
    for (const iv of state.interviews) {
      const existing = workloadMap.get(iv.interviewer.id) ?? {
        interviewerId: iv.interviewer.id,
        name: iv.interviewer.name,
        count: 0,
      };
      existing.count += 1;
      workloadMap.set(iv.interviewer.id, existing);
    }
    const res: InterviewAnalyticsResponse = {
      completed: state.interviews.filter((i) => i.status === 'COMPLETED').length,
      pending: state.interviews.filter((i) => i.status === 'SCHEDULED').length,
      cancelled: state.interviews.filter((i) => i.status === 'CANCELLED').length,
      workload: Array.from(workloadMap.values()),
    };
    return res as T;
  }

  throwApiError(404, 'NOT_FOUND', `No mock handler for ${method} ${pathname}`);
}
