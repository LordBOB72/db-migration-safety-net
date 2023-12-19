import { useState } from 'react'
import { useRuns } from '../hooks/useRuns'
import { useSubmitRun } from '../hooks/useRuns'
import { StatusBadge } from '../components/StatusBadge'
import { RunDetail } from '../components/RunDetail'
import { formatDistanceToNow } from 'date-fns'
import type { MigrationRun } from '../types'

export function DashboardPage() {
  const { data: runs = [], isLoading } = useRuns()
  const submit = useSubmitRun()
  const [selected, setSelected] = useState<MigrationRun | null>(null)
  const [form, setForm] = useState({
    migrationTool: 'flyway',
    migrationVersion: '',
    sourceDatabase: '',
    queries: '',
  })
  const [scriptFile, setScriptFile] = useState<File | null>(null)
  const [dumpFile, setDumpFile]   = useState<File | null>(null)
  const [err, setErr] = useState<string | null>(null)

  async function handleSubmit() {
    if (!scriptFile || !dumpFile) { setErr('Both files are required'); return }
    setErr(null)
    const fd = new FormData()
    fd.append('migrationScript', scriptFile)
    fd.append('pgDump', dumpFile)
    fd.append('migrationTool', form.migrationTool)
    fd.append('migrationVersion', form.migrationVersion)
    fd.append('sourceDatabase', form.sourceDatabase)
    form.queries.split('\n').filter(Boolean).forEach(q => fd.append('queries', q.trim()))
    try {
      await submit.mutateAsync(fd)
      setScriptFile(null); setDumpFile(null)
      setForm({ migrationTool: 'flyway', migrationVersion: '', sourceDatabase: '', queries: '' })
    } catch (e) { setErr(String(e)) }
  }

  return (
    <div className="space-y-6">
      {/* submit form */}
      <div className="bg-surface-1 border border-surface-3 rounded-lg p-5 space-y-4">
        <h2 className="text-sm font-medium text-gray-300">Submit migration for analysis</h2>
        <div className="grid grid-cols-2 gap-4">
          <div>
            <label className="block text-xs text-gray-500 mb-1">Migration tool</label>
            <select value={form.migrationTool}
              onChange={e => setForm({...form, migrationTool: e.target.value})}
              className="w-full bg-surface-0 border border-surface-3 rounded px-3 py-2 text-sm focus:outline-none focus:border-blue-500">
              <option value="flyway">Flyway</option>
              <option value="liquibase">Liquibase</option>
            </select>
          </div>
          <div>
            <label className="block text-xs text-gray-500 mb-1">Migration version</label>
            <input value={form.migrationVersion}
              onChange={e => setForm({...form, migrationVersion: e.target.value})}
              placeholder="V2__add_index"
              className="w-full bg-surface-0 border border-surface-3 rounded px-3 py-2 text-sm font-mono focus:outline-none focus:border-blue-500" />
          </div>
          <div>
            <label className="block text-xs text-gray-500 mb-1">Migration SQL file</label>
            <input type="file" accept=".sql"
              onChange={e => setScriptFile(e.target.files?.[0] ?? null)}
              className="w-full text-sm text-gray-400 file:mr-3 file:py-1 file:px-3 file:rounded file:border-0 file:bg-surface-3 file:text-gray-300" />
          </div>
          <div>
            <label className="block text-xs text-gray-500 mb-1">pg_dump snapshot (.sql)</label>
            <input type="file" accept=".sql"
              onChange={e => setDumpFile(e.target.files?.[0] ?? null)}
              className="w-full text-sm text-gray-400 file:mr-3 file:py-1 file:px-3 file:rounded file:border-0 file:bg-surface-3 file:text-gray-300" />
          </div>
          <div className="col-span-2">
            <label className="block text-xs text-gray-500 mb-1">Source database (display only)</label>
            <input value={form.sourceDatabase}
              onChange={e => setForm({...form, sourceDatabase: e.target.value})}
              placeholder="prod-postgres-us-east-1"
              className="w-full bg-surface-0 border border-surface-3 rounded px-3 py-2 text-sm font-mono focus:outline-none focus:border-blue-500" />
          </div>
          <div className="col-span-2">
            <label className="block text-xs text-gray-500 mb-1">Representative queries (one per line)</label>
            <textarea value={form.queries}
              onChange={e => setForm({...form, queries: e.target.value})}
              rows={4} placeholder="SELECT * FROM orders WHERE user_id = 1&#10;SELECT COUNT(*) FROM events WHERE created_at > NOW() - INTERVAL '1 day'"
              className="w-full bg-surface-0 border border-surface-3 rounded px-3 py-2 text-xs font-mono focus:outline-none focus:border-blue-500 resize-none" />
          </div>
        </div>
        {err && <p className="text-xs text-red-400 font-mono">{err}</p>}
        <button onClick={handleSubmit} disabled={submit.isPending}
          className="px-4 py-2 bg-blue-500/20 text-blue-400 border border-blue-500/40 rounded text-sm hover:bg-blue-500/30 transition-colors disabled:opacity-50">
          {submit.isPending ? 'Submitting…' : 'Run analysis'}
        </button>
      </div>

      {/* runs list */}
      <div className="bg-surface-1 border border-surface-3 rounded-lg overflow-hidden">
        <table className="w-full text-sm">
          <thead>
            <tr className="bg-surface-2 border-b border-surface-3 text-left">
              <th className="px-4 py-3 text-gray-400 font-medium">Version</th>
              <th className="px-4 py-3 text-gray-400 font-medium">Tool</th>
              <th className="px-4 py-3 text-gray-400 font-medium">Status</th>
              <th className="px-4 py-3 text-gray-400 font-medium">Source</th>
              <th className="px-4 py-3 text-gray-400 font-medium">Started</th>
            </tr>
          </thead>
          <tbody>
            {isLoading && <tr><td colSpan={5} className="px-4 py-8 text-center text-gray-500 font-mono text-sm animate-pulse">Loading…</td></tr>}
            {runs.map(run => (
              <tr key={run.id} onClick={() => setSelected(run)}
                className="border-b border-surface-3 last:border-0 hover:bg-surface-2/50 cursor-pointer">
                <td className="px-4 py-3 font-mono text-cyan-400 text-xs">{run.migrationVersion}</td>
                <td className="px-4 py-3 text-gray-400 text-xs uppercase">{run.migrationTool}</td>
                <td className="px-4 py-3"><StatusBadge status={run.status} /></td>
                <td className="px-4 py-3 text-gray-500 text-xs font-mono truncate max-w-[160px]">{run.sourceDatabase}</td>
                <td className="px-4 py-3 text-gray-500 text-xs">
                  {formatDistanceToNow(new Date(run.startedAt), { addSuffix: true })}
                </td>
              </tr>
            ))}
            {!isLoading && runs.length === 0 && (
              <tr><td colSpan={5} className="px-4 py-10 text-center text-gray-500 font-mono text-sm">No runs yet.</td></tr>
            )}
          </tbody>
        </table>
      </div>

      {selected && <RunDetail run={selected} onClose={() => setSelected(null)} />}
    </div>
  )
}
