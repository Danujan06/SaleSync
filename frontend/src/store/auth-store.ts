import { create } from "zustand";
import type { AuthResponse, User } from "../types/auth";

const STORAGE_KEY = "salesync.auth";
const DEV_MOCK_LOGIN_ENABLED = import.meta.env.DEV && import.meta.env.VITE_ENABLE_DEV_MOCK_LOGIN === "true";
const DEV_MOCK_ACCESS_TOKEN = "dev-mock-access-token";
const DEV_MOCK_REFRESH_TOKEN = "dev-mock-refresh-token";

type StoredSession = {
  accessToken: string | null;
  refreshToken: string | null;
  user: User | null;
  activeBranchId: number | null;
};

type AuthState = StoredSession & {
  hydrated: boolean;
  setSession: (session: AuthResponse) => void;
  clearSession: () => void;
  hydrate: () => void;
  setActiveBranch: (branchId: number | null) => void;
};

function persistSession(session: StoredSession) {
  localStorage.setItem(STORAGE_KEY, JSON.stringify(session));
}

function readStoredSession(): StoredSession {
  const raw = localStorage.getItem(STORAGE_KEY);
  if (!raw) {
    return { accessToken: null, refreshToken: null, user: null, activeBranchId: null };
  }

  try {
    const parsed = JSON.parse(raw) as Partial<StoredSession>;
    const isStoredDevMockSession =
      parsed.accessToken === DEV_MOCK_ACCESS_TOKEN || parsed.refreshToken === DEV_MOCK_REFRESH_TOKEN;

    if (isStoredDevMockSession && !DEV_MOCK_LOGIN_ENABLED) {
      localStorage.removeItem(STORAGE_KEY);
      return { accessToken: null, refreshToken: null, user: null, activeBranchId: null };
    }

    return {
      accessToken: parsed.accessToken ?? null,
      refreshToken: parsed.refreshToken ?? null,
      user: parsed.user ?? null,
      activeBranchId: parsed.activeBranchId ?? parsed.user?.branchId ?? null
    };
  } catch {
    localStorage.removeItem(STORAGE_KEY);
    return { accessToken: null, refreshToken: null, user: null, activeBranchId: null };
  }
}

export const useAuthStore = create<AuthState>((set) => ({
  accessToken: null,
  refreshToken: null,
  user: null,
  activeBranchId: null,
  hydrated: false,
  setSession: (session) => {
    const nextState = {
      accessToken: session.accessToken,
      refreshToken: session.refreshToken,
      user: session.user,
      activeBranchId: session.user.branchId
    };
    persistSession(nextState);
    set({ ...nextState, hydrated: true });
  },
  clearSession: () => {
    localStorage.removeItem(STORAGE_KEY);
    set({
      accessToken: null,
      refreshToken: null,
      user: null,
      activeBranchId: null,
      hydrated: true
    });
  },
  hydrate: () => {
    const stored = readStoredSession();
    set({ ...stored, hydrated: true });
  },
  setActiveBranch: (branchId) =>
    set((state) => {
      const nextState = { ...state, activeBranchId: branchId };
      persistSession({
        accessToken: nextState.accessToken,
        refreshToken: nextState.refreshToken,
        user: nextState.user,
        activeBranchId: nextState.activeBranchId
      });
      return nextState;
    })
}));
