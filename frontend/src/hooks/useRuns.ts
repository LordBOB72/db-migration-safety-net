import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query'
import { api } from '../lib/api'

export function useRuns() {
  return useQuery({ queryKey: ['runs'], queryFn: api.runs.list, refetchInterval: 5000 })
}

export function useRun(id: string | null) {
  return useQuery({
    queryKey: ['runs', id],
    queryFn: () => api.runs.get(id!),
    enabled: !!id,
    refetchInterval: (q) => {
      const status = q.state.data?.status
      return status === 'PENDING' || status === 'RUNNING' ? 2000 : false
    },
  })
}

export function useSubmitRun() {
  const qc = useQueryClient()
  return useMutation({
    mutationFn: api.runs.submit,
    onSuccess: () => qc.invalidateQueries({ queryKey: ['runs'] }),
  })
}
