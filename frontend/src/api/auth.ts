import { isAxiosError } from "axios";
import { apiClient, publicClient } from "./client";
import type { AuthResponse, LoginRequest, User } from "../types/auth";

const DEV_MOCK_LOGIN_ENABLED = import.meta.env.DEV && import.meta.env.VITE_ENABLE_DEV_MOCK_LOGIN === "true";
const DEV_MOCK_USERNAME = "admin";
const DEV_MOCK_PASSWORD = "Admin@123";

const devMockUser: User = {
  id: 0,
  branchId: 1,
  branchName: "Head Office",
  username: DEV_MOCK_USERNAME,
  fullName: "System Administrator",
  email: "admin@salesync.local",
  active: true,
  roles: ["SUPER_ADMIN"]
};

function createDevMockSession(): AuthResponse {
  return {
    accessToken: "dev-mock-access-token",
    refreshToken: "dev-mock-refresh-token",
    user: devMockUser
  };
}

export async function login(payload: LoginRequest): Promise<AuthResponse> {
  try {
    const response = await publicClient.post<AuthResponse>("/auth/login", payload);
    return response.data;
  } catch (error) {
    const isNetworkFailure = isAxiosError(error) && !error.response;
    const isDevMockCredentialMatch =
      payload.username === DEV_MOCK_USERNAME && payload.password === DEV_MOCK_PASSWORD;

    if (DEV_MOCK_LOGIN_ENABLED && isNetworkFailure && isDevMockCredentialMatch) {
      return createDevMockSession();
    }

    throw error;
  }
}

export async function refreshToken(refreshTokenValue: string): Promise<AuthResponse> {
  if (refreshTokenValue === "dev-mock-refresh-token") {
    return createDevMockSession();
  }

  const response = await publicClient.post<AuthResponse>("/auth/refresh", {
    refreshToken: refreshTokenValue
  });
  return response.data;
}

export async function logout(refreshTokenValue: string): Promise<void> {
  if (refreshTokenValue === "dev-mock-refresh-token") {
    return;
  }

  await publicClient.post("/auth/logout", { refreshToken: refreshTokenValue });
}

export async function getCurrentUser(): Promise<User> {
  const response = await apiClient.get<User>("/auth/me");
  return response.data;
}
