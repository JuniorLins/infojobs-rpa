# syntax=docker/dockerfile:1.7
# =============================================================================
# Frontend (Angular 22) — build multi-stage + Nginx
# =============================================================================

# ---------- Estágio 1: build ----------
FROM node:24-alpine AS build
WORKDIR /app

# npm ci respeita o package-lock (build reprodutível, ao contrário de npm install)
COPY package.json package-lock.json ./
RUN npm ci --no-audit --no-fund

COPY . .
RUN npm run build -- --configuration production

# ---------- Estágio 2: runtime ----------
FROM nginx:1.27-alpine AS runtime

RUN rm -f /etc/nginx/conf.d/default.conf
COPY nginx.conf /etc/nginx/conf.d/default.conf

COPY --from=build /app/dist/infojobs-frontend/browser /usr/share/nginx/html

EXPOSE 80

HEALTHCHECK --interval=30s --timeout=3s --start-period=10s --retries=3 \
    CMD wget -qO- http://127.0.0.1/ >/dev/null || exit 1

CMD ["nginx", "-g", "daemon off;"]
