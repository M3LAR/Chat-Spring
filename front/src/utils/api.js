import { chatConfig } from "@/config.js"
import router from "@/router/index.js"
import { listaMensajesChatActual, mergeChats } from "@/utils/chat.js"
import { refrescarSesion } from "@/utils/session.js"


function esRutaDeAuth(url) {
  return url.startsWith("/auth/")
}

function esRespuestaSinSesion(res) {
  return res.status === 401
}

// funcion base sin logica de retry
async function rawFetch(url, body = null, method = "GET") {
  try {
    const res = await fetch(import.meta.env.VITE_API_URL + url, {
      method: method,
      headers: {
        "Content-Type": "application/json",
      },
      body: body ? JSON.stringify(body) : null,
      credentials: "include",
    })

    let data = null

    const text = await res.text()

    data = text ? JSON.parse(text) : null

    return {
      ok: res.ok,
      status: res.status,
      data
    }
  } catch (error) {
    console.log(error)

    return {
      ok: false,
      status: 500,
      data: { error: "Error del servidor" }
    }
  }
}

async function renovarSesionYRedirigir() {
  const refresh = await refrescarSesion()

  if (esRespuestaSinSesion(refresh)) {
    router.push({ name: "login" })
  }

  return refresh
}

// funcion principal con retry + refresh
export async function apiFetch(url, body = null, method = "GET") {
  let res = await rawFetch(url, body, method)

  if (esRespuestaSinSesion(res) && !esRutaDeAuth(url)) {
    const refresh = await renovarSesionYRedirigir()

    if (!refresh.ok) return res

    res = await rawFetch(url, body, method)

    if (esRespuestaSinSesion(res)) {
      router.push({ name: "login" })
    }
  }

  return res
}

export async function apiFetchArchivos(url, file, method = "POST") {
  const enviar = () => {
    const formData = new FormData()
    formData.append("file", file)

    return fetch(import.meta.env.VITE_ARCHIVOS_URL + url, {
      method: method,
      body: formData,
      credentials: "include",
    })
  }

  try {
    let res = await enviar()

    if (esRespuestaSinSesion({ status: res.status })) {
      const refresh = await renovarSesionYRedirigir()
      if (!refresh.ok) {
        return { ok: false, status: res.status, data: "Sesión caducada" }
      }
      res = await enviar()
    }

    const data = await res.text() // el backend devuelve string

    return {
      ok: res.ok,
      status: res.status,
      data
    }
  } catch (error) {
    return {
      ok: false,
      status: 500,
      data: "Error del servidor"
    }
  }
}

export async function fetchArchivoBlob(url) {
  const finalUrl = /^(https?:|blob:|data:)/.test(url)
    ? url
    : import.meta.env.VITE_ARCHIVOS_URL + url

  const pedir = () => fetch(finalUrl, {
    credentials: "include",
    cache: "no-store",
  })

  let res = await pedir()

  if (res.status === 401) {
    const refresh = await refrescarSesion()
    if (!refresh.ok) throw new Error("Sesión caducada")
    res = await pedir()
  }

  if (!res.ok) {
    throw new Error(`No se pudo cargar el archivo (${res.status})`)
  }

  return res.blob()
}

export const cargarChats = async () => {
  const res = await apiFetch("/chat")

  if (!res.ok) {
    console.error("Error cargando chats", res.data)
    return
  }

  mergeChats(res.data)
}

export const cargarMensajesChats = async (chatId) => {
  const res = await apiFetch(`/msg?chatId=${chatId}&limite=${chatConfig.MAX_MENSAJES.value}`)

  if (!res.ok) {
    console.error("Error cargando mensajes", res.data)
    router.push({ name: "app" })
    return
  }

  listaMensajesChatActual.value = res.data
}

export const obtenerImgPorDefecto = (esGrupo) => {
  return esGrupo
    ? "/icons/chat/grupos.svg"
    : "/icons/chat/conversaciones.svg"
}

export const obtenerMsgEspecifico = async (id, chatId) => {
  try {
    const res = await apiFetch(`/msg?chatId=${chatId}&msgId=${id}`)
    if (res.ok) {
      return res.data[0]
    }
  } catch (e) {
    console.error("Error cargando mensaje respuesta:", e)
  }
}
