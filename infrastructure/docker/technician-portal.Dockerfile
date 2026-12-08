# syntax=docker/dockerfile:1
FROM node:22-alpine AS build
WORKDIR /workspace

COPY frontend/design-tokens frontend/design-tokens
COPY frontend/technician-portal/package.json frontend/technician-portal/package-lock.json frontend/technician-portal/
WORKDIR /workspace/frontend/technician-portal
RUN npm ci

COPY frontend/technician-portal .
ARG VITE_API_BASE_URL=http://localhost:8080/api
ENV VITE_API_BASE_URL=$VITE_API_BASE_URL
RUN npm run build

FROM nginxinc/nginx-unprivileged:1.27-alpine AS runtime
COPY infrastructure/docker/nginx-spa.conf /etc/nginx/conf.d/default.conf
COPY --from=build /workspace/frontend/technician-portal/dist /usr/share/nginx/html
EXPOSE 8080
