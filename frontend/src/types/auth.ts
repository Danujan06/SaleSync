export type User = {
  id: number;
  branchId: number | null;
  branchName: string | null;
  username: string;
  fullName: string;
  email: string | null;
  active: boolean;
  roles: string[];
};

export type AuthResponse = {
  accessToken: string;
  refreshToken: string;
  user: User;
};

export type LoginRequest = {
  username: string;
  password: string;
};

export type ApiError = {
  timestamp: string;
  status: number;
  error: string;
  message: string;
  validationErrors: Record<string, string>;
};
