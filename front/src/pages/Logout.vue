<template></template>

<script setup>
import { onMounted } from "vue"
import router from "@/router/index.js"
import { apiFetch } from "@/utils/api.js"
import { cerrarSocket } from "@/utils/ws.js"

onMounted(async () => {
  cerrarSocket()
  await apiFetch("/auth/logout", null, "POST")
  router.push({ name: "login" })
})
</script>
