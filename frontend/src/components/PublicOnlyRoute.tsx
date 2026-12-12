import { Navigate, Outlet } from "react-router-dom";
import { useAuthStore } from "../store/auth-store";

export function PublicOnlyRoute() {
  const accessToken = useAuthStore((state) => state.accessToken);
  const hydrated = useAuthStore((state) => state.hydrated);

  if (!hydrated) {
    return <div className="p-6 text-sm text-slate-500">Opening sign-in page...</div>;
  }

  if (accessToken) {
    return <Navigate to="/" replace />;
  }

  return <Outlet />;
}
