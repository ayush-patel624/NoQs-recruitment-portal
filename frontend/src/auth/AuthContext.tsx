import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
  type ReactNode,
} from 'react';
import * as authApi from '../api/auth';
import { USE_MOCKS, registerTokenRefresher } from '../api/client';
import type { AuthUser, LoginRequest, RegisterRequest, Role, UpdateProfileRequest } from '../types/api';

const AUTH_STORAGE_KEY = 'hireflow_auth';

interface StoredAuth {
  accessToken: string;
  user: AuthUser;
}

interface AuthContextValue {
  user: AuthUser | null;
  token: string | null;
  isLoading: boolean;
  isAuthenticated: boolean;
  login: (payload: LoginRequest) => Promise<AuthUser>;
  register: (payload: RegisterRequest) => Promise<void>;
  updateProfile: (payload: UpdateProfileRequest) => Promise<AuthUser>;
  logout: () => Promise<void>;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export function roleHomePath(role: Role): string {
  if (role === 'HR') return '/hr';
  if (role === 'INT') return '/interviewer';
  return '/candidate';
}

export function roleLabel(role: Role): string {
  if (role === 'HR') return 'HR / Admin';
  if (role === 'INT') return 'Interviewer';
  return 'Candidate';
}

function readStoredMockAuth(): StoredAuth | null {
  if (!USE_MOCKS) return null;
  try {
    const raw = localStorage.getItem(AUTH_STORAGE_KEY);
    if (!raw) return null;
    const parsed = JSON.parse(raw) as StoredAuth;
    if (!parsed?.accessToken || !parsed?.user?.role) return null;
    return parsed;
  } catch {
    return null;
  }
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const initial = useMemo(() => readStoredMockAuth(), []);
  const [token, setToken] = useState<string | null>(initial?.accessToken ?? null);
  const [user, setUser] = useState<AuthUser | null>(initial?.user ?? null);
  const [isLoading, setIsLoading] = useState<boolean>(
    USE_MOCKS ? Boolean(initial?.accessToken) : true,
  );

  useEffect(() => {
    if (USE_MOCKS) {
      registerTokenRefresher(null);
      return;
    }

    registerTokenRefresher(async () => {
      try {
        const refreshed = await authApi.refresh();
        setToken(refreshed.accessToken);
        setUser(refreshed.user);
        return refreshed.accessToken;
      } catch {
        setToken(null);
        setUser(null);
        return null;
      }
    });

    return () => registerTokenRefresher(null);
  }, []);

  useEffect(() => {
    let active = true;

    if (USE_MOCKS) {
      if (!token) {
        setIsLoading(false);
        return;
      }
      authApi
        .getMe(token)
        .then((freshUser) => {
          if (!active) return;
          setUser(freshUser);
          localStorage.setItem(AUTH_STORAGE_KEY, JSON.stringify({ accessToken: token, user: freshUser }));
        })
        .catch(() => {
          if (!active) return;
          setToken(null);
          setUser(null);
          localStorage.removeItem(AUTH_STORAGE_KEY);
        })
        .finally(() => {
          if (active) setIsLoading(false);
        });
      return () => {
        active = false;
      };
    }

    authApi
      .refresh()
      .then((res) => {
        if (!active) return;
        setToken(res.accessToken);
        setUser(res.user);
      })
      .catch(() => {
        if (!active) return;
        setToken(null);
        setUser(null);
      })
      .finally(() => {
        if (active) setIsLoading(false);
      });

    return () => {
      active = false;
    };
  }, []);

  const login = useCallback(async (payload: LoginRequest) => {
    const res = await authApi.login(payload);
    if (USE_MOCKS) {
      localStorage.setItem(
        AUTH_STORAGE_KEY,
        JSON.stringify({ accessToken: res.accessToken, user: res.user }),
      );
    }
    setToken(res.accessToken);
    setUser(res.user);
    return res.user;
  }, []);

  const register = useCallback(async (payload: RegisterRequest) => {
    await authApi.register(payload);
  }, []);

  const updateProfile = useCallback(
    async (payload: UpdateProfileRequest) => {
      if (!token) throw new Error('Not authenticated');
      const updated = await authApi.updateMe(payload, token);
      setUser(updated);
      if (USE_MOCKS) {
        localStorage.setItem(AUTH_STORAGE_KEY, JSON.stringify({ accessToken: token, user: updated }));
      }
      return updated;
    },
    [token],
  );

  const logout = useCallback(async () => {
    if (token) {
      await authApi.logout(token).catch(() => undefined);
    }
    localStorage.removeItem(AUTH_STORAGE_KEY);
    setToken(null);
    setUser(null);
  }, [token]);

  const value = useMemo<AuthContextValue>(
    () => ({
      user,
      token,
      isLoading,
      isAuthenticated: Boolean(token && user),
      login,
      register,
      updateProfile,
      logout,
    }),
    [user, token, isLoading, login, register, updateProfile, logout],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth must be used inside AuthProvider');
  }
  return ctx;
}
