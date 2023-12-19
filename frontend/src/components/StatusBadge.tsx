import clsx from 'clsx'
import type { RunStatus } from '../types'

const styles: Record<RunStatus, string> = {
  PENDING:  'bg-gray-500/20 text-gray-400 border-gray-500/40',
  RUNNING:  'bg-blue-500/20 text-blue-400 border-blue-500/40 animate-pulse',
  PASSED:   'bg-green-500/20 text-green-400 border-green-500/40',
  BLOCKED:  'bg-red-500/20 text-red-400 border-red-500/40',
  FAILED:   'bg-orange-500/20 text-orange-400 border-orange-500/40',
}

export function StatusBadge({ status }: { status: RunStatus }) {
  return (
    <span className={clsx('text-xs font-mono px-2 py-0.5 rounded border', styles[status])}>
      {status}
    </span>
  )
}
