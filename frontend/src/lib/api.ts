import type { MigrationRun } from '../types'

const BASE = '/api/v1'

async function req<T>(path: string, opts?: RequestInit): Promise<T> {
  const res = await fetch(`${BASE}${path}`, opts)
  if (!res.ok) throw new Error(`${res.status}: ${await res.text().catch(() => res.statusText)}`)
  if (res.status === 204) return undefined as unknown as T
  return res.json()
}

export const api = {
  runs: {
    list: () => req<MigrationRun[]>('/runs'),
    get: (id: string) => req<MigrationRun>(`/runs/${id}`),
    submit: (form: FormData) =>
      req<{ runId: string }>('/runs', { method: 'POST', body: form }),
  },
}
