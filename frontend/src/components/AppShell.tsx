import { Link, NavLink, useNavigate } from 'react-router-dom';
import type { ReactNode } from 'react';
import { roleHomePath, roleLabel, useAuth } from '../auth/AuthContext';
import { USE_MOCKS } from '../api/client';
import type { Role } from '../types/api';

interface NavItem {
  to: string;
  label: string;
  end?: boolean;
}

const SIDEBAR_ITEMS: Record<Role, NavItem[]> = {
  CAN: [
    { to: '/candidate', label: 'My Applications', end: true },
    { to: '/jobs', label: 'Browse Jobs' },
    { to: '/candidate/interviews', label: 'Interviews' },
    { to: '/candidate/profile', label: 'Profile' },
  ],
  HR: [
    { to: '/hr', label: 'Overview', end: true },
    { to: '/hr/jobs', label: 'Job Openings' },
    { to: '/hr/applications', label: 'Applications' },
    { to: '/hr/interviews', label: 'Interviews' },
    { to: '/hr/interviewers', label: 'Interviewers' },
    { to: '/hr/analytics', label: 'Analytics' },
    { to: '/hr/settings', label: 'Settings' },
  ],
  INT: [
    { to: '/interviewer', label: 'Dashboard', end: true },
    { to: '/interviewer/candidates', label: 'Assigned Candidates' },
    { to: '/interviewer/availability', label: 'My Availability' },
    { to: '/interviewer/calendar', label: 'Calendar' },
    { to: '/interviewer/settings', label: 'Profile' },
  ],
};

interface AppShellProps {
  children: ReactNode;
  showSidebar?: boolean;
}

export default function AppShell({ children, showSidebar = false }: AppShellProps) {
  const { user, isAuthenticated, logout } = useAuth();
  const navigate = useNavigate();

  const handleLogout = async () => {
    await logout();
    navigate('/login');
  };

  const navItems = user ? SIDEBAR_ITEMS[user.role] : [];

  return (
    <div className="app-frame">
      <header className="topbar">
        <div className="topbar__inner">
          <div className="topbar__left">
            <Link to="/jobs" className="brand">
              <img src="/noqs-logo.jpg" alt="NoQs Digital" className="brand__logo" />
              <span>NoQs HireFlow</span>
            </Link>
            {USE_MOCKS && <span className="env-pill">Demo Mode</span>}
          </div>

          <nav className="topbar__nav" aria-label="Main navigation">
            <NavLink to="/jobs" className={({ isActive }) => `nav-link ${isActive ? 'is-active' : ''}`}>
              Jobs
            </NavLink>

            {isAuthenticated && user ? (
              <>
                <NavLink
                  to={roleHomePath(user.role)}
                  className={({ isActive }) => `nav-link ${isActive ? 'is-active' : ''}`}
                >
                  {roleLabel(user.role)} Portal
                </NavLink>
                <span className="user-chip">{user.name}</span>
                <button type="button" className="btn btn--secondary btn--sm" onClick={handleLogout}>
                  Sign out
                </button>
              </>
            ) : (
              <>
                <NavLink to="/login" className={({ isActive }) => `nav-link ${isActive ? 'is-active' : ''}`}>
                  Sign in
                </NavLink>
                <Link to="/register" className="btn btn--secondary btn--sm">
                  Create account
                </Link>
              </>
            )}
          </nav>
        </div>
      </header>

      <div className={showSidebar && user ? 'workspace-layout' : 'page-container'}>
        {showSidebar && user && (
          <aside className="sidebar" aria-label="Portal navigation">
            <div className="sidebar__role">{roleLabel(user.role)}</div>
            <nav className="sidebar__nav">
              {navItems.map((item) => (
                <NavLink
                  key={item.to}
                  to={item.to}
                  end={item.end}
                  className={({ isActive }) => `sidebar__link ${isActive ? 'is-active' : ''}`}
                >
                  {item.label}
                </NavLink>
              ))}
            </nav>
          </aside>
        )}
        <main className="main-content">{children}</main>
      </div>
    </div>
  );
}
