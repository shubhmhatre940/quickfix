# syntax=docker/dockerfile:1
FROM node:22-alpine AS build
WORKDIR /workspace

COPY frontend/design-tokens frontend/design-tokens
COPY frontend/admin-dashboard/package.json frontend/admin-dashboard/package-lock.json frontend/admin-dashboard/
WORKDIR /workspace/frontend/admin-dashboard
RUN npm ci

COPY frontend/admin-dashboard .
ARG VITE_API_BASE_URL=http://localhost:8080/api
ENV VITE_API_BASE_URL=$VITE_API_BASE_URL
RUN npm run build

FROM nginxinc/nginx-unprivileged:1.27-alpine AS runtime
COPY infrastructure/docker/nginx-spa.conf /etc/nginx/conf.d/default.conf
COPY --from=build /workspace/frontend/admin-dashboard/dist /usr/share/nginx/html
EXPOSE 8080
