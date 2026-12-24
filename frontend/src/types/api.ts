export type Role = 'HR' | 'INT' | 'CAN';

export type JobType = 'INTERNSHIP' | 'FULL_TIME';
export type JobStatus = 'DRAFT' | 'OPEN' | 'CLOSED' | 'ARCHIVED';

export type ApplicationStatus =
  | 'APPLIED'
  | 'UNDER_REVIEW'
  | 'SHORTLISTED'
  | 'REJECTED'
  | 'INTERVIEW_SCHEDULED'
  | 'INTERVIEW_COMPLETED'
  | 'SELECTED'
  | 'WITHDRAWN';

export type SlotStatus = 'OPEN' | 'BOOKED' | 'REMOVED';
export type InterviewStatus = 'SCHEDULED' | 'COMPLETED' | 'CANCELLED';
export type QuestionCategory =
  | 'TECHNICAL'
  | 'PROJECT'
  | 'EXPERIENCE'
  | 'PROBLEM_SOLVING'
  | 'BEHAVIOURAL';
export type QuestionSource = 'AI' | 'MANUAL';
export type Recommendation = 'SELECT' | 'HOLD' | 'REJECT';
export type InterviewerStatus = 'PENDING' | 'ACTIVE' | 'DISABLED';

export interface PageResponse<T> {
  items: T[];
  page: number;
  size: number;
  total: number;
}

export interface ApiError {
  status: number;
  code?: string;
  title?: string;
  message?: string;
  errors?: Array<{ field: string; message: string }>;
}

export interface UserProfile {
  phone?: string;
  linkedinUrl?: string;
  portfolioUrl?: string;
  designation?: string;
  expertise?: string[];
}

export interface AuthUser {
  id: string;
  name: string;
  email?: string;
  role: Role;
  profile?: UserProfile;
}

export interface UpdateProfileRequest {
  name?: string;
  phone?: string;
  linkedinUrl?: string;
  portfolioUrl?: string;
  designation?: string;
  expertise?: string[];
}

export interface LoginResponse {
  accessToken: string;
  expiresIn: number;
  user: AuthUser;
}

export interface RegisterRequest {
  name: string;
  email: string;
  password: string;
}

export interface RegisterResponse {
  id: string;
  email: string;
}

export interface LoginRequest {
  email: string;
  password: string;
}

export interface Job {
  id: string;
  title: string;
  description: string;
  department: string;
  requiredSkills: string[];
  experience: string;
  education: string;
  type: JobType;
  openings: number;
  deadline: string;
  status: JobStatus;
}

export interface JobPayload {
  title: string;
  description: string;
  department: string;
  requiredSkills: string[];
  experience: string;
  education: string;
  type: JobType;
  openings: number;
  deadline: string;
  status: JobStatus;
}

export interface JobQuery {
  title?: string;
  department?: string;
  type?: JobType | '';
  status?: JobStatus | '';
  page?: number;
  size?: number;
}

export interface Application {
  id: string;
  job: { id: string; title: string };
  candidate: { id: string; name: string; email: string };
  phone?: string;
  linkedinUrl?: string;
  portfolioUrl?: string;
  additionalInfo?: string;
  resumeFileName?: string;
  status: ApplicationStatus;
  version: number;
  createdAt: string;
  matchScore?: number;
  assignedInterviewer?: { id: string; name: string; roundNo: number };
}

export interface ApplicationAnalysis {
  state: 'PENDING' | 'RUNNING' | 'DONE' | 'FAILED';
  matchScore?: number;
  matchedSkills?: string[];
  missingSkills?: string[];
  education?: string[];
  projects?: string[];
  certifications?: string[];
  experienceSummary?: string;
  summary?: string;
  recommendation?: string;
  error?: string;
}

export interface SubmitApplicationData {
  jobId: string;
  phone: string;
  linkedinUrl?: string;
  portfolioUrl?: string;
  additionalInfo?: string;
}

export interface Interviewer {
  id: string;
  userId?: string;
  name: string;
  email: string;
  designation: string;
  expertise: string[];
  status: InterviewerStatus;
}

export interface InviteInterviewerRequest {
  name: string;
  email: string;
  designation: string;
  expertise: string[];
}

export interface UpdateInterviewerRequest {
  designation?: string;
  expertise?: string[];
  status?: InterviewerStatus;
}

export interface AssignmentResponse {
  id: string;
  interviewerId: string;
  roundNo: number;
}

export interface Slot {
  id: string;
  interviewerId: string;
  startAt: string;
  endAt: string;
  status: SlotStatus;
}

export interface CreateSlotsRequest {
  windows: Array<{ startAt: string; endAt: string }>;
  durationMinutes: 15 | 30 | 45 | 60;
}

export interface CreateSlotsResponse {
  created: number;
  slots: Slot[];
}

export interface Interview {
  id: string;
  applicationId: string;
  roundNo: number;
  status: InterviewStatus;
  candidate: { id: string; name: string };
  interviewer: { id: string; name: string };
  jobTitle: string;
  startAt: string;
  endAt: string;
  durationMinutes: number;
  meetingLink: string | null;
}

export interface Question {
  id: string;
  category: QuestionCategory;
  text: string;
  source: QuestionSource;
  completed: boolean;
}

export interface Feedback {
  technical: number;
  communication: number;
  problemSolving: number;
  subjectKnowledge: number;
  overall: number;
  strengths: string;
  weaknesses: string;
  recommendation: Recommendation;
  notes: string | null;
}

export interface OverviewResponse {
  totalApplications: number;
  activeJobs: number;
  shortlisted: number;
  rejected: number;
  pendingInterviews: number;
  completedInterviews: number;
  selected: number;
  conversionRate: number;
}

export interface AnalyticsBucket {
  key: string;
  count: number;
}

export interface InterviewAnalyticsResponse {
  completed: number;
  pending: number;
  cancelled: number;
  workload: Array<{ interviewerId: string; name: string; count: number }>;
}

export interface AnalyticsFilter {
  from?: string;
  to?: string;
  jobId?: string;
  type?: JobType | '';
  status?: ApplicationStatus | '';
}

export function normalizeRole(raw?: string | null): Role {
  const value = (raw ?? '').trim().toUpperCase().replace(/^ROLE_/, '');
  if (value === 'ADMIN' || value === 'HR') return 'HR';
  if (value === 'INTERVIEWER' || value === 'INT') return 'INT';
  if (value === 'CANDIDATE' || value === 'CAN') return 'CAN';
  throw new Error(`Unsupported user role: ${raw ?? 'empty'}`);
}
