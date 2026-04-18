<template>
  <div class="archivo-mensaje">
    <div v-if="cargando" class="archivo-estado">Cargando archivo...</div>

    <div v-else-if="error" class="archivo-estado archivo-error">
      No se pudo cargar {{ nombre }}
    </div>

    <template v-else>
      <img
        v-if="esImagen"
        :src="blobUrl"
        :alt="nombre"
        class="archivo-imagen"
        @click="abrirImagen"
        @error="error = true"
      />

      <video
        v-else-if="esVideo"
        :src="blobUrl"
        class="archivo-video"
        controls
        preload="metadata"
      ></video>

      <audio
        v-else-if="esAudio"
        :src="blobUrl"
        class="archivo-audio"
        controls
      ></audio>

      <a
        v-else
        :href="blobUrl"
        :download="nombre"
        class="archivo-descarga"
      >
        <span class="archivo-icono">📄</span>
        <span class="archivo-nombre">{{ nombre }}</span>
        <span class="archivo-accion">Descargar</span>
      </a>
    </template>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, ref, watch } from "vue"
import { fetchArchivoBlob } from "@/utils/api.js"
import { ArchivoUtils } from "@/utils/archivo.js"

const props = defineProps({
  archivo: { type: Object, required: true },
  chatId: { type: String, required: true },
})

const blobUrl = ref(null)
const cargando = ref(true)
const error = ref(false)

let urlCreada = null
let peticion = 0

const nombre = computed(() => {
  return props.archivo.nombre || props.archivo.url?.split("/").pop() || "archivo"
})

const urlArchivo = computed(() => {
  const url = props.archivo.url || ""
  return /^(https?:|blob:|data:)/.test(url)
    ? url
    : `${import.meta.env.VITE_ARCHIVOS_URL}/${props.chatId}/${url}`
})

const tipo = computed(() => ArchivoUtils.detectarTipo(props.archivo.tipo, props.archivo.url))
const esImagen = computed(() => tipo.value === "IMAGEN")
const esVideo = computed(() => tipo.value === "VIDEO")
const esAudio = computed(() => tipo.value === "AUDIO")

const revocar = () => {
  if (urlCreada) {
    URL.revokeObjectURL(urlCreada)
    urlCreada = null
  }
}

const cargar = async () => {
  const idPeticion = ++peticion

  revocar()

  blobUrl.value = null
  cargando.value = true
  error.value = false

  try {
    const blob = await fetchArchivoBlob(urlArchivo.value)

    if (idPeticion !== peticion) return

    urlCreada = URL.createObjectURL(blob)
    blobUrl.value = urlCreada
  } catch (e) {
    if (idPeticion !== peticion) return
    error.value = true
  } finally {
    if (idPeticion === peticion) {
      cargando.value = false
    }
  }
}

const abrirImagen = () => {
  if (blobUrl.value) {
    window.open(blobUrl.value, "_blank")
  }
}

watch(urlArchivo, cargar, { immediate: true })

onBeforeUnmount(() => {
  peticion += 1
  revocar()
})
</script>

<style scoped>
.archivo-mensaje {
  margin-top: 6px;
}

.archivo-imagen,
.archivo-video {
  display: block;
  max-width: min(320px, 100%);
  max-height: 320px;
  border-radius: 8px;
  cursor: pointer;
}

.archivo-audio {
  width: min(320px, 100%);
}

.archivo-descarga {
  display: flex;
  align-items: center;
  gap: 8px;
  max-width: 340px;
  padding: 8px 10px;
  border: 1px solid #555;
  border-radius: 8px;
  text-decoration: none;
  color: inherit;
}

.archivo-icono {
  font-size: 1.2rem;
}

.archivo-nombre {
  flex: 1;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.archivo-accion {
  font-size: 0.75rem;
  color: #8bc34a;
}

.archivo-estado {
  font-size: 0.8rem;
  color: #aaa;
}

.archivo-error {
  color: #ff8a80;
}
</style>
