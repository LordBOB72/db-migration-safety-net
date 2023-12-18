export type RunStatus = 'PENDING' | 'RUNNING' | 'PASSED' | 'BLOCKED' | 'FAILED'

export interface QueryPlanResult {
  id: string
  queryIdentifier: string
  planBefore: string | null
  planAfter: string | null
  costBefore: number
  costAfter: number
  seqScanIntroduced: boolean
  indexDropped: boolean
  regression: boolean
}

export interface MigrationRun {
  id: string
  migrationTool: string
  migrationVersion: string
  migrationScript: string
  status: RunStatus
  blockReason: string | null
  startedAt: string
  completedAt: string | null
  sourceDatabase: string
  queryPlanResults: QueryPlanResult[]
}
