let refrescoEnCurso = null

/**
 * Renueva el access token usando la cookie de refresh.
 * Si ya hay una renovación en curso, todos los que llamen esperan a la misma.
 */
export function refrescarSesion() {
  if (refrescoEnCurso) return refrescoEnCurso

  refrescoEnCurso = fetch(`${import.meta.env.VITE_API_URL}/auth/refresh`, {
    method: "POST",
    credentials: "include",
  })
    .then((res) => ({
      ok: res.ok,
      status: res.status,
    }))
    .catch(() => ({
      ok: false,
      status: 0,
    }))
    .finally(() => {
      refrescoEnCurso = null
    })

  return refrescoEnCurso
}
