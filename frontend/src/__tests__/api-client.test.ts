import { AxiosError, type AxiosAdapter, type InternalAxiosRequestConfig } from "axios";
import { beforeEach, describe, expect, it } from "vitest";
import { apiClient, publicClient } from "../api/client";
import { useAuthStore } from "../store/auth-store";

type Call = { url?: string; auth?: string };

function respond(config: InternalAxiosRequestConfig, status: number, data: unknown) {
  const response = { data, status, statusText: String(status), headers: {}, config };
  if (status >= 400) {
    return Promise.reject(new AxiosError("HTTP " + status, String(status), config, null, response));
  }
  return Promise.resolve(response);
}

describe("apiClient token handling", () => {
  let apiCalls: Call[];
  let refreshCalls: number;

  beforeEach(() => {
    // Stay on /login so redirectToLogin() never navigates jsdom away.
    window.history.pushState({}, "", "/login");
    localStorage.clear();
    apiCalls = [];
    refreshCalls = 0;
    useAuthStore.setState({
      accessToken: "expired-access",
      refreshToken: "refresh-1",
      user: { id: 1, branchId: 1, username: "admin" } as never,
      activeBranchId: 1,
      hydrated: true
    });

    publicClient.defaults.adapter = (async (config) => {
      refreshCalls += 1;
      await new Promise((resolve) => setTimeout(resolve, 5));
      return respond(config, 200, {
        accessToken: "fresh-access",
        refreshToken: "refresh-2",
        user: { id: 1, branchId: 1, username: "admin" }
      });
    }) as AxiosAdapter;
  });

  function apiAdapter(statusForExpiredToken: number): AxiosAdapter {
    return (async (config) => {
      const auth = String(config.headers?.Authorization ?? "");
      apiCalls.push({ url: config.url, auth });
      if (auth === "Bearer fresh-access") {
        return respond(config, 200, { ok: true });
      }
      return respond(config, statusForExpiredToken, { message: "expired" });
    }) as AxiosAdapter;
  }

  it("attaches the bearer token", async () => {
    useAuthStore.setState({ accessToken: "fresh-access" });
    apiClient.defaults.adapter = apiAdapter(401);
    await apiClient.get("/auth/me");
    expect(apiCalls[0].auth).toBe("Bearer fresh-access");
  });

  it("on 401 refreshes once, stores the new session and retries the request", async () => {
    apiClient.defaults.adapter = apiAdapter(401);
    const response = await apiClient.get("/auth/me");

    expect(response.data).toEqual({ ok: true });
    expect(refreshCalls).toBe(1);
    expect(useAuthStore.getState().refreshToken).toBe("refresh-2");
    expect(apiCalls.map((c) => c.auth)).toEqual(["Bearer expired-access", "Bearer fresh-access"]);
  });

  it("concurrent 401s share a single refresh call (refresh tokens rotate server-side)", async () => {
    apiClient.defaults.adapter = apiAdapter(401);
    await Promise.all([apiClient.get("/a"), apiClient.get("/b"), apiClient.get("/c")]);
    expect(refreshCalls).toBe(1);
  });

  it("clears the session when the refresh itself fails", async () => {
    apiClient.defaults.adapter = apiAdapter(401);
    publicClient.defaults.adapter = (async (config) => respond(config, 400, { message: "revoked" })) as AxiosAdapter;

    await expect(apiClient.get("/auth/me")).rejects.toBeTruthy();
    expect(useAuthStore.getState().accessToken).toBeNull();
  });

  // Contract with the backend (BUG-05, fixed): expired/invalid token -> 401 (refresh),
  // authenticated-but-forbidden -> 403 (never refresh, just surface the error).
  it("does not refresh on 403", async () => {
    apiClient.defaults.adapter = apiAdapter(403);
    await expect(apiClient.get("/auth/me")).rejects.toMatchObject({ response: { status: 403 } });
    expect(refreshCalls).toBe(0);
  });
});
