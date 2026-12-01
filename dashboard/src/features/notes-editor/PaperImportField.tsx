import { useMutation } from '@tanstack/react-query'
import { importFromPaper } from '../../api/endpoints'
import type { NoteImport } from '../../api/types'
import { shrinkPhoto } from './shrinkPhoto'

const MAX_FILES = 4
const MAX_PDF_BYTES = 9 * 1024 * 1024

// Import from paper: photos (or a PDF) of a filled-in sheet are read by Claude on the
// server into a draft, including the handwritten answers. Nothing is saved; the admin
// checks the result in the editor and saves it as usual.
export function PaperImportField({ onImported }: { onImported: (imported: NoteImport) => void }) {
  const read = useMutation({
    mutationFn: async (files: File[]) => {
      if (files.length > MAX_FILES) throw new Error(`Choose at most ${MAX_FILES} files.`)
      if (files.some((file) => file.type === 'application/pdf' && file.size > MAX_PDF_BYTES)) {
        throw new Error('The PDF is larger than 9 MB. Try photos of the pages instead.')
      }
      return importFromPaper(await Promise.all(files.map((file) => shrinkPhoto(file))))
    },
    onSuccess: onImported,
  })

  return (
    <section className="card paper-import" aria-labelledby="paper-import-title">
      <h2 id="paper-import-title">Import from paper</h2>
      <p className="muted">
        Have a filled-in sermon sheet? Upload photos of the front and back (or a PDF) and the note, its blanks and
        their handwritten answers are filled in for you. Check everything before saving: handwriting can be misread.
      </p>
      <input
        aria-label="Photos or PDF of the sermon sheet"
        type="file"
        multiple
        accept="image/jpeg,image/png,image/webp,application/pdf"
        disabled={read.isPending}
        onChange={(event) => {
          const files = Array.from(event.target.files ?? [])
          if (files.length > 0) read.mutate(files)
          event.target.value = ''
        }}
      />
      {read.isPending && (
        <p className="field__hint" role="status">
          Reading the sheet… this can take a minute or two.
        </p>
      )}
      {read.isError && (
        <p className="field__hint field__hint--error" role="alert">
          {read.error.message}
        </p>
      )}
    </section>
  )
}
