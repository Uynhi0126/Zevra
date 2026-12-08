import { useCallback, useEffect, useState } from 'react'

interface ResourceState<T> {
  key: string
  data: T | null
  loading: boolean
  error: unknown
}

export function useApiResource<T>(key: string, load: () => Promise<T>) {
  const [revision, setRevision] = useState(0)
  const [state, setState] = useState<ResourceState<T>>({ key: '', data: null, loading: true, error: null })

  useEffect(() => {
    let active = true
    load()
      .then((data) => {
        if (active) setState({ key, data, loading: false, error: null })
      })
      .catch((error: unknown) => {
        if (active) setState({ key, data: null, loading: false, error })
      })
    return () => { active = false }
  }, [key, load, revision])

  const reload = useCallback(() => setRevision((value) => value + 1), [])
  const current = state.key === key
  return {
    data: current ? state.data : null,
    loading: !current || state.loading,
    error: current ? state.error : null,
    reload,
  }
}
