<template>
  <div class="chat-room">

    <!-- NAV -->
    <nav class="chat-nav">

      <RouterLink :to="{ name: 'app' }" class="back">
        ← App
      </RouterLink>

      <RouterLink :to="{ name: 'chatDetails' }" class="chat-info">
        <ImagenProtegida
          class="chat-avatar"
          :src="imagenChat"
          :fallback="imgPorDefecto"
          :alt="chatActual?.nombre || 'Chat'"
        />

        <span class="chat-title">
          {{ chatActual?.nombre }}
        </span>
      </RouterLink>

      <div></div>
      <!-- <MenuIconButon
        src="menu.png"
        :onClick="abrirMenu"
        tooltip="Menu"
        style="opacity: 0;"
      /> -->

    </nav>

    <!-- MAIN (mensajes luego lo haces componente) -->
    <main class="chat-main" ref="chatMain">
      <Mensaje
        v-for="mensaje in listaMensajesChatActual"
        :mensaje="mensaje"
        :key="mensaje.id"
        @responder="onResponder"
        @ir-mensaje="irAMensaje"
      />
    </main>

    <!-- FOOTER (input de mensaje) -->
    <footer class="chat-footer">

      <!-- archivos -->
      <div v-if="pendingFiles.length" class="files-preview">
        <div
          v-for="(archivo, i) in pendingFiles"
          :key="archivo.id"
          class="file-preview"
        >
          <img
            v-if="archivo.esImagen"
            :src="archivo.preview"
            :alt="archivo.nombre"
          />

          <video
            v-else-if="archivo.esVideo"
            :src="archivo.preview"
            muted
          ></video>

          <span v-else class="file-preview-icono">📄</span>

          <span class="file-preview-nombre">{{ archivo.nombre }}</span>

          <button
            class="file-preview-quitar"
            type="button"
            @click="eliminarArchivo(i)"
          >
            ✕
          </button>
        </div>
      </div>

      <p v-if="errorEnvio" class="error-envio">{{ errorEnvio }}</p>
      <p v-if="subiendo" class="estado-envio">Enviando archivos...</p>

      <!-- 👇 AQUI -->
      <div v-if="respuestaActiva" class="reply-box">
        <div class="reply-content">
          <span class="reply-label">Respondiendo a:</span>
          <p>{{ getMensajeTexto(respuestaActiva.mensajeId) }}</p>
        </div>

        <button class="close-reply" @click="respuestaActiva = null" style="color: white;">
          ✕
        </button>
      </div>

      <!-- input -->
      <div>
        <span v-if="estadoSocket !== 'conectado'" class="estado-conexion">
          {{ textoEstadoSocket }}
        </span>

        <label class="file-btn">
          📎
          <input
            type="file"
            multiple
            @change="onFiles"
            hidden
          />
        </label>

        <textarea
          v-model="texto"
          placeholder="Escribe un mensaje..."
          class="input textarea"
          rows="1"
          ref="textareaRef"
          @input="autoResize"
          @keydown.enter.exact.prevent="enviar"
        />

        <button class="send" :disabled="subiendo" @click="enviar">
          ➤
        </button>
      </div>

    </footer>

  </div>
</template>

<script setup>
import ImagenProtegida from "@/components/ImagenProtegida.vue"
import Mensaje from "@/components/Mensaje.vue"
import { cargarMensajesChats, obtenerImgPorDefecto, obtenerMsgEspecifico } from "@/utils/api.js"
import { añadirMensajesFinal, getChatActual, listaMensajesChatActual } from "@/utils/chat.js"
import { scrollInfinito } from "@/utils/scroll.js"
import { conectarSocket, enviarSocket, estadoSocket, socket } from "@/utils/ws.js"
import { computed, nextTick, onBeforeMount, onBeforeUnmount, onMounted, ref } from "vue"
import { onBeforeRouteUpdate, useRoute } from "vue-router"

const MAX_FILE_SIZE = 50 * 1024 * 1024
const TIEMPO_CONFIRMACION = 20000

const route = useRoute()
const chatActual = computed(() => getChatActual(route.params.chatId).value)

const chatMain = ref(null)
let scrollInstance = null
let timeoutSubida = null

const texto = ref("")
const textareaRef = ref(null)
const respuestaActiva = ref(null)

