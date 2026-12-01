// Photos from a phone are often 4–12 MB and stored sideways with an EXIF rotation flag.
// Redrawing them on a canvas applies the rotation and shrinks them to a size that is
// still sharp enough to read handwriting, well under the server's 5 MB per photo.
const HANDWRITING_MAX_EDGE = 2400
const JPEG_QUALITY = 0.88

// maxEdge: 2400 px keeps handwriting readable (import from paper); covers need far less.
export async function shrinkPhoto(file: File, maxEdge = HANDWRITING_MAX_EDGE): Promise<{ blob: Blob; name: string }> {
  if (file.type === 'application/pdf') return { blob: file, name: file.name }

  const bitmap = await createImageBitmap(file, { imageOrientation: 'from-image' })
  const scale = Math.min(1, maxEdge / Math.max(bitmap.width, bitmap.height))
  const canvas = document.createElement('canvas')
  canvas.width = Math.round(bitmap.width * scale)
  canvas.height = Math.round(bitmap.height * scale)
  const context = canvas.getContext('2d')
  if (!context) throw new Error('This browser cannot prepare the photo. Try another browser.')
  context.drawImage(bitmap, 0, 0, canvas.width, canvas.height)
  bitmap.close()

  const blob = await new Promise<Blob | null>((resolve) => canvas.toBlob(resolve, 'image/jpeg', JPEG_QUALITY))
  if (!blob) throw new Error('This browser cannot prepare the photo. Try another browser.')
  return { blob, name: file.name.replace(/\.[^.]+$/, '') + '.jpg' }
}
