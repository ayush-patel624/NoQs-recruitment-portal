import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { AuthProvider } from './auth/AuthContext';
import ProtectedRoute from './auth/ProtectedRoute';
import Jobs from './pages/public/Jobs';
import JobDetail from './pages/public/JobDetail';
import Login from './pages/public/Login';
import Register from './pages/public/Register';
import ForgotPassword from './pages/public/ForgotPassword';
import SetPassword from './pages/public/SetPassword';
import VerifyEmail from './pages/public/VerifyEmail';
import CandidateHome from './pages/candidate/Home';
import CandidateApply from './pages/candidate/Apply';
import CandidateApplicationDetail from './pages/candidate/ApplicationDetail';
import CandidateBookSlot from './pages/candidate/BookSlot';
import CandidateInterviews from './pages/candidate/Interviews';
import CandidateProfile from './pages/candidate/Profile';
import HrHome from './pages/hr/Home';
import HrJobs from './pages/hr/Jobs';
import HrApplications from './pages/hr/Applications';
import HrCandidateDetail from './pages/hr/CandidateDetail';
import HrInterviews from './pages/hr/Interviews';
import HrInterviewers from './pages/hr/Interviewers';
import HrAnalytics from './pages/hr/Analytics';
import AccountSettings from './pages/common/Settings';
import InterviewerHome from './pages/interviewer/Home';
import InterviewerCandidates from './pages/interviewer/Candidates';
import InterviewerAvailability from './pages/interviewer/Availability';
import InterviewerCalendar from './pages/interviewer/Calendar';
import InterviewWorkspace from './pages/interviewer/Workspace';
import './styles/global.css';

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      retry: 1,
      refetchOnWindowFocus: false,
    },
  },
});

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <QueryClientProvider client={queryClient}>
      <AuthProvider>
        <BrowserRouter>
          <Routes>
            <Route path="/" element={<Navigate to="/jobs" replace />} />
            <Route path="/jobs" element={<Jobs />} />
            <Route path="/jobs/:jobId" element={<JobDetail />} />
            <Route path="/login" element={<Login />} />
            <Route path="/register" element={<Register />} />
            <Route path="/forgot-password" element={<ForgotPassword />} />
            <Route path="/set-password" element={<SetPassword />} />
            <Route path="/verify-email" element={<VerifyEmail />} />

            <Route
              path="/candidate"
              element={
                <ProtectedRoute allowedRoles={['CAN']}>
                  <CandidateHome />
                </ProtectedRoute>
              }
            />
            <Route
              path="/candidate/apply/:jobId"
              element={
                <ProtectedRoute allowedRoles={['CAN']}>
                  <CandidateApply />
                </ProtectedRoute>
              }
            />
            <Route
              path="/candidate/applications/:id"
              element={
                <ProtectedRoute allowedRoles={['CAN']}>
                  <CandidateApplicationDetail />
                </ProtectedRoute>
              }
            />
            <Route
              path="/candidate/book/:applicationId"
              element={
                <ProtectedRoute allowedRoles={['CAN']}>
                  <CandidateBookSlot />
                </ProtectedRoute>
              }
            />
            <Route
              path="/candidate/interviews"
              element={
                <ProtectedRoute allowedRoles={['CAN']}>
                  <CandidateInterviews />
                </ProtectedRoute>
              }
            />
            <Route
              path="/candidate/profile"
              element={
                <ProtectedRoute allowedRoles={['CAN']}>
                  <CandidateProfile />
                </ProtectedRoute>
              }
            />

            <Route
              path="/hr"
              element={
                <ProtectedRoute allowedRoles={['HR']}>
                  <HrHome />
                </ProtectedRoute>
              }
            />
            <Route
              path="/hr/jobs"
              element={
                <ProtectedRoute allowedRoles={['HR']}>
                  <HrJobs />
                </ProtectedRoute>
              }
            />
            <Route
              path="/hr/applications"
              element={
                <ProtectedRoute allowedRoles={['HR']}>
                  <HrApplications />
                </ProtectedRoute>
              }
            />
            <Route
              path="/hr/applications/:id"
              element={
                <ProtectedRoute allowedRoles={['HR']}>
                  <HrCandidateDetail />
                </ProtectedRoute>
              }
            />
            <Route
              path="/hr/interviews"
              element={
                <ProtectedRoute allowedRoles={['HR']}>
                  <HrInterviews />
                </ProtectedRoute>
              }
            />
            <Route
              path="/hr/interviewers"
              element={
                <ProtectedRoute allowedRoles={['HR']}>
                  <HrInterviewers />
                </ProtectedRoute>
              }
            />
            <Route
              path="/hr/analytics"
              element={
                <ProtectedRoute allowedRoles={['HR']}>
                  <HrAnalytics />
                </ProtectedRoute>
              }
            />
            <Route
              path="/hr/settings"
              element={
                <ProtectedRoute allowedRoles={['HR']}>
                  <AccountSettings />
                </ProtectedRoute>
              }
            />

            <Route
              path="/interviewer"
              element={
                <ProtectedRoute allowedRoles={['INT']}>
                  <InterviewerHome />
                </ProtectedRoute>
              }
            />
            <Route
              path="/interviewer/candidates"
              element={
                <ProtectedRoute allowedRoles={['INT']}>
                  <InterviewerCandidates />
                </ProtectedRoute>
              }
            />
            <Route
              path="/interviewer/availability"
              element={
                <ProtectedRoute allowedRoles={['INT']}>
                  <InterviewerAvailability />
                </ProtectedRoute>
              }
            />
            <Route
              path="/interviewer/calendar"
              element={
                <ProtectedRoute allowedRoles={['INT']}>
                  <InterviewerCalendar />
                </ProtectedRoute>
              }
            />
            <Route
              path="/interviewer/interviews/:id"
              element={
                <ProtectedRoute allowedRoles={['INT']}>
                  <InterviewWorkspace />
                </ProtectedRoute>
              }
            />
            <Route
              path="/interviewer/settings"
              element={
                <ProtectedRoute allowedRoles={['INT']}>
                  <AccountSettings />
                </ProtectedRoute>
              }
            />

            <Route path="*" element={<Navigate to="/jobs" replace />} />
          </Routes>
        </BrowserRouter>
      </AuthProvider>
    </QueryClientProvider>
  </StrictMode>,
);