const pendingFiles = ref([])
const colaSubidas = []
const subiendo = ref(false)
const subidaActual = ref(null)
const errorEnvio = ref("")

const imagenChat = computed(() => {
  const ext = chatActual.value?.extensionImagen || "jpg"

  if (chatActual.value?.tipo === "CONVERSACION") {
    return `${import.meta.env.VITE_ARCHIVOS_URL}/usuario/${chatActual.value.avatarConversacion}`
  }

  return `${import.meta.env.VITE_ARCHIVOS_URL}/${route.params.chatId}/0.${ext}`
})

const imgPorDefecto = computed(() =>
  obtenerImgPorDefecto(chatActual.value?.tipo === "GRUPO")
)

const textoEstadoSocket = computed(() => {
  const estados = {
    conectando: "Conectando...",
    reconectando: "Reconectando...",
    "sin-sesion": "Sesión caducada",
    desconectado: "Sin conexión",
  }

  return estados[estadoSocket.value] || ""
})

const nuevoId = () => {
  return crypto.randomUUID?.() || `${Date.now()}-${Math.random()}`
}

const onFiles = (evento) => {
  const archivos = Array.from(evento.target.files || [])
  evento.target.value = ""

  for (const file of archivos) {
    if (file.size === 0) {
      errorEnvio.value = `El archivo ${file.name} está vacío`
      continue
    }

    if (file.size > MAX_FILE_SIZE) {
      errorEnvio.value = `El archivo ${file.name} supera los 50MB`
      continue
    }

    const tipo = file.type || ""
    const esImagen = tipo.startsWith("image/")
    const esVideo = tipo.startsWith("video/")

    pendingFiles.value.push({
      id: nuevoId(),
      file,
      nombre: file.name,
      tipo,
      esImagen,
      esVideo,
      preview: esImagen || esVideo ? URL.createObjectURL(file) : null,
    })
  }
}

const eliminarArchivo = (indice) => {
  const archivo = pendingFiles.value[indice]

  if (archivo?.preview) {
    URL.revokeObjectURL(archivo.preview)
  }

  pendingFiles.value.splice(indice, 1)
}

const limpiarArchivos = () => {
  for (const archivo of pendingFiles.value) {
    if (archivo.preview) {
      URL.revokeObjectURL(archivo.preview)
    }
  }

  pendingFiles.value = []
}

const enviar = () => {
  if (subiendo.value) return

  const mensaje = texto.value.trim()
  const archivos = pendingFiles.value

  if (!mensaje && !archivos.length) return

  const payload = {
    clientId: nuevoId(),
    chatId: route.params.chatId,
    mensaje,
    mensajeRespuestaId: respuestaActiva.value?.mensajeId || null,
    archivos: archivos.map((archivo, i) => ({
      nombre: archivo.nombre,
      tipo: archivo.tipo,
      indice: i,
    })),
  }

  texto.value = ""
  respuestaActiva.value = null
  errorEnvio.value = ""

  if (archivos.length) {
    const item = {
      payload,
      archivos: archivos.map((archivo) => archivo.file),
    }

    limpiarArchivos()
    colaSubidas.push(item)
    procesarCola()
    return
  }

  enviarSocket(JSON.stringify(payload))
}

const procesarCola = () => {
  if (subiendo.value || !colaSubidas.length) return

  if (!socket.value || socket.value.readyState !== WebSocket.OPEN) {
    return
  }

  const item = colaSubidas.shift()

  subiendo.value = true
  subidaActual.value = item
  errorEnvio.value = ""

  enviarSocket(JSON.stringify(item.payload))

  timeoutSubida = setTimeout(() => {
    if (subidaActual.value === item) {
      fallarSubida("El servidor no confirmó la subida")
    }
  }, TIEMPO_CONFIRMACION)
}

const fallarSubida = (mensaje) => {
  if (timeoutSubida) {
    clearTimeout(timeoutSubida)
    timeoutSubida = null
  }

  subidaActual.value = null
  subiendo.value = false
  errorEnvio.value = mensaje
  procesarCola()
}

