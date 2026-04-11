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
            />
          </label>

          <label className="block">
            <span className="mb-2 block text-sm font-medium text-cocoa">Password</span>
            <div className="flex gap-3">
              <input
                type={showPassword ? "text" : "password"}
                value={password}
                onChange={(event) => setPassword(event.target.value)}
                className="app-input flex-1"
                placeholder="Enter your password"
              />
              <button
                type="button"
                onClick={() => setShowPassword((value) => !value)}
                className="btn-secondary shrink-0 px-4"
                aria-label={showPassword ? "Hide password" : "Show password"}
              >
                {showPassword ? "Hide" : "Show"}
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
