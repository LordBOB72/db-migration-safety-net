import React from 'react'
import ReactDOM from 'react-dom/client'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { DashboardPage } from './pages/DashboardPage'
import './index.css'

const qc = new QueryClient({ defaultOptions: { queries: { staleTime: 10_000, retry: 2 } } })

ReactDOM.createRoot(document.getElementById('root')!).render(
  <React.StrictMode>
    <QueryClientProvider client={qc}>
      <div className="min-h-screen bg-surface-0 font-sans text-gray-200">
        <header className="border-b border-surface-3 bg-surface-1 px-6 py-3 flex items-center gap-4">
          <span className="font-mono text-cyan-400 text-sm font-medium">🛡 migration-safety-net</span>
        </header>
        <main className="p-6 max-w-5xl mx-auto">
          <DashboardPage />
        </main>
      </div>
    </QueryClientProvider>
  </React.StrictMode>
)
