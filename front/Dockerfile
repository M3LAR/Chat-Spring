# syntax=docker/dockerfile:1.7

# ---------------------------------------------------------------------------
# Etapa 1: build de Vite. Las URLs de API/WebSocket se inyectan en build time.
# ---------------------------------------------------------------------------
FROM node:22-alpine AS build

WORKDIR /app

COPY package.json package-lock.json ./

RUN npm ci

COPY . .

ARG VITE_API_URL=/api
ARG VITE_ARCHIVOS_URL=/archivos
ARG VITE_WS_URL=/ws
ARG VITE_NOMBRE_APP="Chat"

ENV VITE_API_URL=${VITE_API_URL} \
    VITE_ARCHIVOS_URL=${VITE_ARCHIVOS_URL} \
    VITE_WS_URL=${VITE_WS_URL} \
    VITE_NOMBRE_APP=${VITE_NOMBRE_APP}

RUN npm run build

# ---------------------------------------------------------------------------
# Etapa 2: servidor estático mínimo, no-root y con fallback SPA.
# No hay Nginx ni Apache.
# ---------------------------------------------------------------------------
FROM joseluisq/static-web-server:2-alpine AS runtime

COPY --from=build /app/dist /public

ENV SERVER_ROOT=/public \
    SERVER_HOST=0.0.0.0 \
    SERVER_PORT=8080 \
    SERVER_FALLBACK_PAGE=/public/index.html \
    SERVER_COMPRESSION=true

EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=5s --start-period=10s --retries=3 \
    CMD wget -qO- http://127.0.0.1:8080/ >/dev/null || exit 1