const onMessageReady = async (evento) => {
  const data = evento.detail
  const item = subidaActual.value

  if (!item || data.clientId !== item.payload.clientId) return

  try {
    for (const archivo of item.archivos) {
      if (!socket.value || socket.value.readyState !== WebSocket.OPEN) {
        fallarSubida("Se perdió la conexión durante la subida")
        return
      }

      const buffer = await archivo.arrayBuffer()

      if (!enviarSocket(buffer)) {
        fallarSubida("Se perdió la conexión durante la subida")
        return
      }
    }
  } catch (e) {
    console.error("Error leyendo archivo:", e)
    fallarSubida("No se pudo leer uno de los archivos")
  }
}

const onNuevoMensaje = (evento) => {
  const mensaje = evento.detail

  if (mensaje.chatId === route.params.chatId) {
    añadirMensajesFinal([mensaje])
    ponerScrollAbajo()
  }

  const item = subidaActual.value

  if (item && mensaje.clientId === item.payload.clientId) {
    if (timeoutSubida) {
      clearTimeout(timeoutSubida)
      timeoutSubida = null
    }

    subidaActual.value = null
    subiendo.value = false
    procesarCola()
  }
}

const onSocketOpen = () => {
  procesarCola()
}

const onSocketClose = () => {
  if (subidaActual.value) {
    fallarSubida("La conexión se cerró antes de terminar la subida")
  }
}

const onSocketError = (evento) => {
  const mensaje = evento.detail?.error || "Error de conexión"

  if (subidaActual.value) {
    fallarSubida(mensaje)
    return
  }

  errorEnvio.value = mensaje
}

function onResponder(data) {
  respuestaActiva.value = data
  texto.value = respuestaActiva.value.respuesta
  setTimeout(autoResize, 100)
}

function getMensajeTexto(id) {
  const msg = listaMensajesChatActual.value.find(m => m.id === id)
  return msg?.mensaje || "[archivo]"
}

const ponerScrollAbajo = async () => {
  await nextTick()
  if (chatMain.value) {
    chatMain.value.scrollTop = chatMain.value.scrollHeight
  }
}

const irAMensaje = async (id) => {
  const found = await highlightAndScroll(id)
  if (found) return

  try {
    const msg = await obtenerMsgEspecifico(id, route.params.chatId)

    if (!msg) return

    listaMensajesChatActual.value = [msg]

    await highlightAndScroll(id)
  } catch (e) {
    console.error("Error navegando a mensaje:", e)
  }
}

const highlightAndScroll = async (id) => {
  await nextTick()

  const elem = document.querySelector(`[data-id="${id}"]`)
  if (!elem) return false

  elem.scrollIntoView({
    behavior: "smooth",
    block: "center"
  })

  elem.classList.add("highlight")

  setTimeout(() => {
    elem.classList.remove("highlight")
  }, 1500)

  return true
}

const autoResize = () => {
  const el = textareaRef.value
  if (!el) return

  el.style.height = "auto"
  const maxHeight = 24 * 3 + 20

  el.style.height = Math.min(el.scrollHeight, maxHeight) + "px"
}

onBeforeMount(async () => {
  await cargarMensajesChats(route.params.chatId)
  await ponerScrollAbajo()
})

onMounted(() => {
  scrollInstance = scrollInfinito(chatMain.value)

  window.addEventListener("ws-open", onSocketOpen)
  window.addEventListener("ws-message-ready", onMessageReady)
  window.addEventListener("ws-new-message", onNuevoMensaje)
  window.addEventListener("ws-close", onSocketClose)
  window.addEventListener("ws-error", onSocketError)

  conectarSocket()
})

onBeforeRouteUpdate(async (to, from, next) => {
  listaMensajesChatActual.value = []

  if (scrollInstance) {
    scrollInstance.destroy()
  }

  await cargarMensajesChats(to.params.chatId)
  scrollInstance = scrollInfinito(chatMain.value)
  await ponerScrollAbajo()
  next()
})

onBeforeUnmount(() => {
  listaMensajesChatActual.value = []

  if (scrollInstance) {
    scrollInstance.destroy()
  }

  if (timeoutSubida) {
    clearTimeout(timeoutSubida)
    timeoutSubida = null
  }

  limpiarArchivos()

  colaSubidas.length = 0
  subidaActual.value = null
  subiendo.value = false

  window.removeEventListener("ws-open", onSocketOpen)
  window.removeEventListener("ws-message-ready", onMessageReady)
  window.removeEventListener("ws-new-message", onNuevoMensaje)
  window.removeEventListener("ws-close", onSocketClose)
  window.removeEventListener("ws-error", onSocketError)
})
</script>

