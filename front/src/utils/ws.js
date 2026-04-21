import { ref } from "vue"
import { refrescarSesion } from "./session.js"

export const socket = ref(null)
export const estadoSocket = ref("desconectado")

let temporizadorReconexion = null
let intentosReconexion = 0
let cierreManual = false
let colaMensajes = []

const emitir = (nombre, detalle = null) => {
  window.dispatchEvent(new CustomEvent(nombre, { detail: detalle }))
}

const limpiarTemporizador = () => {
  if (temporizadorReconexion) {
    clearTimeout(temporizadorReconexion)
    temporizadorReconexion = null
  }
}

const programarReconexion = () => {
  if (cierreManual) return

  limpiarTemporizador()

  const espera = Math.min(30000, 1000 * 2 ** intentosReconexion)
  const jitter = Math.floor(Math.random() * 500)

  intentosReconexion += 1
  estadoSocket.value = "reconectando"

  temporizadorReconexion = setTimeout(async () => {
    if (cierreManual) return

    // El access token puede haber caducado mientras el socket estaba caído.
    // Renovamos la sesión antes de volver a conectar.
    const refresh = await refrescarSesion()

    if (refresh.ok) {
      conectarSocket()
      return
    }

    if (refresh.status === 401 || refresh.status === 403) {
      estadoSocket.value = "sin-sesion"
      emitir("ws-auth-error")
      return
    }

    // Error de red: seguimos intentando con backoff.
    programarReconexion()
  }, espera + jitter)
}

export const conectarSocket = () => {
  cierreManual = false

  if (
    socket.value &&
    (socket.value.readyState === WebSocket.OPEN ||
      socket.value.readyState === WebSocket.CONNECTING)
  ) {
    return
  }

  limpiarTemporizador()
  estadoSocket.value = "conectando"

  let ws

  try {
    ws = new WebSocket(import.meta.env.VITE_WS_URL)
  } catch (error) {
    console.error("No se pudo crear el WebSocket:", error)
    programarReconexion()
    return
  }

  socket.value = ws

  ws.onopen = () => {
    intentosReconexion = 0
    estadoSocket.value = "conectado"

    while (colaMensajes.length && socket.value?.readyState === WebSocket.OPEN) {
      socket.value.send(colaMensajes.shift())
    }

    emitir("ws-open")
  }

  ws.onmessage = (event) => {
    let data

    try {
      data = JSON.parse(event.data)
    } catch (error) {
      console.warn("Mensaje WebSocket no válido:", event.data)
      return
    }

    if (data.type === "MESSAGE_READY") {
      emitir("ws-message-ready", data)
      return
    }

    if (data.type === "NEW_MESSAGE") {
      emitir("ws-new-message", data.message)
      return
    }

    if (data.error) {
      emitir("ws-error", data)
    }
  }

  ws.onerror = () => {
    emitir("ws-error", { error: "Error de conexión WebSocket" })
  }

  ws.onclose = (event) => {
    // Si ya hay otro socket activo, este cierre es de una conexión antigua.
    if (socket.value !== ws) return

    socket.value = null
    estadoSocket.value = "desconectado"
    emitir("ws-close", event)

    if (!cierreManual) {
      programarReconexion()
    }
  }
}

/**
 * Envía un mensaje por el socket.
 * Los mensajes de texto se encolan si aún se está conectando.
 * Los binarios solo se envían si el socket ya está abierto.
 */
export const enviarSocket = (mensaje) => {
  const ws = socket.value

  if (ws?.readyState === WebSocket.OPEN) {
    try {
      ws.send(mensaje)
      return true
    } catch (error) {
      console.warn("No se pudo enviar por WebSocket:", error)
    }
  }

  if (typeof mensaje === "string") {
    colaMensajes.push(mensaje)
    conectarSocket()
    return false
  }

  return false
}

export const cerrarSocket = () => {
  cierreManual = true
  limpiarTemporizador()
  colaMensajes = []
  intentosReconexion = 0
  estadoSocket.value = "desconectado"

  const ws = socket.value
  socket.value = null

  if (ws) {
    ws.close()
  }
}

if (typeof window !== "undefined") {
  window.addEventListener("online", () => {
    if (!cierreManual && !socket.value) {
      conectarSocket()
    }
  })
}
