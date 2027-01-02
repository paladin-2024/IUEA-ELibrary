# Build from iuea-library/ (the npm workspace): docker build -f web/Dockerfile .
FROM node:22-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
COPY web/package.json web/
RUN npm ci --workspace=web --no-audit --no-fund
COPY web web
ARG VITE_GOOGLE_CLIENT_ID=
RUN VITE_API_BASE_URL=/api npm run build --workspace=web

FROM nginxinc/nginx-unprivileged:stable-alpine
COPY web/nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/web/dist /usr/share/nginx/html
