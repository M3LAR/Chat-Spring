<template>
  <img
    v-if="urlActual"
    :src="urlActual"
    :alt="alt"
    @error="onError"
  />
  <span v-else class="imagen-vacia"></span>
</template>

<script setup>
import { computed, onBeforeUnmount, ref, watch } from "vue"
import { fetchArchivoBlob } from "@/utils/api.js"

const props = defineProps({
  src: { type: String, default: "" },
  fallback: { type: String, default: "" },
  alt: { type: String, default: "" },
})

const blobUrl = ref(null)
const error = ref(false)

let urlCreada = null

const urlActual = computed(() => {
  if (error.value || !blobUrl.value) return props.fallback
  return blobUrl.value
})

const revocar = () => {
  if (urlCreada) {
    URL.revokeObjectURL(urlCreada)
    urlCreada = null
  }
}

const cargar = async () => {
  revocar()

  blobUrl.value = null
  error.value = false

  if (!props.src) return

  if (props.src.startsWith("data:") || props.src.startsWith("blob:")) {
    blobUrl.value = props.src
    return
  }

  try {
    const blob = await fetchArchivoBlob(props.src)
    urlCreada = URL.createObjectURL(blob)
    blobUrl.value = urlCreada
  } catch (e) {
    error.value = true
  }
}

const onError = () => {
  if (!error.value) {
    error.value = true
  }
}

watch(() => props.src, cargar, { immediate: true })

onBeforeUnmount(revocar)
</script>

<style scoped>
.imagen-vacia {
  display: inline-block;
  width: 100%;
  height: 100%;
}
</style>
