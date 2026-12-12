import { beforeEach, describe, expect, it } from "vitest";
import { useAuthStore } from "../store/auth-store";
import type { AuthResponse } from "../types/auth";

const STORAGE_KEY = "salesync.auth";

function session(overrides: Partial<AuthResponse> = {}): AuthResponse {
  return {
    accessToken: "access-1",
    refreshToken: "refresh-1",
    user: {
      id: 1,
      branchId: 3,
      branchName: "HQ",
      username: "admin",
      fullName: "Admin",
      email: null,
      active: true,
      roles: ["SUPER_ADMIN"]
    },
    ...overrides
  } as AuthResponse;
}

describe("auth store", () => {
  beforeEach(() => {
    localStorage.clear();
    useAuthStore.getState().clearSession();
  });

  it("persists a session and restores it on hydrate", () => {
    useAuthStore.getState().setSession(session());
    expect(JSON.parse(localStorage.getItem(STORAGE_KEY)!).accessToken).toBe("access-1");

    useAuthStore.setState({ accessToken: null, refreshToken: null, user: null, activeBranchId: null, hydrated: false });
    useAuthStore.getState().hydrate();

    const state = useAuthStore.getState();
    expect(state.hydrated).toBe(true);
    expect(state.accessToken).toBe("access-1");
    expect(state.activeBranchId).toBe(3);
  });

  it("drops corrupt stored sessions instead of crashing", () => {
    localStorage.setItem(STORAGE_KEY, "{not json");
    useAuthStore.getState().hydrate();
    expect(useAuthStore.getState().accessToken).toBeNull();
    expect(localStorage.getItem(STORAGE_KEY)).toBeNull();
  });

  it("clearSession wipes memory and storage", () => {
    useAuthStore.getState().setSession(session());
    useAuthStore.getState().clearSession();
    expect(useAuthStore.getState().accessToken).toBeNull();
    expect(localStorage.getItem(STORAGE_KEY)).toBeNull();
  });

  it("setActiveBranch persists the selected branch", () => {
    useAuthStore.getState().setSession(session());
    useAuthStore.getState().setActiveBranch(9);
    expect(JSON.parse(localStorage.getItem(STORAGE_KEY)!).activeBranchId).toBe(9);
  });
});
