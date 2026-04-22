const EXTENSIONES = {
  IMAGEN: ["jpg", "jpeg", "png", "gif", "webp", "bmp", "svg", "avif", "heic", "heif"],
  VIDEO: ["mp4", "webm", "mov", "mkv", "avi", "m4v", "ogv"],
  AUDIO: ["mp3", "wav", "ogg", "oga", "m4a", "aac", "flac", "opus", "weba"],
}

const extensionDe = (nombre = "") => {
  const limpio = nombre.split("?")[0].split("#")[0]
  const punto = limpio.lastIndexOf(".")
  return punto >= 0 ? limpio.slice(punto + 1).toLowerCase() : ""
}

export const ArchivoUtils = {
  detectarTipo(tipoMime, nombre) {
    const mime = (tipoMime || "").toLowerCase()

    if (mime.startsWith("image/")) return "IMAGEN"
    if (mime.startsWith("video/")) return "VIDEO"
    if (mime.startsWith("audio/")) return "AUDIO"

    if (mime && mime !== "application/octet-stream" && mime !== "binary/octet-stream") {
      return "OTROS"
    }

    const extension = extensionDe(nombre)

    if (EXTENSIONES.IMAGEN.includes(extension)) return "IMAGEN"
    if (EXTENSIONES.VIDEO.includes(extension)) return "VIDEO"
    if (EXTENSIONES.AUDIO.includes(extension)) return "AUDIO"

    return "OTROS"
  },
}
