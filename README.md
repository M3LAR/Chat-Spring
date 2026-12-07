# Chat-Spring

Aplicación de chat en tiempo real con backend Spring Boot y frontend Vue/Vite.

## Desarrollo local

### Backend

Requisitos: Java 21 y una base de datos MariaDB/MySQL/PostgreSQL accesible.

```bash
cd back
cp .env.example .env
# Edita .env con la URL de tu base de datos y tus claves
chmod +x mvnw
./mvnw spring-boot:run
```

### Frontend

Requisitos: Node.js 22.

```bash
cd front
npm ci
npm run dev
```

## Docker

- `back/Dockerfile`: build multi-stage Maven → JRE Alpine, usuario no root.
- `front/Dockerfile`: build multi-stage Vite → `static-web-server` no-root, sin
  Nginx ni Apache. Sirve el SPA con fallback a `index.html`.
- El Compose de producción vive en el servidor (`/opt/docker/chat-spring/compose.yaml`),
  porque contiene los tags de las imágenes y la configuración del host.

Para construir las imágenes manualmente:

```bash
docker build -t m3lar/chat-back:local back
docker build \
  --build-arg VITE_API_URL=https://chat-api.m3lar.com/api \
  --build-arg VITE_ARCHIVOS_URL=https://chat-api.m3lar.com/archivos \
  --build-arg VITE_WS_URL=wss://chat-api.m3lar.com/ws \
  -t m3lar/chat-front:local front
```

## Despliegue en homelab

| Servicio | URL |
|---|---|
| Frontend | `https://chat-app.m3lar.com` |
| API + WebSocket | `https://chat-api.m3lar.com` |

- Frontend y backend en contenedores separados.
- MariaDB en el host, sin contenedor y sin puerto público.
- Caddy en el host es el único servidor HTTP y hace reverse proxy a `127.0.0.1:8081`
  (front) y `127.0.0.1:8082` (API).
- El despliegue automático usa GitHub Actions + runner self-hosted + `deploy@chat-spring.service`.
- La configuración del servidor se documenta en `descripcion_entorno` y no vive en este repositorio.

Workflows:

- `.github/workflows/ci.yml`: tests, build de Vite y validación de las imágenes Docker.
- `.github/workflows/deploy.yml`: build de las dos imágenes, artifact y despliegue al
  hacer push a `main` o manualmente.
