# The HYPECLUTCH pages, served by Caddy (which also gets the HTTPS certificate). Built by deploy/compose.yml.
FROM node:22-alpine AS build
WORKDIR /src
COPY package.json package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY . .
RUN npx ng build

FROM caddy:2-alpine
COPY --from=build /src/dist/hypecut-frontend/browser /srv
