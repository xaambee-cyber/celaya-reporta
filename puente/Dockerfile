# Puente Celaya Reporta · imagen de producción
FROM node:22-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci
COPY tsconfig.json ./
COPY src ./src
RUN npm run build && npm prune --omit=dev

FROM node:22-alpine
WORKDIR /app
ENV NODE_ENV=production ENTORNO=produccion
RUN addgroup -S puente && adduser -S puente -G puente
COPY --from=build /app/node_modules ./node_modules
COPY --from=build /app/dist ./dist
COPY package.json ./
COPY datos/siac-catalogos ./datos/siac-catalogos
COPY datos/osm-celaya.json ./datos/osm-celaya.json
COPY publico ./publico
RUN mkdir -p /app/datos/evidencias && chown -R puente:puente /app/datos
USER puente
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=5s CMD wget -qO- http://127.0.0.1:8080/salud || exit 1
CMD ["node", "dist/main.js"]
