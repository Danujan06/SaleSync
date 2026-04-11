export type AuditLog = {
  id: number;
  eventType: string;
  outcome: "SUCCESS" | "FAILURE";
  actorId: number | null;
  actorUsername: string;
  actorBranchId: number | null;
  branchId: number | null;
  entityType: string | null;
  entityId: number | null;
  entityName: string | null;
  details: string | null;
  ipAddress: string | null;
  failureReason: string | null;
  createdAt: string;
};

export type AuditFilters = {
  branchId?: number;
  eventType?: string;
  actorUsername?: string;
  from?: string;
  to?: string;
  limit?: number;
};
