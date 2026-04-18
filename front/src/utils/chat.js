import { computed, ref } from "vue"

export const mapaChats = ref(new Map())
export const listaMensajesChatActual = ref([])
export const mapaUsuariosChatActual = ref(new Map())

export const getChatActual = (chatId) => {
  return computed(() => mapaChats.value.get(chatId))
}

export const listaChats = computed(() => {
  return Array.from(mapaChats.value.values())
    .sort((a, b) => obtenerFechaChats(b) - obtenerFechaChats(a))
})

export const obtenerFechaChats = (chat) => {
  return new Date(
    chat.ultimoMensaje?.fechaEnvio ||
    chat.fechaCreacion ||
    0
  ).getTime()
}

export const buscarIndexPorId = (lista, id) => {
  return lista.findIndex(item => item.id === id)
}

export const mergeChats = (nuevosChats) => {
  mapaChats.value = new Map(
    nuevosChats.map(chat => [chat.id, chat])
  )
}

export const añadirMensajesPrincipio = (nuevosMensajes) => {
  if (!Array.isArray(nuevosMensajes)) return

  const actuales = listaMensajesChatActual.value
  const idsActuales = new Set(actuales.map(mensaje => mensaje.id))

  const nuevos = nuevosMensajes.filter(mensaje => !idsActuales.has(mensaje.id))

  listaMensajesChatActual.value = [...nuevos, ...actuales]
}

export const añadirMensajesFinal = (nuevosMensajes) => {
  if (!Array.isArray(nuevosMensajes)) return

  const actuales = listaMensajesChatActual.value
  const idsActuales = new Set(actuales.map(mensaje => mensaje.id))

  const nuevos = nuevosMensajes.filter(mensaje => !idsActuales.has(mensaje.id))

  listaMensajesChatActual.value = [...actuales, ...nuevos]
}

export const actualizarChatUltimoMensaje = (mensaje) => {
  const chat = mapaChats.value.get(mensaje.chatId)

  if (!chat) return

  const fechaActual = new Date(chat.ultimoMensaje?.fechaEnvio || 0).getTime()
  const fechaNueva = new Date(mensaje.fechaEnvio || 0).getTime()

  if (fechaNueva < fechaActual) return

  mapaChats.value.set(mensaje.chatId, {
    ...chat,
    ultimoMensaje: mensaje
  })
}
