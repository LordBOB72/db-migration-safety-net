import { useRun } from '../hooks/useRuns'
import { StatusBadge } from './StatusBadge'
import type { MigrationRun } from '../types'
import clsx from 'clsx'

interface Props {
  run: MigrationRun
  onClose: () => void
}

export function RunDetail({ run: initialRun, onClose }: Props) {
  const { data: run = initialRun } = useRun(initialRun.id)

  return (
    <div className="fixed inset-0 z-40 flex">
      <div className="flex-1 bg-black/50" onClick={onClose} />
      <div className="w-[600px] bg-surface-1 border-l border-surface-3 flex flex-col overflow-hidden">
        <div className="px-5 py-4 border-b border-surface-3 flex items-center justify-between">
          <div>
            <div className="flex items-center gap-3">
              <span className="font-mono text-cyan-400">{run.migrationVersion}</span>
              <StatusBadge status={run.status} />
            </div>
            <p className="text-xs text-gray-500 font-mono mt-0.5">{run.id}</p>
          </div>
          <button onClick={onClose} className="text-gray-500 hover:text-white text-lg">✕</button>
        </div>

        {run.blockReason && (
          <div className="mx-5 mt-4 bg-red-500/10 border border-red-500/30 rounded p-3">
            <p className="text-xs text-red-400 font-mono font-medium mb-1">Blocked reason</p>
            <pre className="text-xs text-red-300 whitespace-pre-wrap">{run.blockReason}</pre>
          </div>
        )}

        <div className="flex-1 overflow-y-auto px-5 py-4 space-y-4">
          <h3 className="text-xs text-gray-500 uppercase tracking-wider">Query plan analysis</h3>
          {(run.queryPlanResults ?? []).map(r => (
            <div key={r.id} className={clsx(
              'rounded-lg border p-4 space-y-3',
              r.regression ? 'border-red-500/40 bg-red-500/5' : 'border-surface-3 bg-surface-2'
            )}>
              <div className="flex items-center justify-between">
                <span className="font-mono text-sm text-cyan-400">{r.queryIdentifier}</span>
                <div className="flex items-center gap-3 text-xs font-mono">
                  <span className="text-gray-400">
                    cost: <span className="text-white">{r.costBefore?.toFixed(0)}</span>
                    {' → '}
                    <span className={r.regression ? 'text-red-400' : 'text-green-400'}>
                      {r.costAfter?.toFixed(0)}
                    </span>
                  </span>
                  {r.seqScanIntroduced && (
                    <span className="px-1.5 py-0.5 bg-red-500/20 text-red-400 border border-red-500/40 rounded">
                      seq scan
                    </span>
                  )}
                  {r.regression && (
                    <span className="px-1.5 py-0.5 bg-red-500/20 text-red-400 border border-red-500/40 rounded">
                      regression
                    </span>
                  )}
                </div>
              </div>
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <p className="text-xs text-gray-500 mb-1">Before</p>
                  <pre className="text-xs font-mono text-gray-400 bg-surface-0 rounded p-2 overflow-x-auto max-h-32">{r.planBefore ?? '—'}</pre>
                </div>
                <div>
                  <p className="text-xs text-gray-500 mb-1">After</p>
                  <pre className="text-xs font-mono text-gray-400 bg-surface-0 rounded p-2 overflow-x-auto max-h-32">{r.planAfter ?? '—'}</pre>
                </div>
              </div>
            </div>
          ))}
          {(run.queryPlanResults ?? []).length === 0 && (
            <p className="text-sm text-gray-500 font-mono">No query plan results yet.</p>
          )}
        </div>
      </div>
    </div>
  )
}
