import { create } from "zustand";
import type { AuthResponse, User } from "../types/auth";

const STORAGE_KEY = "salesync.auth";

type StoredSession = {
  accessToken: string | null;
  refreshToken: string | null;
  user: User | null;
};

type AuthState = StoredSession & {
  hydrated: boolean;
  setSession: (session: AuthResponse) => void;
  clearSession: () => void;
  hydrate: () => void;
};

function persistSession(session: StoredSession) {
  localStorage.setItem(STORAGE_KEY, JSON.stringify(session));
}

function readStoredSession(): StoredSession {
  const raw = localStorage.getItem(STORAGE_KEY);
  if (!raw) {
    return { accessToken: null, refreshToken: null, user: null };
  }

  try {
    return JSON.parse(raw) as StoredSession;
  } catch {
    localStorage.removeItem(STORAGE_KEY);
    return { accessToken: null, refreshToken: null, user: null };
  }
}

export const useAuthStore = create<AuthState>((set) => ({
  accessToken: null,
  refreshToken: null,
  user: null,
  hydrated: false,
  setSession: (session) => {
    const nextState = {
      accessToken: session.accessToken,
      refreshToken: session.refreshToken,
      user: session.user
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
      hydrated: true
    });
  },
  hydrate: () => {
    const stored = readStoredSession();
    set({ ...stored, hydrated: true });
  }
}));
