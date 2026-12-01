import { useQuery } from '@tanstack/react-query'
import { useEffect, useMemo } from 'react'
import { getCoverImage } from '../../api/endpoints'
import type { AdminNote } from '../../api/types'

// Covers are stored in the database and the dashboard must also show draft covers, which
// the public URL does not serve, so the image is fetched with the admin token and shown
// from a local object URL. A new upload changes coverImageUrl and so refetches.
export function useCoverImage(note: AdminNote | null): string | null {
  const { data } = useQuery({
    queryKey: ['admin-cover', note?.id, note?.coverImageUrl],
    queryFn: () => getCoverImage(note!.id),
    enabled: Boolean(note?.coverImageUrl),
    staleTime: Infinity,
  })

  const objectUrl = useMemo(() => (data ? URL.createObjectURL(data) : null), [data])
  useEffect(() => () => {
    if (objectUrl) URL.revokeObjectURL(objectUrl)
  }, [objectUrl])

  return note?.coverImageUrl ? objectUrl : null
}
