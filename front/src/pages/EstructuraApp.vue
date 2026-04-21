<template>
  <div class="a" :class="{secundario: !pagsBarraLateral.includes($route.name)}" id="panel"><BarraLateral/></div>
  <div class="b" :class="{secundario:  pagsBarraLateral.includes($route.name)}" id="chat" ><Contenido   /></div>
</template>

<script setup>
import BarraLateral from '@/layouts/BarraLateral.vue';
import Contenido from '@/layouts/Contenido.vue';
import { cargarChats } from '@/utils/api.js';
import { actualizarChatUltimoMensaje } from '@/utils/chat.js';
import { cerrarSocket, conectarSocket } from '@/utils/ws.js';
import { onBeforeUnmount, onMounted, ref } from 'vue';
import { useRouter } from 'vue-router';

const router = useRouter()

const pagsBarraLateral = ref([
  "app", "config"
])

let listarIntervalo

const onNuevoMensaje = (evento) => {
  actualizarChatUltimoMensaje(evento.detail)
}

const onErrorSesion = () => {
  cerrarSocket()
  router.push({ name: 'login' })
}

onMounted(() => {
  window.addEventListener('ws-new-message', onNuevoMensaje)
  window.addEventListener('ws-auth-error', onErrorSesion)

  cargarChats()
  conectarSocket()

  listarIntervalo = setInterval(cargarChats, 10000)
})

onBeforeUnmount(() => {
  clearInterval(listarIntervalo)
  window.removeEventListener('ws-new-message', onNuevoMensaje)
  window.removeEventListener('ws-auth-error', onErrorSesion)
  cerrarSocket()
})
</script>

<style scoped>
:scope > div { position: relative;}
.a { background-color: rgba(255, 0, 0, 0.3);}
.b { background-color: rgba(0, 0, 255, 0.3);}
div {--display: flex;}
.secundario { --display: none; }
@media (min-width: 692px) {
  .secundario { --display: flex; }
}

#panel, #chat {
  display: var(--display);
  justify-content: space-between;
  flex-flow: column;
}

@media (min-width: 692px) {
  #panel {
    padding-top: 0;
  }
}
</style>