import { isAxiosError } from "axios";
import { FormEvent, useState } from "react";
import { useLocation, useNavigate } from "react-router-dom";
import { login } from "../api/auth";
import { useAuthStore } from "../store/auth-store";
import type { ApiError } from "../types/auth";

export function LoginPage() {
  const navigate = useNavigate();
  const location = useLocation();
  const setSession = useAuthStore((state) => state.setSession);
  const [username, setUsername] = useState("");
  const [password, setPassword] = useState("");
  const [showPassword, setShowPassword] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [isSubmitting, setIsSubmitting] = useState(false);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setIsSubmitting(true);
    setError(null);

    try {
      const session = await login({ username, password });
      setSession(session);
      const nextPath = (location.state as { from?: { pathname?: string } } | null)?.from?.pathname ?? "/";
      navigate(nextPath, { replace: true });
    } catch (requestError) {
      if (isAxiosError<ApiError>(requestError)) {
        setError(requestError.response?.data?.message ?? "We couldn't sign you in. Check your username and password and try again.");
      } else {
        setError("We couldn't sign you in. Check your username and password and try again.");
      }
    } finally {
      setIsSubmitting(false);
    }
  }

  return (
    <div className="grid min-h-screen place-items-center bg-[radial-gradient(circle_at_top,rgba(141,179,255,0.34),transparent_32%),radial-gradient(circle_at_bottom_right,rgba(79,124,255,0.16),transparent_22%),linear-gradient(180deg,#f6f9ff,#e8f0ff)] px-6">
      <div className="glass-panel w-full max-w-md p-8">
        <p className="metric-label">
          SaleSync Sign In
        </p>
        <h1 className="mt-3 text-3xl font-semibold tracking-tight text-ink">
          Welcome back
        </h1>
        <p className="mt-3 text-sm leading-6 text-[rgba(47,73,112,0.8)]">
          Sign in to continue to your store dashboard, checkout tools, stock updates, and daily reports.
        </p>

        <form className="mt-8 space-y-5" onSubmit={handleSubmit}>
          <label className="block">
            <span className="mb-2 block text-sm font-medium text-cocoa">Username</span>
            <input
              value={username}
              onChange={(event) => setUsername(event.target.value)}
              className="app-input"
              placeholder="Enter your username"
              required
            />
          </label>

          <label className="block">
            <span className="mb-2 block text-sm font-medium text-cocoa">Password</span>
            <div className="relative">
              <input
                type={showPassword ? "text" : "password"}
                value={password}
                onChange={(event) => setPassword(event.target.value)}
                className="app-input pr-12"
                placeholder="Enter your password"
                required
              />
              <button
                type="button"
                onClick={() => setShowPassword((value) => !value)}
                className="absolute inset-y-0 right-0 flex items-center justify-center px-4 text-[rgba(47,73,112,0.72)] transition hover:text-cocoa"
                aria-label={showPassword ? "Hide password" : "Show password"}
                title={showPassword ? "Hide password" : "Show password"}
              >
                {showPassword ? (
                  <svg
                    xmlns="http://www.w3.org/2000/svg"
                    viewBox="0 0 24 24"
                    fill="none"
                    stroke="currentColor"
                    strokeWidth="1.8"
                    className="h-5 w-5"
                    aria-hidden="true"
                  >
                    <path strokeLinecap="round" strokeLinejoin="round" d="M3 3l18 18" />
                    <path
                      strokeLinecap="round"
                      strokeLinejoin="round"
                      d="M10.58 10.58A2 2 0 0013.42 13.42M9.88 5.09A9.77 9.77 0 0112 4.91c5.02 0 8.27 4.4 9 5.48a1.04 1.04 0 010 1.22 14.7 14.7 0 01-3.02 3.36M6.1 6.1A14.66 14.66 0 003 10.39a1.04 1.04 0 000 1.22c.73 1.08 3.98 5.48 9 5.48 1.67 0 3.16-.49 4.48-1.2"
                    />
                  </svg>
                ) : (
                  <svg
                    xmlns="http://www.w3.org/2000/svg"
                    viewBox="0 0 24 24"
                    fill="none"
                    stroke="currentColor"
                    strokeWidth="1.8"
                    className="h-5 w-5"
                    aria-hidden="true"
                  >
                    <path
                      strokeLinecap="round"
                      strokeLinejoin="round"
                      d="M2.46 12.29a1 1 0 010-.58C3.2 10.03 6.43 5 12 5s8.8 5.03 9.54 6.71a1 1 0 010 .58C20.8 13.97 17.57 19 12 19s-8.8-5.03-9.54-6.71z"
                    />
                    <circle cx="12" cy="12" r="3" />
                  </svg>
                )}
              </button>
            </div>
          </label>

          {error && (
            <div className="rounded-2xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
              {error}
            </div>
          )}

          <button
            type="submit"
            disabled={isSubmitting}
            className="btn-primary w-full"
          >
            {isSubmitting ? "Signing you in..." : "Sign In"}
          </button>
        </form>

        <div className="glass-subtle mt-6 p-4 text-sm text-[rgba(47,73,112,0.78)]">
          Default seeded login:
          <span className="font-semibold"> admin / Admin@123</span>
        </div>

      </div>
    </div>
  );
}
