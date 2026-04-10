import type { ReactNode } from "react";
import { useEffect } from "react";
import { useAuthStore } from "../store/auth-store";

export function AuthBootstrap({ children }: { children: ReactNode }) {
  const hydrate = useAuthStore((state) => state.hydrate);

  useEffect(() => {
    hydrate();
  }, [hydrate]);

  return <>{children}</>;
}
