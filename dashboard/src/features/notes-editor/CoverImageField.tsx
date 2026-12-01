import { useMutation, useQueryClient } from '@tanstack/react-query'
import { queryKeys, uploadCoverImage } from '../../api/endpoints'
import type { AdminNote } from '../../api/types'
import { shrinkPhoto } from './shrinkPhoto'

// Covers are shown small (a thumbnail on the paper and on the app's cards).
const COVER_MAX_EDGE = 1200
const MAX_BYTES = 2 * 1024 * 1024

// Covers are stored in the database. The picture is shrunk in the browser first, so a
// phone photo of several MB becomes a small JPEG.
export function CoverImageField({
  note,
  coverUrl,
  onSaved,
}: {
  note: AdminNote | null
  coverUrl: string | null
  onSaved: (note: AdminNote) => void
}) {
  const queryClient = useQueryClient()
  const upload = useMutation({
    mutationFn: async (file: File) => {
      if (!note) throw new Error('Save the note first.')
      const { blob, name } = await shrinkPhoto(file, COVER_MAX_EDGE)
      if (blob.size > MAX_BYTES) throw new Error('The picture is still larger than 2 MB. Try another one.')
      return uploadCoverImage(note.id, new File([blob], name, { type: blob.type || file.type }))
    },
    onSuccess: (updated) => {
      queryClient.setQueryData(queryKeys.note(updated.id), updated)
      queryClient.invalidateQueries({ queryKey: queryKeys.allNotes })
      onSaved(updated)
    },
  })

  return (
    <div className="field">
      <label htmlFor="cover">Cover picture</label>
      {coverUrl && <img className="cover-thumb" src={coverUrl} alt="Current cover" />}
      {note ? (
        <input
          id="cover"
          type="file"
          accept="image/jpeg,image/png,image/webp"
          disabled={upload.isPending}
          onChange={(event) => {
            const file = event.target.files?.[0]
            if (file) upload.mutate(file)
            event.target.value = ''
          }}
        />
      ) : (
        <span className="field__hint">Save the note first, then add a picture.</span>
      )}
      {upload.isPending && <span className="field__hint">Uploading…</span>}
      {upload.isError && (
        <span className="field__hint field__hint--error" role="alert">
          {upload.error.message}
        </span>
      )}
      <span className="field__hint">JPEG, PNG or WebP. Large photos are made smaller automatically.</span>
    </div>
  )
}
