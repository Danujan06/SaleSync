import axios from "axios";
import { useAuthStore } from "../store/auth-store";

const baseURL = import.meta.env.VITE_API_BASE_URL ?? "http://localhost:8080";
const DEV_MOCK_LOGIN_ENABLED = import.meta.env.DEV && import.meta.env.VITE_ENABLE_DEV_MOCK_LOGIN === "true";
const DEV_MOCK_ACCESS_TOKEN = "dev-mock-access-token";
const DEV_MOCK_REFRESH_TOKEN = "dev-mock-refresh-token";

function redirectToLogin() {
  if (typeof window !== "undefined" && window.location.pathname !== "/login") {
    window.location.assign("/login");
  }
}

export const publicClient = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL ?? "http://localhost:8080"
});

export const apiClient = axios.create({
  baseURL
});

let refreshPromise: Promise<string | null> | null = null;

function normalizeRequestContentType(config: {
  data?: unknown;
  headers?: {
    set?: (headerName: string, value: string) => void;
    delete?: (headerName: string) => void;
    [key: string]: unknown;
  };
}) {
  if (typeof FormData !== "undefined" && config.data instanceof FormData) {
    config.headers?.delete?.("Content-Type");
    if (config.headers && "Content-Type" in config.headers) {
      delete config.headers["Content-Type"];
    }
    return;
  }

  if (config.data !== undefined && config.headers && !config.headers["Content-Type"]) {
    config.headers.set?.("Content-Type", "application/json");
    if (!config.headers["Content-Type"]) {
      config.headers["Content-Type"] = "application/json";
    }
  }
}

apiClient.interceptors.request.use((config) => {
  const authState = useAuthStore.getState();
  const isStaleDevMockSession =
    !DEV_MOCK_LOGIN_ENABLED &&
    (authState.accessToken === DEV_MOCK_ACCESS_TOKEN || authState.refreshToken === DEV_MOCK_REFRESH_TOKEN);

  if (isStaleDevMockSession) {
    useAuthStore.getState().clearSession();
    redirectToLogin();
    return config;
  }

  const { accessToken } = authState;
  if (accessToken) {
    config.headers.Authorization = `Bearer ${accessToken}`;
  }

  normalizeRequestContentType(config);
  return config;
});

apiClient.interceptors.response.use(
  (response) => response,
  async (error) => {
    const originalRequest = error.config as { _retry?: boolean } & typeof error.config;
    const status = error.response?.status;
    const authState = useAuthStore.getState();

    if (status === 403) {
      const isDevMockSession =
        authState.accessToken === DEV_MOCK_ACCESS_TOKEN || authState.refreshToken === DEV_MOCK_REFRESH_TOKEN;
      if (isDevMockSession) {
        useAuthStore.getState().clearSession();
        redirectToLogin();
      }
      return Promise.reject(error);
    }

    if (status !== 401 || originalRequest?._retry || !authState.refreshToken) {
      return Promise.reject(error);
    }

    originalRequest._retry = true;

    if (!refreshPromise) {
      refreshPromise = publicClient
        .post("/auth/refresh", { refreshToken: authState.refreshToken })
        .then((session) => {
          useAuthStore.getState().setSession(session.data);
          return session.data.accessToken as string;
        })
        .catch((refreshError) => {
          useAuthStore.getState().clearSession();
          redirectToLogin();
          return Promise.reject(refreshError);
        })
        .finally(() => {
          refreshPromise = null;
        });
    }

    const newAccessToken = await refreshPromise;
    if (!newAccessToken) {
      return Promise.reject(error);
    }

    originalRequest.headers.Authorization = `Bearer ${newAccessToken}`;
    return apiClient(originalRequest);
  }
);
