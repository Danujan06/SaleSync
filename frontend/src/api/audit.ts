import { apiClient } from "./client";
import type { AuditFilters, AuditLog } from "../types/audit";

export async function getAuditLogs(filters?: AuditFilters) {
  const response = await apiClient.get<AuditLog[]>("/audit-logs", {
    params: filters
  });
  return response.data;
}