<style scoped>
.chat-room {
  height: 100%;
  display: flex;
  flex-direction: column;
}

/* NAV */
.chat-nav {
  height: 60px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 10px;
  border-bottom: 1px solid #ddd;
  background: hsla(0, 0%, 10%, 0.33);
}

.chat-info {
  display: flex;
  align-items: center;
  gap: 10px;
}

.chat-avatar {
  width: 35px;
  height: 35px;
  border-radius: 50%;
}

/* MAIN */
.chat-main {
  flex: 1;
  overflow-y: auto;
  padding: 10px;
}

.file-btn {
  width: 40px;
  height: 40px;
  border-radius: 50%;
  background: #eee;
  display: flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  font-size: 18px;
}

.file-btn:hover {
  background: #dddddd4b;
}

/* FOOTER */
.chat-footer {
  display: flex;
  flex-direction: column; /* 👈 clave */
  gap: 6px;
  padding: 8px;
  border-top: 1px solid #ddd;
  background: hsla(0, 0%, 10%, 0.33);
}

/* contenedor inferior (input + botones) */
.chat-footer > div:last-child {
  display: flex;
  align-items: flex-end;
  gap: 8px;
}

/* textarea */
.input {
  flex: 1;
  padding: 10px 14px;
  border-radius: 20px;
  border: 1px solid #ccc;
  outline: none;
}

.input:focus {
  border-color: #888;
}

/* botón enviar */
.send {
  width: 40px;
  height: 40px;
  border-radius: 50%;
  border: none;
  background: #4caf50;
  color: white;
  cursor: pointer;
  font-size: 16px;
}

.send:hover {
  background: #43a047;
}

/* botón archivo */
.file-btn {
  width: 40px;
  height: 40px;
  border-radius: 50%;
  background: #eee;
  display: flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  font-size: 18px;
}

.file-btn:hover {
  background: #dddddd4b;
}

/* textarea comportamiento */
.textarea {
  resize: none;
  overflow-y: auto;
  max-height: 100px;
}

/* preview archivos arriba */
.files-preview {
  display: flex;
  gap: 6px;
  flex-wrap: wrap;
  padding: 4px 2px;
}

/* chips */
.file-chip {
  background: #ddd;
  padding: 4px 8px;
  border-radius: 12px;
  font-size: 12px;
  cursor: pointer;
  transition: 0.2s;
}

.file-chip:hover {
  background: #bbb;
}
.reply-box {
  display: flex;
  justify-content: space-between;
  align-items: center;
  /* background: #eee; */
  border-left: 4px solid #4caf50;
  padding: 6px 10px;
  border-radius: 6px;
  font-size: 12px;
}

.reply-label {
  font-weight: bold;
  display: block;
}

.close-reply {
  background: none;
  border: none;
  cursor: pointer;
}
.highlight {
  background: rgba(76, 175, 80, 0.2);
  transition: background 0.3s ease;
}

.file-preview {
  position: relative;
  width: 110px;
  padding: 6px;
  border: 1px solid #555;
  border-radius: 10px;
  background: rgba(0, 0, 0, 0.2);
  font-size: 0.7rem;
  text-align: center;
}

.file-preview img,
.file-preview video {
  width: 100%;
  height: 72px;
  object-fit: cover;
  border-radius: 6px;
}

.file-preview-icono {
  display: flex;
  align-items: center;
  justify-content: center;
  height: 72px;
  font-size: 2rem;
}

.file-preview-nombre {
  display: block;
  margin-top: 4px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.file-preview-quitar {
  position: absolute;
  top: 2px;
  right: 2px;
  width: 20px;
  height: 20px;
  border: none;
  border-radius: 50%;
  background: rgba(0, 0, 0, 0.7);
  color: #fff;
  cursor: pointer;
}

.estado-conexion,
.estado-envio {
  font-size: 0.72rem;
  color: #ffcc80;
  align-self: center;
  margin-right: 6px;
}

.error-envio {
  font-size: 0.75rem;
  color: #ff8a80;
  padding: 0 6px;
}

.send:disabled {
  opacity: 0.5;
  cursor: not-allowed;
}
</style>